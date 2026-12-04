# CleanCricketTV

An ad-free, Material 3 Android TV / Google TV home screen built on [CleanYourTV](https://github.com/Gathin23/cleanyourtv), featuring live cricket scorecards, the Indian Team Schedule, local weather, and a native Quick Settings side sheet.

<p align="center">
  <img src="docs/clean-cricket-tv-demo.webp" alt="CleanCricketTV animated walkthrough showing the Material 3 homescreen, continuous cricket card carousel, full live scorecard modal, innings tabs, and Quick Settings side sheet" width="900">
</p>

<details>
<summary>Static high-res screenshots (Home, Live Scorecard, Quick Settings)</summary>

<p align="center">
  <img src="docs/clean-cricket-tv-home.png" alt="CleanCricketTV Forest Sage Material 3 homescreen with live cricket scorecards, Indian Team Schedule, weather, and 4x2 app grid" width="900">
</p>

<p align="center">
  <img src="docs/clean-cricket-tv-scorecard.png" alt="CleanCricketTV full live cricket scorecard modal with innings tabs, batting table, bowling table, and 15-second auto-refresh" width="900">
</p>

<p align="center">
  <img src="docs/clean-cricket-tv-quick-settings.png" alt="CleanCricketTV Material 3 Quick Settings side sheet with Wi-Fi, Bluetooth and remotes, Picture, Sound, Sleep timer, and Power Off / Restart" width="900">
</p>

</details>

## Features

- **Forest Sage Material 3 Homescreen** — Borderless OLED-friendly dark surface (`#111412`) with tonal cards (`#1B211D`), Forest Sage focus highlights (`#A6D4B4`), and Outfit typography with tabular numerals (`tnum`).
- **Live Cricket Scorecards & Full Scorecard Modal** — Pulls live, break, recent, and upcoming matches directly from Cricbuzz (up to 10 matches across 5 pages), with D-pad left/right paging (`‹ 1 / 5 ›`), normalized overs (`49.6` → `50`), live state handling (`Live`, `Break`, `Stumps`, `Lunch`, `Tea`, `Result`, `Next`), and disk caching across reboots. Press **OK** on any match card to open a full 2-column live scorecard modal (innings tabs, batting & bowling tables, extras, CRR, and 15-second auto-refresh).
- **Indian Team Schedule** — Aligned 3-column schedule showing India's next 3 upcoming fixtures with match number, flags, and local start times.
- **Local Weather** — Zero-API-key weather in the top bar via `ipwho.is` + Open-Meteo (current temp, condition, and daily low/high).
- **Quick Settings Side Sheet** — Slide-over panel from the gear button with Wi-Fi, Bluetooth & remotes, Picture, Sound, Sleep timer, **Power Off / Restart** (triggers the native Android power dialog via `HomeKeyService`), All TV settings, and Launcher settings.
- **4×2 App Grid & Custom Banners** — Clean single-screen app layout with support for bundled custom 16:9 banners (includes a custom SportzX banner) and hidden duplicate input tiles.
- **Reversible Debloat Toolkit** — Keeps CleanYourTV's backup, `pm disable-user` debloat, and one-line restore scripts intact (no root, nothing permanently uninstalled).

## Auto-Refresh & Caching

| Widget | Source | Refresh Interval | Persistence |
| --- | --- | --- | --- |
| **Live Cricket Cards** | Cricbuzz Live Scores | Every 30 seconds (while Home is open) | Disk cache (`SharedPreferences`) for instant boot load |
| **Full Live Scorecard Modal** | Cricbuzz Live Scorecard | Every 15 seconds (while modal is open) | In-memory while viewing |
| **Indian Team Schedule** | Cricbuzz India Schedule | Every 6 hours | Disk cache (`SharedPreferences`) |
| **Weather** | Open-Meteo (`ipwho.is` location cached 24h) | Every 30 minutes | Disk cache (`SharedPreferences`) |

## Requirements

- An Android TV or Google TV on the same Wi-Fi network with **USB debugging** enabled (`Settings → Device Preferences → About → Build (×7) → Developer options → USB debugging`)
- Python 3 (with `adb-shell`, `rsa`, `cryptography`)
- JDK 17–22
- Android SDK Platform 34 + Build-Tools 34.0.0

## Setup, Build & Install

1. **Clone the repo and set up the Python environment:**

   ```bash
   git clone https://github.com/gaganpree99/CleanCricketTV.git
   cd CleanCricketTV
   python3 -m venv .venv
   .venv/bin/pip install -r tools/requirements.txt
   ln -sf ../.venv tools/venv
   ```

2. **Build and install the launcher over Wi-Fi:**

   Always include `HOME_KEY_SERVICE=1` so the accessibility service stays bound for the **Power Off / Restart** dialog:

   ```bash
   HOME_KEY_SERVICE=1 TV_HOST=<YOUR_TV_IP> launcher/build-and-install.sh
   ```

   *(Uses the bundled pure-Python `adb-shell` client in `tools/tv.py`, which also avoids macOS Local Network privacy blocks on native `adb`.)*

3. **Verify `HomeKeyService` is active (optional):**

   ```bash
   TV_HOST=<YOUR_TV_IP> .venv/bin/python tools/tv.py "dumpsys accessibility | grep -i HomeKeyService"
   ```

4. **Lock down your TV when done:**

   Go to **All TV settings → Device Preferences → Developer options**, turn **USB debugging** off, and tap **Revoke USB debugging authorizations**.

## Customizing

| File | What to edit |
| --- | --- |
| `launcher/app/src/main/res/values/config.xml` | Pinned/preferred apps (`dock_apps`), hidden apps (`hidden_apps`), Live TV package, and custom banners (`app_banners`) |
| `launcher/app/src/main/java/com/gathin/tvhome/CricketClient.java` | Match limit (`MAX_MAIN_MATCHES`), refresh TTLs (`TTL_MS`, `INDIA_TTL_MS`), and team/IPL badges |
| `launcher/app/src/main/java/com/gathin/tvhome/WeatherClient.java` | Weather refresh interval (`WEATHER_TTL_MS`) and temperature units |
| `launcher/app/src/main/java/com/gathin/tvhome/QuickSettingsActivity.java` | Quick Settings side-sheet rows and intents |
| `launcher/app/src/main/res/layout/activity_main.xml` | Homescreen layout, header, cricket cards, and schedule columns |

## Debloating & Restoring

All original CleanYourTV ADB utilities remain available under `tools/`:

- **Disable bloatware safely:** `TV_HOST=<YOUR_TV_IP> tools/disable.sh <package...>`
- **Restore any disabled package:** `TV_HOST=<YOUR_TV_IP> tools/restore.sh <package...>`
- **Take a TV screenshot:** `TV_HOST=<YOUR_TV_IP> .venv/bin/python tools/tv.py --screenshot shots/home.png`

Local `backup/`, `shots/`, and `.venv/` directories are gitignored so device serials, Wi-Fi names, and screenshots stay off GitHub.

## Credits & License

Built on top of [CleanYourTV](https://github.com/Gathin23/cleanyourtv) by Gathin.
Licensed under the [MIT License](LICENSE). The bundled Outfit typeface is licensed under the [SIL Open Font License 1.1](launcher/FONT-LICENSE-OFL.txt).
