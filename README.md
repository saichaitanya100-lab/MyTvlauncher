# MyTvlauncher

A lightweight, ad-free, 100% free **Apple TV (tvOS)-inspired launcher** for Android TV, built in pure native Java with zero external dependencies (~65 KB APK).

Designed specifically to stay silky smooth on low-RAM Android TV devices (like 1 GB RAM OnePlus / Skyworth / Xiaomi TVs).

![MyTvlauncher Preview](docs/screenshot.png)

## Visual & Apple TV Polish

- **tvOS Top Shelf Showcase** — Large dynamic title, category badge (`DOCK`, `APP`, `INPUT`, `SYSTEM`), and subtle subtitle for the focused item.
- **3D Parallax Tilt + Glint Sweep** — Perspective tilt-in and diagonal light reflection sweep on D-pad focus (toggleable).
- **Colored Brand Glow Aura** — Soft halo behind the focused tile matching each app's brand color (toggleable).
- **Dynamic Ambient Background & Custom Photo Wallpapers** — Smoothly blends a radial ambient glow from the focused app, or pick any **custom photo / Google Photos** wallpaper with adjustable dimming (`Light`, `Medium`, `Dark`), plus built-in themes (`Obsidian Dark`, `Midnight Blue`, `Deep Aurora`, `Warm Ember`, `Pure OLED Black`).
- **Wallpaper Slideshow** — Drop images into `/sdcard/Pictures/wallpapers/` and smoothly crossfade every 1, 5, or 15 minutes.
- **Uniform Dark-Glass Card Mode** — Toggle between **Original Banners** and sleek translucent **Dark Glass** tiles for a cohesive night-time look.
- **Frosted Glass Top Dock** — Pin up to 6 favorite apps inside a translucent glass pill dock.
- **Idle Screensaver Mode** — Dim full-screen drifting thin clock + date after 2, 5, or 10 minutes idle (or start anytime from Control Center).

## Smart Features & Customization

- **Rename Apps & Custom Banner Picker** — Hold OK on any app to rename it or assign a custom PNG/JPEG banner image (or reset back to default).
- **Rename & Hide Inputs** — Hold OK on `Live TV`, `HDMI 1`, `HDMI 2`, or `Composite` to rename (e.g., `PS5`, `Set-Top Box`) or hide unused ports.
- **Optional Live Weather** — Opt-in weather badge next to the clock powered by free [Open-Meteo](https://open-meteo.com/) (zero API keys; **OFF by default** so the launcher stays offline unless enabled).
- **Sleep Timer & RAM Cleanup** — Set a 15/30/60/90 min sleep overlay timer and safely trim background apps from Control Center.
- **Optional 4-Digit PIN Lock** — Frosted D-pad numeric keypad protecting Control Center, hiding apps/inputs, and resetting layout (stored as a salted SHA-256 hash).
- **Backup & Restore (JSON)** — Export/import your entire setup (dock, order, hidden apps/inputs, custom names, themes, settings).
- **Opt-In GitHub Update Check** — Check your repo's latest release tag directly from Control Center.
- **Stock Launcher Safe** — Works either as your **native default Home launcher** (after disabling `com.google.android.tvlauncher`) OR via the optional **Accessibility Home Override** (`HomeOverrideService`).

## Permissions

- `ACCESS_NETWORK_STATE` / `ACCESS_WIFI_STATE` — Wi-Fi status icon in the top-right pill.
- `QUERY_ALL_PACKAGES` — Lists installed Android TV apps.
- `KILL_BACKGROUND_PROCESSES` — Optional "Clear Background Memory" utility in Control Center.
- `INTERNET` — **Only used** when you explicitly enable **Live Weather** or tap **Check for Updates**. Zero ads, zero analytics, zero background network calls by default.

## Building from Source

Requires **JDK 17** and **Android SDK** (`platforms;android-30` and `build-tools;34.0.0`).

Edit the `$toolchain` path in `build.ps1` if your JDK / Android SDK live elsewhere, then run:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\build.ps1
```

> **Security note:** `build.ps1` generates a local signing keystore (`mytvlauncher.keystore`) which is excluded by `.gitignore`. Never commit your keystore to GitHub.

## Installing via ADB

```powershell
adb connect <TV_IP>:5555
adb install -r MyTvlauncher.apk
```

### Option A: Native Default Launcher (recommended — zero Accessibility overhead)

```powershell
adb shell pm disable-user --user 0 com.google.android.tvlauncher
adb shell cmd package set-home-activity com.mytvlauncher.home/.MainActivity
```

*Undo:*
```powershell
adb shell pm enable com.google.android.tvlauncher
adb shell cmd package set-home-activity com.google.android.tvlauncher/.MainActivity
adb uninstall com.mytvlauncher.home
```

### Option B: Accessibility Home Override (keep stock launcher enabled)

```powershell
adb shell settings put secure enabled_accessibility_services com.mytvlauncher.home/.HomeOverrideService
adb shell settings put secure accessibility_enabled 1
```

### Push Wallpapers / Slideshow Images via ADB

```powershell
# Single custom photo
adb push wallpaper.jpg /sdcard/Pictures/wallpaper.jpg

# Slideshow folder
adb shell mkdir -p /sdcard/Pictures/wallpapers
adb push *.jpg /sdcard/Pictures/wallpapers/
```

## License

MIT — see [LICENSE](LICENSE).
