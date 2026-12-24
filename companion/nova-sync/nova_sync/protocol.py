"""
NOVA X280 Companion — Encrypted Sync Protocol
Authenticated encryption for LAN synchronization between Redmi Note 13 Pro+ 5G and ThinkPad X280.
"""

from __future__ import annotations

import base64
import hashlib
import hmac
import json
import os
import struct
from dataclasses import asdict, dataclass
from typing import Any


@dataclass(frozen=True)
class SyncReminder:
    id: int
    title: str
    scheduled_at_millis: int
    timezone_id: str
    is_completed: bool
    repeat_state: str
    schedule_generation: int


def derive_keys(shared_secret: str, salt: bytes) -> tuple[bytes, bytes]:
    """Derive separate 32-byte encryption and MAC keys using PBKDF2-HMAC-SHA256."""
    material = hashlib.pbkdf2_hmac(
        "sha256",
        shared_secret.encode("utf-8"),
        salt,
        100_000,
        dklen=64,
    )
    return material[:32], material[32:]


def _keystream(enc_key: bytes, nonce: bytes, length: int) -> bytes:
    blocks: list[bytes] = []
    counter = 0
    while sum(len(b) for b in blocks) < length:
        blocks.append(hashlib.sha256(enc_key + nonce + struct.pack(">Q", counter)).digest())
        counter += 1
    return b"".join(blocks)[:length]


def encrypt_payload(payload: dict[str, Any], shared_secret: str) -> bytes:
    """Encrypt and authenticate a JSON sync payload (Encrypt-then-MAC)."""
    salt = os.urandom(16)
    nonce = os.urandom(16)
    enc_key, mac_key = derive_keys(shared_secret, salt)

    plaintext = json.dumps(payload, separators=(",", ":"), sort_keys=True).encode("utf-8")
    stream = _keystream(enc_key, nonce, len(plaintext))
    ciphertext = bytes(a ^ b for a, b in zip(plaintext, stream))

    header = b"NOVA1" + salt + nonce
    tag = hmac.new(mac_key, header + ciphertext, hashlib.sha256).digest()
    return base64.b64encode(header + tag + ciphertext)


def decrypt_payload(token: bytes, shared_secret: str) -> dict[str, Any]:
    """Verify MAC and decrypt a NOVA sync envelope."""
    raw = base64.b64decode(token, validate=True)
    if len(raw) < 5 + 16 + 16 + 32:
        raise ValueError("Truncated NOVA sync packet")
    if raw[:5] != b"NOVA1":
        raise ValueError("Invalid NOVA sync protocol header")

    salt = raw[5:21]
    nonce = raw[21:37]
    tag = raw[37:69]
    ciphertext = raw[69:]

    enc_key, mac_key = derive_keys(shared_secret, salt)
    expected_tag = hmac.new(mac_key, raw[:37] + ciphertext, hashlib.sha256).digest()
    if not hmac.compare_digest(tag, expected_tag):
        raise ValueError("NOVA sync authentication failed (tampered or wrong secret)")

    stream = _keystream(enc_key, nonce, len(ciphertext))
    plaintext = bytes(a ^ b for a, b in zip(ciphertext, stream))
    return json.loads(plaintext.decode("utf-8"))
