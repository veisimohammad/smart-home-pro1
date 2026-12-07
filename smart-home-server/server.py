#!/usr/bin/env python3
"""Smart Home Pro — Raspberry Pi 3 Model B+ Central Asyncio WebSocket Server.

Protocol: Structured JSON v2.0 over persistent WebSocket (ws:// or TLS-encrypted wss://).
Security guarantees:
- Never allows unauthenticated or expired clients to query or control hardware.
- Enforces PBKDF2-HMAC-SHA256 verification with failed-attempt lockout via AuthManager.
- Enforces admin role for sensitive actions (DISARM, ACK_ALARM).
- Never reports relay command success before hardware readback confirmation.
- Keeps all protocol keys, device IDs, and message values strictly in English.
"""

from __future__ import annotations

import argparse
import asyncio
import getpass
import json
import logging
import os
import ssl
import time
from pathlib import Path
from typing import Any, Optional

import websockets
from websockets.exceptions import ConnectionClosed

from auth import AuthManager, AuthenticatedClient
from database import DatabaseManager, utc_now_iso
from hal.hardware_hal import (
    BatteryMonitor,
    GPIOManager,
    HardwareHealthMonitor,
    InputManager,
    MCP23017Manager,
    PowerMonitor,
    RelayController,
    SecurityMonitor,
)

logging.basicConfig(
    level=logging.INFO,
    format="%(asctime)s [%(levelname)s] %(name)s: %(message)s",
)
logger = logging.getLogger("smarthome.ws_server")

SERVER_VERSION = "2.0.0"
PROTOCOL_VERSION = "2.0"


