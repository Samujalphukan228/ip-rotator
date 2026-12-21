## 🧪 Alpha testing build

This is an **alpha pre-release** for early testing. Expect bugs and breaking changes.

### Install
1. Download the `.apk` asset below on your Android 8.0+ phone.
2. Allow *Install unknown apps* for your browser/file manager when prompted.
3. Open the app, grant the VPN permission request, then **Import .conf files** (see the README for the free server setup script).
4. Try both modes: **Auto-rotate** (default 20s) and **Location**.

Verify the download (optional):
```bash
sha256sum -c ip-rotator-*.apk.sha256
```

### Please test
- Auto-rotate at 10s / 20s / 30s / 60s; does the shown public IP change on each switch?
- Screen-off rotation for 10+ minutes (keep the notification visible).
- Switching servers in Location mode, and switching mode while connected.
- Importing and deleting `.conf` files; a config with no `# Name:` / `# Location:` comments.
- Android 13+ notification permission denied — does the VPN still work?

### Report bugs
Open an issue with the **Bug report** template: https://github.com/Samujalphukan228/ip-rotator/issues/new/choose

Include your Android version/phone model, steps to reproduce, and (if possible) `adb logcat -s RotatorService RotatorTunnel GoBackend`.

### Known alpha limitations
- Rotation briefly interrupts the connection (~1–2s per switch).
- IPv4-only tunnel; IPv6 is blocked while connected.
- No kill-switch UI, no split tunneling, no QR import.
- Debug-signed APK — a future signed build may need a fresh install.
