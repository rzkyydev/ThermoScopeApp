<div align="center">

# 🌡️ ThermoScope for Android

**Find the apps that make your phone hot and drain your battery.**
No PC. No root. No Shizuku. Just the phone in your hand.

![Android](https://img.shields.io/badge/Android-11%2B-3ddc84?style=for-the-badge&logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-Compose-7f52ff?style=for-the-badge&logo=kotlin&logoColor=white)
![Root](https://img.shields.io/badge/root-not%20needed-22c55e?style=for-the-badge)
![Status](https://img.shields.io/badge/status-early-ff5a3c?style=for-the-badge)
![License](https://img.shields.io/badge/license-Apache%202.0-3b82f6?style=for-the-badge)

[Features](#-features) · [How it works](#-how-it-works) · [Get started](#-get-started) · [Scoring](#-scoring) · [FAQ](#-faq) · [Roadmap](#️-roadmap)

</div>

---

> [!IMPORTANT]
> Early version, not yet tested on a real device. Expect rough edges, and please share logs if something breaks.

## Features

| | Feature | What you get |
| --- | --- | --- |
| 🌡️ | **Live snapshot** | Temperature, battery level and health, charging, thermal status, screen state |
| ⚙️ | **CPU per app** | Who is actually burning CPU right now |
| 🔒 | **Wakelocks** | Apps keeping your phone awake |
| 📊 | **Suspect ranking** | Every signal merged into one score, with the reasons shown |
| ⏱️ | **Usage time** | Screen and foreground-service time over 24h *(optional)* |
| 🛑 | **One-tap Force stop** | Per app, only when you tap it |

This is the Android version of the [ThermoScope CLI](https://github.com/rzkyydev/ThermoScope). It is **read-only by default**.

## How it works

```mermaid
flowchart LR
    A[ThermoScope app] -->|Wireless debugging, 127.0.0.1| B[adbd on your phone]
    B --> C[dumpsys cpuinfo and power]
    C --> D[Score and rank]
    D --> E[Heat suspects]
```

Android apps cannot read other apps' CPU use directly. So ThermoScope pairs with your phone's own **Wireless debugging** service (like LADB does) and runs the same `dumpsys` commands the CLI uses. Everything stays on the device.

## Get started

**Needs:** Android 11+, Wi-Fi, Developer options enabled.

### 1. Build the APK

<details>
<summary><b>📱 From your phone: GitHub Actions</b> (no computer needed)</summary>

1. Push this project to a GitHub repo (project folder as the repo root).
2. Open the **Actions** tab and wait for **Build APK** to finish.
3. Download the `ThermoScope-debug` artifact, unzip it, install the APK.

</details>

<details>
<summary><b>From a computer: Android Studio</b></summary>

Open the folder, let Gradle sync, press **Run**. Or in a terminal with Gradle 8.7+:

```
gradle assembleDebug
```

The APK lands in `app/build/outputs/apk/debug/`.

</details>

### 2. Pair and connect

1. **Settings → Developer options → Wireless debugging** → turn it on.
2. Tap **Pair device with pairing code**. Open ThermoScope in **split-screen or a floating window** next to it, because the dialog closes if you leave Settings.
3. Enter the **pairing port** + **6-digit code** → **Pair**.
4. On the main Wireless debugging page, take the port next to the IP (a *different* number) → **Connect port** → **Connect**.
5. Tap **Scan** 

Pairing is remembered. Next time, just steps 4 and 5.

> [!TIP]
> Want screen-time signals too? Tap **Grant usage access**. It is optional.

## Scoring

| Signal | Points |
| --- | --- |
| CPU ≥ 50% / 20% / 5% / 1% | 12 / 8 / 4 / 1 |
| Holds a wakelock | +6 |
| Screen time (24h) ≥ 120 / 60 / 30 / 10 min | 10 / 7 / 4 / 2 |
| Foreground service (24h) ≥ 60 / 15 min | 6 / 3 |

Apps scoring **2+** are listed (top 10). System apps and ThermoScope itself are skipped.

## Permissions and privacy

| Permission | Why |
| --- | --- |
| `INTERNET` | Local socket to your phone's own `adbd` (`127.0.0.1`) |
| `PACKAGE_USAGE_STATS` | *Optional.* Screen and foreground-service time, granted by you |
| `QUERY_ALL_PACKAGES` | Readable app names, wakelock UID mapping |

No servers, no analytics, no data leaves your phone.

> [!WARNING]
> Wireless debugging grants broad access to the device. Turn it off when you are done and avoid public Wi-Fi.

## FAQ

<details>
<summary><b>Pairing failed</b></summary>

The code and pairing port expire when the dialog closes. Reopen it and use the new values.

</details>

<details>
<summary><b>Connect failed</b></summary>

Use the port from the **main** Wireless debugging page, not the pairing port. Toggle Wireless debugging off and on to get a fresh one.

</details>

<details>
<summary><b>Scan shows nothing</b></summary>

Check that the status says *Connected*, then scan again. Some vendors also restrict `dumpsys` output.

</details>

<details>
<summary><b>It disconnected by itself</b></summary>

Wireless debugging drops after a reboot, a Wi-Fi change, or toggling the feature. Reconnect with the new port.

</details>

<details>
<summary><b>Build fails on dependencies</b></summary>

The ADB libraries come from JitPack, which sometimes needs a minute to build them on first request. Retry the build.

</details>

## Roadmap

- [x] Device snapshot
- [x] CPU and wakelocks over built-in ADB
- [x] Force stop
- [ ] Watch mode
- [ ] Alarm wakeups
- [ ] Per-app power (`batterystats`)
- [ ] Crash / ANR counts

## Credits and license

- [ThermoScope CLI](https://github.com/rzkyydev/ThermoScope) by rzkyydev
- [libadb-android](https://github.com/MuntashirAkon/libadb-android) by Muntashir Al-Islam (check its repo for license terms)

Released under the **Apache License 2.0**.
