"""CLI entrypoint for NOVA X280 Linux Companion."""

from __future__ import annotations

import argparse
import os

from .daemon import dispatch_hyprland_notification, serve
from .protocol import SyncReminder


def main() -> None:
    parser = argparse.ArgumentParser(prog="nova-sync", description="NOVA X280 Linux Companion")
    sub = parser.add_subparsers(dest="command", required=True)

    listen_cmd = sub.add_parser("listen", help="Start encrypted LAN sync listener")
    listen_cmd.add_argument("--host", default="0.0.0.0")
    listen_cmd.add_argument("--port", type=int, default=7741)
    listen_cmd.add_argument("--secret", default=os.environ.get("NOVA_SYNC_SECRET", ""))

    test_cmd = sub.add_parser("test-alert", help="Send a test Hyprland notification")
    test_cmd.add_argument("--title", default="Carry maths book")

    args = parser.parse_args()
    if args.command == "listen":
        if not args.secret:
            raise SystemExit("NOVA_SYNC_SECRET or --secret is required.")
        print(f"NOVA // X280 companion listening on {args.host}:{args.port}")
        serve(args.host, args.port, args.secret)
    elif args.command == "test-alert":
        ok = dispatch_hyprland_notification(
            SyncReminder(
                id=1,
                title=args.title,
                scheduled_at_millis=0,
                timezone_id="Asia/Kolkata",
                is_completed=False,
                repeat_state="ALERTING",
                schedule_generation=1,
            )
        )
        print("Notification dispatched" if ok else "notify-send not found")


if __name__ == "__main__":
    main()
