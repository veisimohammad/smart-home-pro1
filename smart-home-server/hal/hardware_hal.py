"""Modular Raspberry Pi 3 B+ Hardware Abstraction Layer (HAL).

Includes:
- GPIOManager
- MCP23017Manager
- RelayController
- InputManager
- SecurityMonitor
- PowerMonitor
- BatteryMonitor
- HardwareHealthMonitor

Strictly separates MOCK mode from REAL hardware mode.
SAFETY WARNING: Raspberry Pi GPIO is 3.3V logic ONLY. Never connect 5V or mains AC directly.
"""

from __future__ import annotations

import logging
from datetime import datetime, timezone
from pathlib import Path
from typing import Any, Optional

logger = logging.getLogger("smarthome.hal")


def _utc_now() -> str:
    return datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")


class GPIOManager:
    """Safe 3.3V GPIO initialization wrapper (uses RPi.GPIO only in real mode)."""

    def __init__(self, mock_mode: bool = True) -> None:
        self.mock_mode = mock_mode
        self._gpio = None
        if not mock_mode:
            try:
                import RPi.GPIO as GPIO  # type: ignore

                GPIO.setwarnings(False)
                GPIO.setmode(GPIO.BCM)
                self._gpio = GPIO
                logger.info("GPIOManager initialized in REAL BCM 3.3V mode.")
            except Exception as exc:
                raise RuntimeError(f"Failed to initialize RPi.GPIO: {exc}") from exc
        else:
            logger.info("GPIOManager initialized in MOCK mode (no physical pins driven).")

    def setup_input(self, bcm_pin: int, pull_up: bool = True) -> None:
        if self._gpio is not None:
            pud = self._gpio.PUD_UP if pull_up else self._gpio.PUD_DOWN
            self._gpio.setup(bcm_pin, self._gpio.IN, pull_up_down=pud)

    def read_input(self, bcm_pin: int) -> Optional[bool]:
        if self._gpio is None:
            return None
        return bool(self._gpio.input(bcm_pin))

    def cleanup(self) -> None:
        if self._gpio is not None:
            self._gpio.cleanup()


class MCP23017Manager:
    """16-bit I2C GPIO expander driver (Port A = CH1..8, Port B = CH9..16)."""

    IODIRA = 0x00
    IODIRB = 0x01
    OLATA = 0x14
    OLATB = 0x15
    GPIOA = 0x12
    GPIOB = 0x13

    def __init__(self, i2c_bus: int = 1, address: int = 0x20, active_low: bool = True, mock_mode: bool = True) -> None:
        self.i2c_bus = i2c_bus
        self.address = address
        self.active_low = active_low
        self.mock_mode = mock_mode
        self._bus = None
        self._mock_port_a = 0xFF if active_low else 0x00
        self._mock_port_b = 0xFF if active_low else 0x00

        if not mock_mode:
            import smbus2  # type: ignore

            self._bus = smbus2.SMBus(i2c_bus)
            # Pre-load safe OFF output latches before configuring pins as outputs
            safe_val = 0xFF if active_low else 0x00
            self._bus.write_byte_data(address, self.OLATA, safe_val)
            self._bus.write_byte_data(address, self.OLATB, safe_val)
            self._bus.write_byte_data(address, self.IODIRA, 0x00)
            self._bus.write_byte_data(address, self.IODIRB, 0x00)
            logger.info("MCP23017 initialized at I2C bus=%d addr=0x%02X (active_low=%s)", i2c_bus, address, active_low)

    def write_channel(self, channel: int, turn_on: bool) -> bool:
        if not 1 <= channel <= 16:
            raise ValueError(f"Channel out of range: {channel}")
        bit = (channel - 1) % 8
        is_port_a = channel <= 8
        pin_high = (not turn_on) if self.active_low else turn_on

        if self.mock_mode:
            reg = self._mock_port_a if is_port_a else self._mock_port_b
            reg = (reg | (1 << bit)) if pin_high else (reg & ~(1 << bit))
            if is_port_a:
                self._mock_port_a = reg
            else:
                self._mock_port_b = reg
            return self.read_channel(channel) == turn_on

        olat = self.OLATA if is_port_a else self.OLATB
        current = self._bus.read_byte_data(self.address, olat)
        updated = (current | (1 << bit)) if pin_high else (current & ~(1 << bit))
        self._bus.write_byte_data(self.address, olat, updated)
        # Read back hardware latch to verify state before acknowledging
        return self.read_channel(channel) == turn_on

    def read_channel(self, channel: int) -> bool:
        bit = (channel - 1) % 8
        is_port_a = channel <= 8
        if self.mock_mode:
            reg = self._mock_port_a if is_port_a else self._mock_port_b
        else:
            gpio_reg = self.GPIOA if is_port_a else self.GPIOB
            reg = self._bus.read_byte_data(self.address, gpio_reg)
        pin_high = bool((reg >> bit) & 1)
        return (not pin_high) if self.active_low else pin_high


