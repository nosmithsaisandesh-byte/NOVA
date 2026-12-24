# NOVA // X280 Linux Companion (`nova-sync`)

Lightweight encrypted sync receiver and Hyprland desktop notification dispatcher for **ThinkPad X280 (CachyOS / Hyprland)**.

## Run

```bash
export NOVA_SYNC_SECRET="your-shared-pair-secret"
PYTHONPATH=. python3 -m nova_sync.cli listen --port 7741
```

## Run Tests

```bash
PYTHONPATH=. python3 -m unittest discover -s tests
```
