"""Parameterized SQLite persistence manager for Smart Home Pro Raspberry Pi server."""

from __future__ import annotations

import json
import sqlite3
from datetime import datetime, timezone
from pathlib import Path
from typing import Any, Optional


def utc_now_iso() -> str:
    return datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")


class DatabaseManager:
    def __init__(self, db_path: str = "smarthome.db") -> None:
        self.db_path = db_path
        self._conn = sqlite3.connect(self.db_path, check_same_thread=False)
        self._conn.row_factory = sqlite3.Row
        self._init_schema()

    def _init_schema(self) -> None:
        schema_file = Path(__file__).parent / "schema.sql"
        with open(schema_file, "r", encoding="utf-8") as f:
            self._conn.executescript(f.read())
        self._seed_defaults()
        self._conn.commit()

    def _seed_defaults(self) -> None:
        now = utc_now_iso()
        default_rooms = [
            ("living", "Living Room", "living", 1),
            ("master", "Master Bedroom", "bedroom", 2),
            ("bedroom2", "Bedroom 2", "bedroom", 3),
            ("kitchen", "Kitchen", "kitchen", 4),
            ("bathroom", "Bathroom", "bathroom", 5),
            ("office", "Office", "office", 6),
            ("hallway", "Hallway", "hallway", 7),
            ("other", "Other Rooms", "other", 8),
        ]
        self._conn.executemany(
            "INSERT OR IGNORE INTO rooms (id, name, icon, sort_order, created_at_utc) VALUES (?, ?, ?, ?, ?)",
            [(rid, name, icon, order, now) for rid, name, icon, order in default_rooms],
        )

        # Safe default OFF for all 16 relay outputs on first boot
        for ch in range(1, 17):
            is_plug = ch >= 11
            self._conn.execute(
                """INSERT OR IGNORE INTO devices
                   (id, channel, name, type, room_id, icon_key, supports_power_meter, is_online, updated_at_utc)
                   VALUES (?, ?, ?, ?, ?, ?, ?, 1, ?)""",
                (
                    f"ch_{ch}",
                    ch,
                    f"Smart Plug {ch - 10}" if is_plug else f"Light Channel {ch}",
                    "SMART_PLUG" if is_plug else "LIGHT",
                    "living" if ch <= 2 else "other",
                    "SMART_PLUG" if is_plug else "CEILING_LIGHT",
                    0,
                    now,
                ),
            )
            self._conn.execute(
                """INSERT OR IGNORE INTO relay_states
                   (channel, state, confirmed_by_hardware, updated_at_utc, updated_by)
                   VALUES (?, 'OFF', 0, ?, 'boot_safe_default')""",
                (ch, now),
            )

    def get_user(self, username: str) -> Optional[dict[str, Any]]:
        row = self._conn.execute(
            "SELECT * FROM users WHERE username = ? AND is_active = 1",
            (username,),
        ).fetchone()
        return dict(row) if row else None

    def upsert_user(
        self,
        username: str,
        display_name: str,
        role: str,
        salt: str,
        pw_hash: str,
    ) -> None:
        self._conn.execute(
            """INSERT INTO users (username, display_name, role, password_salt, password_hash, created_at_utc)
               VALUES (?, ?, ?, ?, ?, ?)
               ON CONFLICT(username) DO UPDATE SET
                   display_name = excluded.display_name,
                   role = excluded.role,
                   password_salt = excluded.password_salt,
                   password_hash = excluded.password_hash""",
            (username, display_name, role, salt, pw_hash, utc_now_iso()),
        )
        self._conn.commit()

    def record_login(self, username: str) -> None:
        self._conn.execute(
            "UPDATE users SET last_login_utc = ? WHERE username = ?",
            (utc_now_iso(), username),
        )
        self._conn.commit()

    def update_relay_state(
        self,
        channel: int,
        state: str,
        confirmed: bool,
        actor: str,
        power_watts: Optional[float] = None,
    ) -> None:
        now = utc_now_iso()
        self._conn.execute(
            """UPDATE relay_states
               SET state = ?, confirmed_by_hardware = ?, updated_at_utc = ?, updated_by = ?, power_watts = COALESCE(?, power_watts)
               WHERE channel = ?""",
            (state, 1 if confirmed else 0, now, actor, power_watts, channel),
        )
        self._conn.commit()

    def get_rooms(self) -> list[dict[str, Any]]:
        rows = self._conn.execute("SELECT id, name, icon FROM rooms ORDER BY sort_order, name").fetchall()
        return [dict(r) for r in rows]

    def get_devices_with_states(self) -> list[dict[str, Any]]:
        rows = self._conn.execute(
            """SELECT d.id, d.channel, d.name, d.type, d.room_id, d.is_online AS online,
                      r.state, r.power_watts, r.energy_kwh_today, r.updated_at_utc AS last_updated
               FROM devices d
               JOIN relay_states r ON d.channel = r.channel
               ORDER BY d.channel"""
        ).fetchall()
        return [
            {
                "id": r["id"],
                "channel": r["channel"],
                "name": r["name"],
                "type": r["type"],
                "room_id": r["room_id"],
                "online": bool(r["online"]),
                "state": r["state"],
                "power_watts": r["power_watts"],
                "energy_kwh_today": r["energy_kwh_today"],
                "last_updated": r["last_updated"],
            }
            for r in rows
        ]

    def log_security_event(
        self,
        event_type: str,
        zone_id: Optional[str],
        description: str,
        severity: str,
        sensor_id: Optional[str] = None,
    ) -> None:
        self._conn.execute(
            """INSERT INTO security_events (event_type, zone_id, sensor_id, description, severity, timestamp_utc)
               VALUES (?, ?, ?, ?, ?, ?)""",
            (event_type, zone_id, sensor_id, description, severity, utc_now_iso()),
        )
        self._conn.commit()

    def log_power_event(
        self,
        event_type: str,
        description: str,
        duration_seconds: Optional[int] = None,
    ) -> None:
        self._conn.execute(
            """INSERT INTO power_events (event_type, duration_seconds, description, timestamp_utc)
               VALUES (?, ?, ?, ?)""",
            (event_type, duration_seconds, description, utc_now_iso()),
        )
        self._conn.commit()

    def log_battery_reading(self, reading: dict[str, Any]) -> None:
        self._conn.execute(
            """INSERT INTO battery_history
               (state, percentage, voltage, current_amps, health_percent, estimated_minutes, is_charging, timestamp_utc)
               VALUES (?, ?, ?, ?, ?, ?, ?, ?)""",
            (
                reading.get("state", "BATTERY_SENSOR_OFFLINE"),
                reading.get("percentage"),
                reading.get("voltage"),
                reading.get("current_amps"),
                reading.get("health_percent"),
                reading.get("estimated_minutes"),
                None if reading.get("charging") is None else (1 if reading["charging"] else 0),
                utc_now_iso(),
            ),
        )
        self._conn.commit()

    def log_system(self, level: str, module: str, message: str) -> None:
        self._conn.execute(
            "INSERT INTO system_logs (level, module, message, timestamp_utc) VALUES (?, ?, ?, ?)",
            (level.upper(), module, message, utc_now_iso()),
        )
        self._conn.commit()

    def get_scene(self, scene_id: str) -> Optional[dict[str, Any]]:
        row = self._conn.execute("SELECT * FROM scenes WHERE id = ?", (scene_id,)).fetchone()
        if not row:
            return None
        d = dict(row)
        d["actions"] = json.loads(d["actions_json"])
        return d

    def close(self) -> None:
        self._conn.close()