class RelayController:
    """16-channel relay controller with hardware polarity config & readback confirmation."""

    def __init__(self, expander: MCP23017Manager, enabled_outputs: bool = True) -> None:
        self.expander = expander
        self.enabled_outputs = enabled_outputs

    def set_channel(self, channel: int, turn_on: bool) -> tuple[bool, str]:
        if not self.enabled_outputs:
            return False, "Physical outputs disabled in hardware_config.json until polarity is verified."
        try:
            confirmed = self.expander.write_channel(channel, turn_on)
            actual = self.expander.read_channel(channel)
            return confirmed, "ON" if actual else "OFF"
        except Exception as exc:
            logger.error("Relay CH%d write error: %s", channel, exc)
            return False, "ERROR"

    def get_channel(self, channel: int) -> str:
        return "ON" if self.expander.read_channel(channel) else "OFF"



class InputManager:
    """Reads digital inputs (magnetic reed contacts & 3.3V PIR motion sensors)."""

    def __init__(self, gpio: GPIOManager, sensor_defs: list[dict[str, Any]]) -> None:
        self.gpio = gpio
        self.sensor_defs = sensor_defs

        for s in sensor_defs:
            pin = int(s["bcm_pin"])
            self.gpio.setup_input(
                pin,
                pull_up=bool(s.get("pull_up", True))
            )

    def _read_sensor_state(self, sensor_id: str) -> tuple[Optional[bool], bool]:
        """Return (triggered, online) for a sensor."""

        sensor = next(
            (s for s in self.sensor_defs if str(s["id"]) == str(sensor_id)),
            None
        )

        if sensor is None:
            return None, False

        raw = self.gpio.read_input(int(sensor["bcm_pin"]))

        # MOCK mode: sensor is simulated as inactive and online.
        if raw is None:
            if self.gpio.mock_mode:
                return False, True
            return None, False

        active_high = bool(sensor.get("active_high", True))
        triggered = raw if active_high else not raw

        return triggered, True

    def read_sensor(self, sensor_id: str) -> Optional[bool]:
        """Read one sensor. Returns None if unknown or offline."""
        triggered, online = self._read_sensor_state(sensor_id)

        if not online:
            return None

        return triggered

    def read_all(self) -> list[dict[str, Any]]:
        now = _utc_now()
        results: list[dict[str, Any]] = []

        for s in self.sensor_defs:
            sensor_id = str(s["id"])
            triggered, online = self._read_sensor_state(sensor_id)

            zone_id = s.get("zone_id", s.get("zone", "default"))

            results.append(
                {
                    "id": sensor_id,
                    "name": s.get("name", sensor_id),
                    "type": s.get("type", "UNKNOWN"),
                    "zone_id": zone_id,
                    "zone_name": s.get("zone_name", zone_id),
                    "gpio": f"GPIO{s['bcm_pin']}",
                    "triggered": bool(triggered) if online else False,
                    "online": online,
                    "last_updated": now,
                }
            )

        return results



class SecurityMonitor:
    def __init__(self, input_mgr: InputManager, zones: list[dict[str, Any]]) -> None:
        self.input_mgr = input_mgr
        self.zones = zones
        self.state = "DISARMED"
        self.intrusion_zone: Optional[str] = None

    def arm(self) -> str:
        self.state = "ARMED"
        self.intrusion_zone = None
        return self.state

    def disarm(self) -> str:
        self.state = "DISARMED"
        self.intrusion_zone = None
        return self.state

    def acknowledge_alarm(self) -> str:
        self.state = "SECURE"
        self.intrusion_zone = None
        return self.state

    def poll(self) -> Optional[dict[str, Any]]:
        sensors = self.input_mgr.read_all()
        if self.state == "ARMED":
            for s in sensors:
                if s["triggered"]:
                    self.state = "INTRUSION_DETECTED"
                    self.intrusion_zone = s["zone_id"]
                    return {
                        "type": "event",
                        "event": "INTRUSION_DETECTED",
                        "zone": s["zone_id"],
                        "sensor": s["name"],
                        "timestamp": _utc_now(),
                    }
        return None

    def snapshot(self) -> dict[str, Any]:
        sensors = self.input_mgr.read_all()
        zone_rows = []
        for z in self.zones:
            zs = [s for s in sensors if s["zone_id"] == z["id"]]
            zone_rows.append(
                {
                    "id": z["id"],
                    "name": z["name"],
                    "enabled": z.get("enabled", True),
                    "sensor_count": len(zs),
                    "triggered_count": sum(1 for s in zs if s["triggered"]),
                    "offline_count": sum(1 for s in zs if not s["online"]),
                }
            )
        return {
            "state": self.state,
            "intrusion_zone": self.intrusion_zone,
            "zones": zone_rows,
            "sensors": sensors,
        }


