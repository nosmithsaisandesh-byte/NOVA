"""
NOVA X280 Companion — Hyprland / CachyOS Desktop Notification & Sync Listener.
"""

from __future__ import annotations

import shutil
import socketserver
import subprocess
from typing import Callable

from .protocol import SyncReminder, decrypt_payload


def dispatch_hyprland_notification(reminder: SyncReminder) -> bool:
    """Send a critical desktop notification via notify-send (dunst / mako / swaync)."""
    notify_bin = shutil.which("notify-send")
    if not notify_bin:
        return False

    summary = f"NOVA // {reminder.repeat_state}"
    body = f"{reminder.title}\nTZ: {reminder.timezone_id}"
    subprocess.run(
        [
            notify_bin,
            "--urgency=critical",
            "--app-name=NOVA",
            summary,
            body,
        ],
        check=False,
    )
    return True


def make_handler(shared_secret: str, on_reminders: Callable[[list[SyncReminder]], None]):
    class NovaSyncHandler(socketserver.StreamRequestHandler):
        def handle(self) -> None:
            line = self.rfile.readline(65536).strip()
            if not line:
                return
            try:
                data = decrypt_payload(line, shared_secret)
                items = [SyncReminder(**item) for item in data.get("reminders", [])]
                on_reminders(items)
                self.wfile.write(b"OK\n")
            except Exception as exc:  # noqa: BLE001
                self.wfile.write(f"ERR:{exc}\n".encode("utf-8"))

    return NovaSyncHandler


def serve(host: str, port: int, shared_secret: str) -> None:
    def handle_items(items: list[SyncReminder]) -> None:
        for item in items:
            if not item.is_completed and item.repeat_state in ("PRE_ALERT", "ALERTING", "REPEATING"):
                dispatch_hyprland_notification(item)

    with socketserver.ThreadingTCPServer((host, port), make_handler(shared_secret, handle_items)) as server:
        server.allow_reuse_address = True
        server.serve_forever()
