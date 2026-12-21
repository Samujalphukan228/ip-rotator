# Changelog

All notable changes to IP Rotator are documented here.
This project follows [Semantic Versioning](https://semver.org/) and pre-release suffixes (`-alpha01`, `-beta01`, …).

## [0.1.0-alpha01] — 2026-12-21 — **Alpha testing**

First public alpha release. Expect rough edges; please report bugs via GitHub Issues.

### Added
- **Auto-rotate mode:** cycles through all imported server configs and changes the public IP every **20 seconds** by default (10 / 20 / 30 / 60s selectable), with a live countdown ring and current-IP display.
- **Location mode:** pick a specific server/location and stay connected to it.
- Config import at runtime via the Android file picker (`.conf` files, validated with WireGuard's own parser) or bundled in `app/src/main/assets/servers/`.
- Optional `# Name:` and `# Location:` header comments in `.conf` files for labels and country flags.
- Foreground service (with notification + Stop action) so rotation keeps running with the screen off.
- Free server installer script: `server/setup-wireguard.sh` (installs WireGuard, NAT, firewall, and prints a ready phone config).
- GitHub Actions workflows: debug APK build on push, pre-release APK on tags (`v*-alpha*`, `v*-beta*`, `v*-rc*`).

### Known limitations (alpha)
- Tunnels are IPv4-only (`AllowedIPs = 0.0.0.0/0`); IPv6 is blocked while connected.
- Each rotation briefly interrupts the connection (~1–2s while WireGuard reconnects).
- No kill switch UI, no per-app split tunneling, no QR-code scanning (import `.conf` files instead).
- Free VPS tiers usually provide multiple IPs but only one region per provider.
- Alpha builds are debug-signed; a later signed build may require uninstalling/reinstalling.

### Security
- No telemetry, no analytics, no accounts. Configs stay on the device.
