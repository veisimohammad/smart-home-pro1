-- Smart Home Pro — Raspberry Pi SQLite Database Schema
-- All timestamps are stored consistently in UTC ISO-8601 format (YYYY-MM-DDTHH:MM:SSZ).

PRAGMA journal_mode = WAL;
PRAGMA foreign_keys = ON;

CREATE TABLE IF NOT EXISTS users (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    username TEXT NOT NULL UNIQUE,
    display_name TEXT NOT NULL,
    role TEXT NOT NULL CHECK (role IN ('admin', 'standard')),
    password_salt TEXT NOT NULL,
    password_hash TEXT NOT NULL,
    is_active INTEGER NOT NULL DEFAULT 1,
    created_at_utc TEXT NOT NULL,
    last_login_utc TEXT
);

CREATE TABLE IF NOT EXISTS rooms (
    id TEXT PRIMARY KEY,
    name TEXT NOT NULL,
    icon TEXT NOT NULL DEFAULT 'other',
    sort_order INTEGER NOT NULL DEFAULT 0,
    created_at_utc TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS devices (
    id TEXT PRIMARY KEY,
    channel INTEGER NOT NULL UNIQUE CHECK (channel BETWEEN 1 AND 16),
    name TEXT NOT NULL,
    type TEXT NOT NULL CHECK (type IN ('LIGHT', 'SMART_PLUG')),
    room_id TEXT NOT NULL REFERENCES rooms(id) ON UPDATE CASCADE,
    icon_key TEXT NOT NULL DEFAULT 'CEILING_LIGHT',
    supports_power_meter INTEGER NOT NULL DEFAULT 0,
    is_online INTEGER NOT NULL DEFAULT 1,
    updated_at_utc TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS relay_states (
    channel INTEGER PRIMARY KEY CHECK (channel BETWEEN 1 AND 16),
    state TEXT NOT NULL CHECK (state IN ('ON', 'OFF')),
    power_watts REAL,
    energy_kwh_today REAL,
    confirmed_by_hardware INTEGER NOT NULL DEFAULT 0,
    updated_at_utc TEXT NOT NULL,
    updated_by TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS sensor_readings (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    sensor_id TEXT NOT NULL,
    sensor_type TEXT NOT NULL,
    value_numeric REAL,
    value_text TEXT,
    is_online INTEGER NOT NULL DEFAULT 1,
    recorded_at_utc TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS security_zones (
    id TEXT PRIMARY KEY,
    name TEXT NOT NULL,
    is_enabled INTEGER NOT NULL DEFAULT 1,
    require_auth_to_bypass INTEGER NOT NULL DEFAULT 1
);

CREATE TABLE IF NOT EXISTS security_events (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    event_type TEXT NOT NULL,
    zone_id TEXT,
    sensor_id TEXT,
    description TEXT NOT NULL,
    severity TEXT NOT NULL CHECK (severity IN ('NORMAL', 'INFO', 'WARNING', 'CRITICAL')),
    acknowledged INTEGER NOT NULL DEFAULT 0,
    acknowledged_by TEXT,
    acknowledged_at_utc TEXT,
    timestamp_utc TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS power_events (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    event_type TEXT NOT NULL CHECK (event_type IN ('POWER_FAILURE', 'POWER_RESTORED', 'SENSOR_OFFLINE')),
    duration_seconds INTEGER,
    description TEXT NOT NULL,
    timestamp_utc TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS battery_history (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    state TEXT NOT NULL,
    percentage INTEGER,
    voltage REAL,
    current_amps REAL,
    health_percent INTEGER,
    estimated_minutes INTEGER,
    is_charging INTEGER,
    timestamp_utc TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS scenes (
    id TEXT PRIMARY KEY,
    name TEXT NOT NULL UNIQUE,
    subtitle TEXT NOT NULL DEFAULT '',
    actions_json TEXT NOT NULL,
    security_target TEXT CHECK (security_target IN ('ARM', 'DISARM') OR security_target IS NULL),
    requires_auth INTEGER NOT NULL DEFAULT 0,
    created_at_utc TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS automation_rules (
    id TEXT PRIMARY KEY,
    name TEXT NOT NULL,
    trigger_type TEXT NOT NULL,
    trigger_config_json TEXT NOT NULL,
    actions_json TEXT NOT NULL,
    is_enabled INTEGER NOT NULL DEFAULT 1,
    is_security_related INTEGER NOT NULL DEFAULT 0,
    requires_explicit_auth INTEGER NOT NULL DEFAULT 0,
    last_run_utc TEXT
);

CREATE TABLE IF NOT EXISTS notifications (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    title TEXT NOT NULL,
    description TEXT NOT NULL,
    category TEXT NOT NULL,
    severity TEXT NOT NULL CHECK (severity IN ('NORMAL', 'INFO', 'WARNING', 'CRITICAL')),
    related_target TEXT NOT NULL,
    is_read INTEGER NOT NULL DEFAULT 0,
    timestamp_utc TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS hardware_boards (
    id TEXT PRIMARY KEY,
    name TEXT NOT NULL,
    model TEXT NOT NULL,
    bus_interface TEXT NOT NULL,
    pin_mapping TEXT NOT NULL,
    health_status TEXT NOT NULL,
    last_error TEXT,
    last_check_utc TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS system_logs (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    level TEXT NOT NULL,
    module TEXT NOT NULL,
    message TEXT NOT NULL,
    timestamp_utc TEXT NOT NULL
);