class PowerMonitor:
    """Isolated low-voltage AC mains detector (e.g., optocoupler output -> 3.3V GPIO)."""

    def __init__(self, gpio: GPIOManager, bcm_pin: int = 26, active_low: bool = True) -> None:
        self.gpio = gpio
        self.bcm_pin = bcm_pin
        self.active_low = active_low
        self.gpio.setup_input(bcm_pin, pull_up=True)
        self.is_available = True
        self.total_failures = 0
        self.last_failure_utc: Optional[str] = None
        self.last_restoration_utc: Optional[str] = None

    def read_status(self) -> dict[str, Any]:
        raw = self.gpio.read_input(self.bcm_pin)
        if raw is not None:
            self.is_available = (not raw) if self.active_low else raw
        state = "MAIN_POWER_AVAILABLE" if self.is_available else "POWER_FAILURE_DETECTED"
        return {
            "state": state,
            "available": self.is_available,
            "outage_seconds": None,
            "total_failures": self.total_failures,
            "last_failure": self.last_failure_utc,
            "last_restoration": self.last_restoration_utc,
        }


class BatteryMonitor:
    """UPS backup battery telemetry via INA219 I2C sensor. Never fabricates missing fields."""

    def __init__(self, i2c_address: int = 0x40, mock_mode: bool = True) -> None:
        self.i2c_address = i2c_address
        self.mock_mode = mock_mode
        self._ina = None
        if not mock_mode:
            try:
                from ina219 import INA219  # type: ignore

                self._ina = INA219(shunt_ohms=0.1, address=i2c_address)
                self._ina.configure()
            except Exception as exc:
                logger.warning("BatteryMonitor INA219 unavailable: %s", exc)

    def read_status(self) -> dict[str, Any]:
        if self.mock_mode:
            return {
                "state": "CHARGING",
                "percentage": 92,
                "voltage": 12.64,
                "current_amps": 0.48,
                "health_percent": None,  # Unavailable on basic INA219 -> client renders NOT AVAILABLE
                "estimated_minutes": None,
                "charging": True,
            }
        if self._ina is None:
            return {
                "state": "BATTERY_SENSOR_OFFLINE",
                "percentage": None,
                "voltage": None,
                "current_amps": None,
                "health_percent": None,
                "estimated_minutes": None,
                "charging": None,
            }
        voltage = round(float(self._ina.voltage()), 2)
        current_a = round(float(self._ina.current()) / 1000.0, 2)
        charging = current_a >= 0
        pct = int(max(0, min(100, ((voltage - 10.8) / (12.7 - 10.8)) * 100)))
        if pct <= 10 and not charging:
            state = "CRITICAL_BATTERY"
        elif pct <= 20 and not charging:
            state = "LOW_BATTERY"
        elif charging and pct >= 99:
            state = "FULL"
        else:
            state = "CHARGING" if charging else "DISCHARGING"
        return {
            "state": state,
            "percentage": pct,
            "voltage": voltage,
            "current_amps": current_a,
            "health_percent": None,
            "estimated_minutes": None,
            "charging": charging,
        }


class HardwareHealthMonitor:
    """Reports Raspberry Pi CPU temperature, uptime, and attached board status."""

    def __init__(self, mock_mode: bool = True) -> None:
        self.mock_mode = mock_mode

    def read_cpu_temp(self) -> Optional[float]:
        thermal = Path("/sys/class/thermal/thermal_zone0/temp")
        if thermal.exists():
            try:
                return round(int(thermal.read_text().strip()) / 1000.0, 1)
            except Exception:
                return None
        return 46.5 if self.mock_mode else None

    def get_boards(self, mcp_addr: int, batt_addr: int) -> list[dict[str, Any]]:
        return [
            {
                "id": "hw_rpi",
                "name": "Central Controller",
                "model": "Raspberry Pi 3 Model B+",
                "bus": "SYSTEM / LAN",
                "pins": "40-Pin 3.3V Header",
                "health": "HEALTHY",
                "details": "MOCK mode" if self.mock_mode else "REAL hardware mode",
                "safety_note": "GPIO is strictly 3.3V logic.",
            },
            {
                "id": "hw_mcp",
                "name": "GPIO Expander",
                "model": "MCP23017",
                "bus": f"I2C-1 (0x{mcp_addr:02X})",
                "pins": "SDA=GPIO2, SCL=GPIO3",
                "health": "HEALTHY",
                "details": "16-channel output expansion for relay module",
                "safety_note": "Power at 3.3V for direct RPi I2C compatibility.",
            },
            {
                "id": "hw_batt",
                "name": "Battery Monitor",
                "model": "INA219 I2C Sensor",
                "bus": f"I2C-1 (0x{batt_addr:02X})",
                "pins": "SDA=GPIO2, SCL=GPIO3",
                "health": "HEALTHY",
                "details": "Measures UPS voltage & current",
                "safety_note": "Unsupported fields return null (NOT AVAILABLE).",
            },
        ]
