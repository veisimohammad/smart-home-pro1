# SMART HOME PRO — WebSocket JSON Protocol Specification (v2.0)

## 1. Transport Layer

- **Protocol:** Persistent bidirectional **WebSocket** (`RFC 6455`)
  - Local LAN development: `ws://<host>:8765/ws`
  - Encrypted remote / production: `wss://<host>:8765/ws` (TLS 1.2+)
- **Encoding:** UTF-8 JSON text frames (one JSON object per frame)
- **Max Frame Size:** `262,144` bytes (256 KB)
- **Keep-Alive:**
  - Native WebSocket `PING` / `PONG` frames (every 15–20 seconds)
  - Application-level JSON `heartbeat` frames (every 20 seconds; 60s server timeout)
- **Language Rule:** All JSON keys, message types, device identifiers, event names, and protocol values are **strictly English**. User-facing display text is localized on the client (`fa-IR` RTL).

---

## 2. Message Types

| `type` | Direction | Description |
| :--- | :--- | :--- |
| `authentication` | Client → Server | Mandatory first message to authenticate session |
| `command` | Client → Server | Hardware or security control command with unique `id` (`CMD_0001`, …) |
| `response` | Server → Client | Command/authentication acknowledgment correlated by `id` |
| `status_request` | Client → Server | Request complete synchronized snapshot (automatically sent on reconnect) |
| `status_update` | Server → Client | Full system snapshot (rooms, devices, security, power, battery, hardware) |
| `event` | Server → Client | Unsolicited real-time broadcast to all authenticated clients |
| `heartbeat` | Bidirectional | Application-level keep-alive with UTC ISO-8601 timestamp |
| `error` | Server → Client | Protocol or authorization error frame |

---

## 3. Authentication

Unauthenticated connections receive `ERR_UNAUTHORIZED` on any message other than `authentication` or `heartbeat`.

**Client → Server:**
```json
{
  "type": "authentication",
  "id": "CMD_0001",
  "username": "admin",
  "password": "<user-password>",
  "client": "android-ws-client",
  "protocol_version": "2.0"
}
```

**Server → Client (Success):**
```json
{
  "type": "response",
  "id": "CMD_0001",
  "success": true,
  "username": "admin",
  "display_name": "Home Administrator",
  "role": "admin",
  "expires_at": "2026-12-08T12:00:00Z",
  "protocol_version": "2.0",
  "server_version": "2.0.0",
  "message": "Authenticated"
}
```

---

## 4. Commands & Readback Acknowledgment

> **Critical Rule:** Clients MUST NOT display a relay or security state as changed until receiving a `response` with `"success": true` or a matching broadcast `event` confirmed by server hardware readback.

### Relay Control
```json
{ "type": "command", "id": "CMD_0002", "device": "relay", "channel": 3, "action": "ON" }
```
**Response:**
```json
{ "type": "response", "id": "CMD_0002", "success": true, "device": "relay", "channel": 3, "state": "ON" }
```

### Bulk Relay Control
```json
{ "type": "command", "id": "CMD_0003", "device": "relay_bulk", "channels": [1, 2, 3], "action": "OFF" }
```

### Security Control (`DISARM` and `ACK_ALARM` require `admin` role)
```json
{ "type": "command", "id": "CMD_0004", "device": "security", "action": "ARM" }
```

### Scene Execution
```json
{ "type": "command", "id": "CMD_0005", "device": "scene", "scene_id": "scene_night", "action": "EXECUTE" }
```

### Full Status Sync
```json
{ "type": "status_request", "id": "CMD_0006" }
```

---

## 5. Real-Time Server Broadcast Events

All timestamps use **UTC ISO-8601** (`YYYY-MM-DDTHH:MM:SSZ`); clients convert them to the user's local timezone and Jalali (شمسی) calendar for display.

- **`RELAY_STATE_CHANGED`** — `channel` (1..16), `state` (`ON`/`OFF`), optional `power_watts`
- **`MOTION_DETECTED` / `MOTION_CLEARED`** — `sensor_id`, `sensor`, `zone`, `triggered`
- **`DOOR_SENSOR_CHANGED` / `WINDOW_SENSOR_CHANGED`** — `sensor_id`, `sensor`, `zone`, `open`
- **`INTRUSION_DETECTED`** — `zone`, `sensor`, `timestamp`
- **`SECURITY_STATE_CHANGED`** — `state` (`SECURE`, `ARMED`, `DISARMED`, `ALARM_TRIGGERED`, `ALARM_ACKNOWLEDGED`, `SENSOR_OFFLINE`), `description`
- **`POWER_FAILURE` / `POWER_RESTORED`** — `status` (`DETECTED`/`RESTORED`)
- **`BATTERY_STATUS_CHANGED`** — `percentage`, `voltage`, `current_amps`, `charging`
- **`CLIMATE_UPDATED`** (alias `TEMPERATURE_HUMIDITY_UPDATED`) — `room_id`, `temperature_c`, `humidity`
- **`SENSOR_OFFLINE`** — `sensor_id`, `sensor`, `zone`
- **`HARDWARE_FAILURE` / `HARDWARE_STATUS_CHANGED`** — `module_id`, `module`, `health` (`OK`/`WARNING`/`ERROR`/`OFFLINE`), `detail`
- **`SERVER_STATUS_CHANGED`** — `uptime`, `cpu_temp_c`, optional `message`