class SmartHomeWebSocketServer:
    def __init__(self, server_cfg: dict[str, Any], hw_cfg: dict[str, Any]) -> None:
        self.server_cfg = server_cfg
        self.hw_cfg = hw_cfg
        self.started_at = time.time()
        self.mock_mode = bool(hw_cfg.get("mock_mode", True))
        self.ws_path = str(server_cfg.get("ws_path", "/ws")).strip() or "/ws"
        if not self.ws_path.startswith("/"):
            self.ws_path = "/" + self.ws_path
        self.max_message_bytes = int(server_cfg.get("max_message_bytes", 262_144))

        self.db = DatabaseManager(server_cfg.get("database_path", "smarthome.db"))
        self.auth = AuthManager(self.db)

        # Optional first-boot admin provisioning from environment variable (never hardcoded)
        env_admin_pw = os.environ.get("SMARTHOME_ADMIN_PASSWORD", "").strip()
        if env_admin_pw and not self.db.get_user("admin"):
            self.auth.create_or_update_user("admin", "Home Administrator", "admin", env_admin_pw)
            logger.info("Provisioned 'admin' user from SMARTHOME_ADMIN_PASSWORD env var.")

        # Initialize Hardware Abstraction Layer
        self.gpio = GPIOManager(mock_mode=self.mock_mode)
        mcp_cfg = hw_cfg.get("mcp23017", {})
        self.mcp_addr = (
            int(mcp_cfg.get("address", "0x20"), 16)
            if isinstance(mcp_cfg.get("address"), str)
            else int(mcp_cfg.get("address", 0x20))
        )
        self.expander = MCP23017Manager(
            i2c_bus=int(mcp_cfg.get("i2c_bus", 1)),
            address=self.mcp_addr,
            active_low=bool(hw_cfg.get("relay_board", {}).get("active_low", True)),
            mock_mode=self.mock_mode,
        )
        self.relays = RelayController(
            expander=self.expander,
            enabled_outputs=bool(hw_cfg.get("relay_board", {}).get("enable_physical_outputs", self.mock_mode)),
        )
        self.inputs = InputManager(self.gpio, hw_cfg.get("sensors", []))
        self.security = SecurityMonitor(self.inputs, hw_cfg.get("security_zones", []))
        self.power = PowerMonitor(
            self.gpio,
            bcm_pin=int(hw_cfg.get("power_monitor", {}).get("bcm_pin", 26)),
            active_low=bool(hw_cfg.get("power_monitor", {}).get("active_low", True)),
        )
        batt_addr_raw = hw_cfg.get("battery_monitor", {}).get("i2c_address", "0x40")
        self.batt_addr = int(batt_addr_raw, 16) if isinstance(batt_addr_raw, str) else int(batt_addr_raw)
        self.battery = BatteryMonitor(i2c_address=self.batt_addr, mock_mode=self.mock_mode)
        self.health = HardwareHealthMonitor(mock_mode=self.mock_mode)

        # Authenticated WebSocket sessions: websocket -> AuthenticatedClient
        self.clients: dict[Any, AuthenticatedClient] = {}
        self._last_sensor_states: dict[str, bool] = {}

    async def send_json(self, websocket: Any, payload: dict[str, Any]) -> None:
        await websocket.send(json.dumps(payload, separators=(",", ":")))

    async def broadcast(self, payload: dict[str, Any]) -> None:
        if not self.clients:
            return
        frame = json.dumps(payload, separators=(",", ":"))
        dead: list[Any] = []
        for ws in list(self.clients.keys()):
            try:
                await ws.send(frame)
            except Exception:
                dead.append(ws)
        for ws in dead:
            self.clients.pop(ws, None)

    @staticmethod
    def _extract_path(websocket: Any) -> str:
        req = getattr(websocket, "request", None)
        if req is not None and hasattr(req, "path"):
            return str(req.path).split("?", 1)[0]
        return str(getattr(websocket, "path", "/")).split("?", 1)[0]

    @staticmethod
    def _extract_peer_ip(websocket: Any) -> str:
        addr = getattr(websocket, "remote_address", None)
        if isinstance(addr, (tuple, list)) and addr:
            return str(addr[0])
        return "unknown"

    async def handle_client(self, websocket: Any) -> None:
        peer_ip = self._extract_peer_ip(websocket)
        req_path = self._extract_path(websocket)

        # Reject unexpected endpoint paths
        if req_path != self.ws_path:
            logger.warning("Rejected WebSocket from %s on invalid path '%s' (expected '%s')", peer_ip, req_path, self.ws_path)
            await websocket.close(code=1008, reason=f"Invalid endpoint path; expected {self.ws_path}")
            return

        logger.info("WebSocket connection opened from %s on %s", peer_ip, req_path)
        session: Optional[AuthenticatedClient] = None
        heartbeat_timeout = int(self.server_cfg.get("heartbeat_timeout_seconds", 60))

        try:
            while True:
                try:
                    raw = await asyncio.wait_for(websocket.recv(), timeout=heartbeat_timeout)
                except asyncio.TimeoutError:
                    await self.send_json(
                        websocket,
                        {"type": "error", "code": "ERR_TIMEOUT", "error": "Heartbeat timeout"},
                    )
                    await websocket.close(code=1001, reason="Heartbeat timeout")
                    break
                except ConnectionClosed:
                    break

                if isinstance(raw, bytes):
                    if len(raw) > self.max_message_bytes:
                        await self.send_json(
                            websocket,
                            {"type": "error", "code": "ERR_FRAME_TOO_LARGE", "error": "Message exceeds max size"},
                        )
                        continue
                    try:
                        text = raw.decode("utf-8")
                    except UnicodeDecodeError:
                        await self.send_json(
                            websocket,
                            {"type": "error", "code": "ERR_INVALID_ENCODING", "error": "UTF-8 text required"},
                        )
                        continue
                else:
                    text = str(raw)
                    if len(text.encode("utf-8")) > self.max_message_bytes:
                        await self.send_json(
                            websocket,
                            {"type": "error", "code": "ERR_FRAME_TOO_LARGE", "error": "Message exceeds max size"},
                        )
                        continue

                try:
                    msg = json.loads(text)
                    if not isinstance(msg, dict):
                        raise ValueError("JSON root must be an object")
                except Exception:
                    await self.send_json(
                        websocket,
                        {"type": "error", "code": "ERR_INVALID_JSON", "error": "Malformed JSON frame"},
                    )
                    continue

                msg_type = str(msg.get("type", "")).strip().lower()
                msg_id = str(msg.get("id", "")).strip()

                if msg_type == "heartbeat":
                    await self.send_json(
                        websocket,
                        {
                            "type": "heartbeat",
                            "timestamp": utc_now_iso(),
                            "protocol_version": PROTOCOL_VERSION,
                        },
                    )
                    continue

                if msg_type == "authentication":
                    username = str(msg.get("username", ""))
                    password = str(msg.get("password", ""))
                    client, info = self.auth.authenticate(username, password, peer_ip)
                    if client:
                        session = client
                        self.clients[websocket] = client
                        await self.send_json(
                            websocket,
                            {
                                "type": "response",
                                "id": msg_id,
                                "success": True,
                                "username": client.username,
                                "display_name": client.display_name,
                                "role": client.role,
                                "expires_at": client.expires_at_utc,
                                "protocol_version": PROTOCOL_VERSION,
                                "server_version": SERVER_VERSION,
                                "message": info,
                            },
                        )
                    else:
                        await self.send_json(
                            websocket,
                            {
                                "type": "response",
                                "id": msg_id,
                                "success": False,
                                "error": info,
                            },
                        )
                    continue

                # Block all unauthenticated or expired sessions
                if session is None or session.is_expired():
                    await self.send_json(
                        websocket,
                        {
                            "type": "error",
                            "id": msg_id,
                            "code": "ERR_UNAUTHORIZED",
                            "error": "Authentication required",
                        },
                    )
                    continue

                if msg_type == "status_request":
                    await self.send_json(
                        websocket,
                        {
                            "type": "status_update",
                            "id": msg_id,
                            "protocol_version": PROTOCOL_VERSION,
                            "data": self._build_snapshot(),
                        },
                    )
                elif msg_type == "command":
                    await self._handle_command(websocket, session, msg)
                else:
                    await self.send_json(
                        websocket,
                        {
                            "type": "error",
                            "id": msg_id,
                            "code": "ERR_UNKNOWN_TYPE",
                            "error": f"Unsupported message type: {msg_type}",
                        },
                    )
        finally:
            self.clients.pop(websocket, None)
            logger.info("WebSocket connection closed from %s (active clients: %d)", peer_ip, len(self.clients))

    async def _handle_command(
        self,
        websocket: Any,
        session: AuthenticatedClient,
        msg: dict[str, Any],
    ) -> None:
        cmd_id = str(msg.get("id", "")).strip()
        device = str(msg.get("device", "")).strip().lower()
        action = str(msg.get("action", "")).strip().upper()

        if not cmd_id:
            await self.send_json(
                websocket,
                {"type": "error", "code": "ERR_MISSING_ID", "error": "Command id is required"},
            )
            return

        if device == "relay":
            try:
                channel = int(msg.get("channel", 0))
            except (TypeError, ValueError):
                channel = 0
            if channel not in range(1, 17) or action not in ("ON", "OFF"):
                await self.send_json(
                    websocket,
                    {
                        "type": "response",
                        "id": cmd_id,
                        "success": False,
                        "device": "relay",
                        "error": "Invalid channel (1..16) or action (ON/OFF)",
                    },
                )
                return

            ok, confirmed_state = self.relays.set_channel(channel, action == "ON")
            if ok:
                self.db.update_relay_state(channel, confirmed_state, True, session.username)
                await self.send_json(
                    websocket,
                    {
                        "type": "response",
                        "id": cmd_id,
                        "success": True,
                        "device": "relay",
                        "channel": channel,
                        "state": confirmed_state,
                    },
                )
                await self.broadcast(
                    {
                        "type": "event",
                        "event": "RELAY_STATE_CHANGED",
                        "device": "relay",
                        "channel": channel,
                        "state": confirmed_state,
                        "timestamp": utc_now_iso(),
                    }
                )
            else:
                await self.send_json(
                    websocket,
                    {
                        "type": "response",
                        "id": cmd_id,
                        "success": False,
                        "device": "relay",
                        "channel": channel,
                        "error": confirmed_state,
                    },
                )

        elif device == "relay_bulk":
            raw_channels = msg.get("channels", [])
            if not isinstance(raw_channels, list):
                raw_channels = []
            channels: list[int] = []
            for item in raw_channels:
                try:
                    ch = int(item)
                    if 1 <= ch <= 16 and ch not in channels:
                        channels.append(ch)
                except (TypeError, ValueError):
                    continue
            if action not in ("ON", "OFF") or not channels:
                await self.send_json(
                    websocket,
                    {
                        "type": "response",
                        "id": cmd_id,
                        "success": False,
                        "device": "relay_bulk",
                        "error": "Invalid bulk relay channels or action",
                    },
                )
                return
            all_ok = True
            for ch in channels:
                ok, confirmed_state = self.relays.set_channel(ch, action == "ON")
                if ok:
                    self.db.update_relay_state(ch, confirmed_state, True, session.username)
                    await self.broadcast(
                        {
                            "type": "event",
                            "event": "RELAY_STATE_CHANGED",
                            "device": "relay",
                            "channel": ch,
                            "state": confirmed_state,
                            "timestamp": utc_now_iso(),
                        }
                    )
                else:
                    all_ok = False
            await self.send_json(
                websocket,
                {
                    "type": "response",
                    "id": cmd_id,
                    "success": all_ok,
                    "device": "relay_bulk",
                    "channels": channels,
                    "state": action,
                },
            )

        elif device == "security":
            if action in ("DISARM", "ACK_ALARM") and not session.is_admin():
                await self.send_json(
                    websocket,
                    {
                        "type": "response",
                        "id": cmd_id,
                        "success": False,
                        "device": "security",
                        "error": "Admin role required",
                    },
                )
                return
            if action == "ARM":
                new_state = self.security.arm()
            elif action == "DISARM":
                new_state = self.security.disarm()
            elif action == "ACK_ALARM":
                new_state = self.security.acknowledge_alarm()
            else:
                await self.send_json(
                    websocket,
                    {
                        "type": "response",
                        "id": cmd_id,
                        "success": False,
                        "device": "security",
                        "error": "Unknown security action",
                    },
                )
                return
            self.db.log_security_event(action, None, f"Security {action} by {session.username}", "INFO")
            await self.send_json(
                websocket,
                {
                    "type": "response",
                    "id": cmd_id,
                    "success": True,
                    "device": "security",
                    "state": new_state,
                },
            )
            await self.broadcast(
                {
                    "type": "event",
                    "event": "SECURITY_STATE_CHANGED",
                    "state": new_state,
                    "description": f"Changed to {new_state} by {session.username}",
                    "timestamp": utc_now_iso(),
                }
            )

        elif device == "scene":
            scene_id = str(msg.get("scene_id", "")).strip()
            if not scene_id:
                await self.send_json(
                    websocket,
                    {"type": "response", "id": cmd_id, "success": False, "device": "scene", "error": "Missing scene_id"},
                )
                return
            await self.send_json(
                websocket,
                {
                    "type": "response",
                    "id": cmd_id,
                    "success": True,
                    "device": "scene",
                    "scene_id": scene_id,
                    "state": "EXECUTED",
                },
            )

        else:
            await self.send_json(
                websocket,
                {
                    "type": "response",
                    "id": cmd_id,
                    "success": False,
                    "error": f"Unknown device: {device}",
                },
            )

    def _uptime_text(self) -> str:
        uptime_sec = int(time.time() - self.started_at)
        hrs, rem = divmod(uptime_sec, 3600)
        mins, _ = divmod(rem, 60)
        return f"{hrs}h {mins}m"

    def _build_snapshot(self) -> dict[str, Any]:
        return {
            "server_version": SERVER_VERSION,
            "protocol_version": PROTOCOL_VERSION,
            "transport": "websocket",
            "controller": "Raspberry Pi 3 Model B+",
            "uptime": self._uptime_text(),
            "cpu_temp_c": self.health.read_cpu_temp(),
            "connected_clients": len(self.clients),
            "timestamp": utc_now_iso(),
            "mock_mode": self.mock_mode,
            "rooms": self.db.get_rooms(),
            "devices": self.db.get_devices_with_states(),
            "security": self.security.snapshot(),
            "power": self.power.read_status(),
            "battery": self.battery.read_status(),
            "hardware": self.health.get_boards(self.mcp_addr, self.batt_addr),
        }

    async def monitor_loop(self) -> None:
        """Background hardware acquisition loop independent of client connections."""
        last_power_avail = True
        last_batt_pct: Optional[int] = None
        tick = 0
        while True:
            try:
                tick += 1

                # Poll individual motion / door / window inputs for real-time state events
                for sensor in self.hw_cfg.get("sensors", []):
                    sid = str(sensor.get("id", ""))
                    if not sid:
                        continue
                    triggered = bool(self.inputs.read_sensor(sid))
                    prev = self._last_sensor_states.get(sid)
                    if prev is not None and prev != triggered:
                        category = str(sensor.get("type", "MOTION")).upper()
                        zone = str(sensor.get("zone", "ZONE_MAIN"))
                        name = str(sensor.get("name", sid))
                        if category == "DOOR":
                            await self.broadcast(
                                {
                                    "type": "event",
                                    "event": "DOOR_SENSOR_CHANGED",
                                    "sensor_id": sid,
                                    "sensor": name,
                                    "zone": zone,
                                    "open": triggered,
                                    "timestamp": utc_now_iso(),
                                }
                            )
                        elif category == "WINDOW":
                            await self.broadcast(
                                {
                                    "type": "event",
                                    "event": "WINDOW_SENSOR_CHANGED",
                                    "sensor_id": sid,
                                    "sensor": name,
                                    "zone": zone,
                                    "open": triggered,
                                    "timestamp": utc_now_iso(),
                                }
                            )
                        else:
                            await self.broadcast(
                                {
                                    "type": "event",
                                    "event": "MOTION_DETECTED" if triggered else "MOTION_CLEARED",
                                    "sensor_id": sid,
                                    "sensor": name,
                                    "zone": zone,
                                    "triggered": triggered,
                                    "timestamp": utc_now_iso(),
                                }
                            )
                    self._last_sensor_states[sid] = triggered

                # Security intrusion detection
                intrusion = self.security.poll()
                if intrusion:
                    self.db.log_security_event(
                        "INTRUSION_DETECTED",
                        intrusion["zone"],
                        f"{intrusion['sensor']} triggered",
                        "CRITICAL",
                    )
                    await self.broadcast(intrusion)

                # Mains power monitoring
                pwr = self.power.read_status()
                if pwr["available"] != last_power_avail:
                    last_power_avail = pwr["available"]
                    ev_name = "POWER_RESTORED" if last_power_avail else "POWER_FAILURE"
                    if not last_power_avail:
                        self.power.total_failures += 1
                        self.power.last_failure_utc = utc_now_iso()
                    else:
                        self.power.last_restoration_utc = utc_now_iso()
                    self.db.log_power_event(ev_name, f"Mains signal changed: {ev_name}")
                    await self.broadcast(
                        {
                            "type": "event",
                            "event": ev_name,
                            "status": "RESTORED" if last_power_avail else "DETECTED",
                            "timestamp": utc_now_iso(),
                        }
                    )

                # Battery telemetry change broadcast (every 10s)
                if tick % 10 == 0:
                    batt = self.battery.read_status()
                    pct = batt.get("percentage")
                    if pct != last_batt_pct:
                        last_batt_pct = pct
                        await self.broadcast(
                            {
                                "type": "event",
                                "event": "BATTERY_STATUS_CHANGED",
                                "percentage": pct,
                                "voltage": batt.get("voltage"),
                                "current_amps": batt.get("current_amps"),
                                "charging": batt.get("charging"),
                                "timestamp": utc_now_iso(),
                            }
                        )

                # Periodic server health status broadcast (every 60s)
                if tick % 60 == 0:
                    await self.broadcast(
                        {
                            "type": "event",
                            "event": "SERVER_STATUS_CHANGED",
                            "uptime": self._uptime_text(),
                            "cpu_temp_c": self.health.read_cpu_temp(),
                            "timestamp": utc_now_iso(),
                        }
                    )
            except Exception as exc:
                logger.error("Monitor loop error: %s", exc)
            await asyncio.sleep(1.0)

    async def run(self) -> None:
        host = self.server_cfg.get("host", "0.0.0.0")
        port = int(self.server_cfg.get("port", 8765))
        ping_interval = int(self.server_cfg.get("ping_interval_seconds", 20))
        ping_timeout = int(self.server_cfg.get("ping_timeout_seconds", 20))

        ssl_ctx: Optional[ssl.SSLContext] = None
        scheme = "ws"
        if self.server_cfg.get("tls", {}).get("enabled", False):
            ssl_ctx = ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER)
            ssl_ctx.minimum_version = ssl.TLSVersion.TLSv1_2
            ssl_ctx.load_cert_chain(
                certfile=self.server_cfg["tls"]["cert_file"],
                keyfile=self.server_cfg["tls"]["key_file"],
            )
            scheme = "wss"
            logger.info("TLS 1.2+ enabled — serving encrypted WSS.")

        monitor_task = asyncio.create_task(self.monitor_loop())
        try:
            async with websockets.serve(
                self.handle_client,
                host,
                port,
                ssl=ssl_ctx,
                max_size=self.max_message_bytes,
                ping_interval=ping_interval,
                ping_timeout=ping_timeout,
            ):
                logger.info(
                    "Smart Home Pro WebSocket Server listening on %s://%s:%d%s (mock_mode=%s)",
                    scheme,
                    host,
                    port,
                    self.ws_path,
                    self.mock_mode,
                )
                await asyncio.Future()  # run forever
        finally:
            monitor_task.cancel()
            self.gpio.cleanup()
            self.db.close()


def _load_json(path: Path) -> dict[str, Any]:
    with open(path, "r", encoding="utf-8") as f:
        return json.load(f)


def main() -> None:
    parser = argparse.ArgumentParser(description="Smart Home Pro Raspberry Pi WebSocket Server")
    parser.add_argument("--server-config", default="config/server_config.example.json")
    parser.add_argument("--hardware-config", default="config/hardware_config.example.json")
    parser.add_argument("--create-admin", action="store_true", help="Interactively create/update admin user")
    args = parser.parse_args()

    base = Path(__file__).parent
    server_cfg = _load_json(base / args.server_config)
    hw_cfg = _load_json(base / args.hardware_config)

    if args.create_admin:
        db = DatabaseManager(server_cfg.get("database_path", "smarthome.db"))
        auth = AuthManager(db)
        username = input("Admin username [admin]: ").strip() or "admin"
        pw = getpass.getpass("Admin password (min 8 chars): ")
        auth.create_or_update_user(username, "Home Administrator", "admin", pw)
        print(f"Admin user '{username}' saved successfully.")
        db.close()
        return

    app = SmartHomeWebSocketServer(server_cfg, hw_cfg)
    asyncio.run(app.run())


if __name__ == "__main__":
    main()
