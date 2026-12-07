"""Secure password hashing (PBKDF2-HMAC-SHA256), role checks, and failed-login lockout."""

from __future__ import annotations

import hashlib
import hmac
import secrets
import time
from dataclasses import dataclass
from datetime import datetime, timedelta, timezone
from typing import Optional

from database import DatabaseManager

PBKDF2_ITERATIONS = 310_000
MAX_FAILED_ATTEMPTS = 5
LOCKOUT_SECONDS = 300
SESSION_TTL_HOURS = 12


@dataclass
class AuthenticatedClient:
    username: str
    display_name: str
    role: str  # 'admin' | 'standard'
    expires_at_epoch: float
    expires_at_utc: str

    def is_expired(self) -> bool:
        return time.time() >= self.expires_at_epoch

    def is_admin(self) -> bool:
        return self.role == "admin"


def hash_password(password: str, salt_hex: Optional[str] = None) -> tuple[str, str]:
    salt = bytes.fromhex(salt_hex) if salt_hex else secrets.token_bytes(16)
    digest = hashlib.pbkdf2_hmac("sha256", password.encode("utf-8"), salt, PBKDF2_ITERATIONS)
    return salt.hex(), digest.hex()


def verify_password(password: str, salt_hex: str, expected_hash_hex: str) -> bool:
    _, computed = hash_password(password, salt_hex)
    return hmac.compare_digest(computed, expected_hash_hex)


class AuthManager:
    def __init__(self, db: DatabaseManager) -> None:
        self.db = db
        self._failed_attempts: dict[str, list[float]] = {}

    def create_or_update_user(self, username: str, display_name: str, role: str, password: str) -> None:
        if role not in ("admin", "standard"):
            raise ValueError("Role must be 'admin' or 'standard'")
        if len(password) < 8:
            raise ValueError("Password must be at least 8 characters long")
        salt, pw_hash = hash_password(password)
        self.db.upsert_user(username.strip(), display_name.strip(), role, salt, pw_hash)

    def authenticate(self, username: str, password: str, peer_ip: str) -> tuple[Optional[AuthenticatedClient], str]:
        key = f"{peer_ip}:{username.strip().lower()}"
        now = time.time()
        recent = [t for t in self._failed_attempts.get(key, []) if now - t < LOCKOUT_SECONDS]
        self._failed_attempts[key] = recent

        if len(recent) >= MAX_FAILED_ATTEMPTS:
            wait_sec = int(LOCKOUT_SECONDS - (now - recent[0]))
            return None, f"Too many failed login attempts. Try again in {wait_sec}s."

        user = self.db.get_user(username.strip())
        if not user or not verify_password(password, user["password_salt"], user["password_hash"]):
            recent.append(now)
            self._failed_attempts[key] = recent
            self.db.log_system("WARNING", "auth", f"Failed TCP auth for user='{username}' from {peer_ip}")
            return None, "Invalid username or password."

        self._failed_attempts.pop(key, None)
        self.db.record_login(user["username"])
        expires_dt = datetime.now(timezone.utc) + timedelta(hours=SESSION_TTL_HOURS)
        return (
            AuthenticatedClient(
                username=user["username"],
                display_name=user["display_name"],
                role=user["role"],
                expires_at_epoch=expires_dt.timestamp(),
                expires_at_utc=expires_dt.strftime("%Y-%m-%dT%H:%M:%SZ"),
            ),
            "Authenticated",
        )
