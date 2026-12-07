# SMART HOME PRO
**Intelligent Living, Simplified.**

A complete smart home automation, security, and backup-power monitoring platform consisting of:

1. **Native Android Client** (`app/` — Kotlin + Jetpack Compose + Material 3)
   - Full **Persian (`fa-IR`) localization** and global **Right-to-Left (RTL)** layout with bundled **Vazirmatn** typography, Persian digits (`۰-۹`), and **Jalali (شمسی)** calendar conversion (from UTC timestamps to the user's local timezone).
   - Persistent bidirectional **WebSocket** transport (`ws://` for LAN, `wss://` with TLS 1.2+ for encrypted remote connections) powered by OkHttp, with native `PING`/`PONG`, JSON heartbeats, unique command IDs (`CMD_0001`, …), exponential-backoff reconnection, automatic post-reconnect full-state sync, and strict **server-confirmed** state updates (no optimistic relay toggles).
   - Isolated **Mock WebSocket Simulator** (`MockSmartHomeTransport`) for previewing and testing real-time relays, motion/door sensors, climate updates, intrusion alarms, power outages, battery status, and hardware faults.
   - Solid-surface **Dark & Light themes** (no glassmorphism) with custom 3D-inspired device illustrations across all 9 hardware categories.

2. **Raspberry Pi 3 Model B+ Companion Server** (`smart-home-server/` — Python 3 `websockets` + SQLite + modular HAL)
   - Supports multiple simultaneous authenticated clients (`PBKDF2-HMAC-SHA256` password hashing + lockout + role-based access control for `DISARM` / `ACK_ALARM`).
   - Parameterized SQLite storage (`schema.sql`, `database.py`).
   - Modular Hardware Abstraction Layer (`hal/hardware_hal.py`) with `mock_mode` support for development off-device.

3. **Shared Protocol Specification** (`smart-home-protocol/PROTOCOL.md`)
   - JSON over WebSocket v2.0 with all protocol keys, message types, and device identifiers in English.

---

## Running the Raspberry Pi WebSocket Server

```bash
cd smart-home-server
python3 -m pip install -r requirements.txt

# Create the initial admin account interactively (never hardcoded)
python3 server.py --create-admin

# Start the WebSocket server (default: ws://0.0.0.0:8765/ws)
python3 server.py
```

For encrypted remote connections (`wss://`), set `"tls": { "enabled": true, "cert_file": "...", "key_file": "..." }` in your server config JSON and enable **WSS** in the Android app's server connection settings.
