# IP Rotator

An Android VPN client built on the official open-source **WireGuard** tunnel library, with two modes:

| Mode | What it does |
|---|---|
| **Auto-rotate** | Cycles through all your server configs and changes the IP every **20 seconds** (10 / 20 / 30 / 60s selectable). |
| **Location** | Lets you pick one server/location from your list and stay connected to it. |

> ### 🧪 Alpha testing — `v0.1.0-alpha01`
> This project is in **alpha**. Grab the test APK from the [**Releases page**](https://github.com/Samujalphukan228/ip-rotator/releases), install it on an Android 8.0+ phone (allow *Install unknown apps* when asked), and try both modes.
> Please report bugs with the [Bug report template](https://github.com/Samujalphukan228/ip-rotator/issues/new/choose). See [CHANGELOG.md](CHANGELOG.md) for what's new and known limitations.

Everything in this project is free: the app is open source and the servers are free-tier VMs running WireGuard.

```
┌─────────────┐   WireGuard    ┌──────────────────────┐   ┌────────────┐
│  Android    │ ─────────────► │ Free VPS #1 (US)     │ ─►│  Internet  │
│  IP Rotator │ ◄───────────── │ Free VPS #2 (Germany)│ ◄─│  (new IP)  │
└─────────────┘   rotates 20s  │ Free VPS #3 (Asia)   │   └────────────┘
                               └──────────────────────┘
```

---

## Part 1 — Get free servers (once per server)

You need one small VM per IP/location. Each server = one IP + one location.

### Cheapest free options

- **Oracle Cloud Always Free** — 2 AMD micro VMs + up to 4 ARM cores/24 GB RAM, forever free. Needs a credit card for verification.
- **Google Cloud free tier** — 1 e2-micro VM per month in a US region.
- **AWS / Azure free tier** — free VMs for 12 months (first year only).

> **Honest note about "locations":** free tiers usually give you one region per provider. Oracle Always Free resources live in your chosen *home region*. So with one provider you get multiple **different IPs** (great for auto-rotate) but the same country. To get **different countries**, mix providers (e.g. Oracle home region + GCP US + AWS) or add a cheap €4 VPS later.

### Steps for each server

1. Create an **Ubuntu 24.04** VM (the smallest size is plenty — WireGuard uses almost no RAM/CPU).
2. Note its **public IPv4 address**.
3. **Open UDP port 51820** in the cloud firewall:
   - **Oracle:** VCN → Security Lists (or NSG) → Add Ingress Rule: Source `0.0.0.0/0`, Protocol `UDP`, Destination Port `51820`.
   - **GCP:** `gcloud compute firewall-rules create allow-wireguard --allow udp:51820 --source-ranges 0.0.0.0/0`
4. SSH into the server and run the setup script:

   ```bash
   scp server/setup-wireguard.sh root@YOUR_SERVER_IP:/root/
   ssh root@YOUR_SERVER_IP
   chmod +x /root/setup-wireguard.sh
   NAME="US Oregon 1" LOCATION="United States" bash /root/setup-wireguard.sh
   ```

   The script installs WireGuard, turns on IP forwarding + NAT, opens the local firewall, starts the VPN, and prints a ready-to-use **phone config**. It is also saved at `/root/phone.conf`.

   - `NAME` = label shown in the app
   - `LOCATION` = country/city (used for the flag and grouping, e.g. `United States`, `Germany`, `Singapore`)
   - Repeat with different `NAME` / `LOCATION` on each server.

---

## Part 2 — Install or build the app

### Install the alpha APK (no build needed)

Download the latest alpha APK from [Releases](https://github.com/Samujalphukan228/ip-rotator/releases) and open it on your phone (allow installing from unknown sources). Alpha builds are debug-signed and require Android 8.0+ (API 26).

### Build it yourself

Requires **Android Studio** (free) and an Android **8.0+ (API 26)** phone/emulator.

1. Open the `iprotator` folder in Android Studio and let Gradle sync.
2. Connect your phone (USB debugging on) and press **Run**.

Command line alternative:

```bash
./gradlew assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
```

Free cloud build without installing anything: push the repo to GitHub → **Actions** tab → *Build debug APK* → download the `ip-rotator-debug-apk` artifact.

---

## Part 3 — Load your configs

Two ways (both can be mixed):

1. **Import from the phone (no rebuild):** copy the `phone.conf` text from each server to your phone's Downloads (save as `us-oregon-1.conf`, `germany-1.conf`, …), open the app, tap **Import .conf files**, select them. Imported files stay in the app's private storage and can be deleted with the trash icon in Location mode.
2. **Bundle in the app:** put the `.conf` files into `app/src/main/assets/servers/` and rebuild. They appear automatically.

Each config can have two optional header comment lines that the app shows instead of the file name:

```
# Name: US Oregon 1
# Location: United States
[Interface]
...
```

(The setup script already adds these.)

---

## Using the app

- **Auto-rotate mode:** pick the interval (default **20s**), tap **Start rotating**. The app connects to the first server, waits 20s, switches to the next, and so on. The status card shows the current server, the public IP, and a countdown ring. A foreground notification keeps it running when the screen is off; it also has a **Stop** action.
- **Location mode:** tap any server in the list to connect (or switch) to it. Tap **Disconnect** to stop.
- The public IP is looked up from `api.ipify.org` through the tunnel, so you can see the IP actually changing.
- VPN permission is requested by Android once, the first time you connect.

### What "changing IP every 20s" really means

- Each switch tears down the old WireGuard tunnel and brings up a new one on the next server: **~1–2 seconds interruption** while switching. The app waits 20s between switches after connecting.
- All TCP connections (downloads, video calls, games) reset on each switch. Browsers/websites may show captchas or log you out because your IP changes constantly. This is normal.
- Battery use is higher because the radio reconnects every 20s.
- Traffic is IPv4-only through the tunnel (`AllowedIPs = 0.0.0.0/0`) and IPv6 is blocked by the tunnel while connected, so your real IPv6 address isn't leaked.

---

## Troubleshooting

| Problem | Fix |
|---|---|
| "No server configs found" | Import `.conf` files or add them to `assets/servers/` and rebuild. |
| "VPN permission not granted" | Tap connect again and allow the Android VPN request. |
| "Server address could not be resolved" | Check the `Endpoint` line in the config has a valid IP/hostname. |
| Connects, but no internet | Open UDP 51820 in the **cloud provider's** firewall (VCN Security List / GCP firewall). Check `systemctl status wg-quick@wg0` on the server. |
| Works on Wi-Fi, not on mobile data | Some carriers block UDP; try another port (`PORT=443 sudo -E bash setup-wireguard.sh` on a fresh server, and re-import the new config). |
| Android 14/15 closed the VPN in the background | Settings → Apps → IP Rotator → Battery → *Unrestricted*, and allow notifications. |
| Build fails on `assets.list`/icon | Make sure the `app/src/main/assets/servers/` folder exists (it ships with `README.txt`). |

---

## Project structure

```
iprotator/
├── app/src/main/java/com/iprotator/app/
│   ├── MainActivity.kt            # Compose host, VPN consent + file picker
│   ├── data/
│   │   ├── ServerConfig.kt        # Config model + country flag helper
│   │   ├── ConfigRepository.kt    # Load/import/delete .conf files (validated by WireGuard parser)
│   │   └── Settings.kt            # Saved mode / interval / last server
│   ├── vpn/
│   │   ├── RotatorService.kt      # Foreground service: 20s rotation loop + Location mode
│   │   ├── RotatorTunnel.kt       # Tunnel for the official GoBackend
│   │   ├── VpnState.kt            # Shared UI state (StateFlow)
│   │   └── Net.kt                 # Public IP lookup
│   └── ui/
│       ├── HomeScreen.kt          # Jetpack Compose UI
│       ├── HomeViewModel.kt
│       └── Theme.kt
├── app/src/main/assets/servers/   # Drop bundled .conf files here
├── server/setup-wireguard.sh      # One-shot WireGuard server installer
└── .github/workflows/android.yml  # Free APK build on GitHub Actions
```

## Tech notes

- Android app: Kotlin, Jetpack Compose (Material 3), minSdk 26, targetSdk 34.
- Current version: `0.1.0-alpha01` (alpha testing). Release tags `v*-alpha*`, `v*-beta*`, `v*-rc*` are automatically published as GitHub pre-releases by `.github/workflows/release.yml`.
- VPN engine: [`com.wireguard.android:tunnel`](https://mvnrepository.com/artifact/com.wireguard.android/tunnel) (official WireGuard LLC library, Go userspace implementation, Apache-2.0).
- Rotation uses GoBackend's `setState(tunnel, UP, config)` which automatically tears down the previous tunnel; a foreground service (`specialUse` type on Android 14+) keeps the timer alive.
- This is a personal-use tool. You are responsible for following your provider's acceptable-use rules and local laws; rapidly changing IPs can trigger captchas and fraud checks on some services.
