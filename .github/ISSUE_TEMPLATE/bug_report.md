---
name: Bug report
about: Report a problem with an IP Rotator alpha build
labels: bug, alpha
---

**Describe the bug**
A clear and simple description of what went wrong.

**Steps to reproduce**
1. Mode: Auto-rotate / Location
2. Interval (if auto): 10s / 20s / 30s / 60s
3. What you did…
4. What happened instead…

**Expected behavior**
What you expected to happen.

**Device info**
- App version (Settings → Apps → IP Rotator, or the release tag):
- Phone model:
- Android version:
- Network: Wi-Fi / mobile data / carrier name
- VPN server setup: Oracle Always Free / GCP / other, how many configs

**Logs (optional)**
```
adb logcat -s RotatorService RotatorTunnel GoBackend
```

**Checklist**
- [ ] I am testing an alpha pre-release
- [ ] I checked the README troubleshooting section
- [ ] I removed any private keys / server IPs from logs before pasting
