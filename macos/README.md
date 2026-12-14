# DroidForge Beta — macOS Edition

This is a separate native AppKit desktop companion to the Android APK. It is built for Intel x86_64 Macs and targets macOS 10.13 High Sierra.

## Install on macOS High Sierra

Download the **DroidForge-Beta-macOS-High-Sierra-Installers** artifact from the successful GitHub Actions run. It contains:

- `DroidForge-Beta-High-Sierra-Intel.pkg` — standard macOS Installer package. Open it and follow the Installer prompts. It places `DroidForge Beta.app` in `/Applications`.
- `DroidForge-Beta-High-Sierra-Intel.dmg` — drag-and-drop disk image. Open it and drag the app to the Applications shortcut.
- `DroidForge-Beta-macOS-Intel.zip` — portable app bundle archive.

The installers are currently **unsigned** (no Developer ID/notarization). On High Sierra, Gatekeeper may block first launch. Only open it if you trust the build from this repository; if blocked, Control-click the app and select **Open**, then confirm. Do not disable Gatekeeper globally.

## Build locally

On an Intel Mac with Xcode command-line tools installed:

```sh
chmod +x macos/build.sh macos/package-installers.sh
macos/build.sh
macos/package-installers.sh
```

Outputs are created in `dist/`.

## Current desktop capabilities

- Native macOS AppKit interface (no SwiftUI dependency).
- Invokes installed `adb` and `fastboot` command-line tools.
- Lists ADB and Fastboot devices and retrieves Android properties.
- Opens maintainer/vendor source directories and codename-specific GitHub searches for ROM and firmware discovery.
- Opens official Android Platform-Tools and TWRP device pages.

## Requirements and limitations

- Intel Mac (x86_64), macOS 10.13 or later.
- Android SDK Platform-Tools installed; `adb` and `fastboot` must be in `/usr/local/bin`, `/opt/homebrew/bin`, or `/usr/bin`.
- Use a data-capable USB cable and authorize the computer on the Android device for ADB.
- The desktop app currently links to trusted project/vendor sources; it does not yet implement an in-app ROM mirror, download queue, checksum database, partition backup, image patching, or flashing engine.
- Fastboot support currently lists devices only. Destructive flashing is intentionally not exposed.
- High Sierra is an obsolete OS. Some current download websites and TLS endpoints may no longer work in its bundled browser. The app itself targets 10.13, but current upstream websites can impose newer browser/TLS requirements.

High Sierra compatibility note: the desktop UI uses the legacy Menlo font and avoids AppKit tint/font APIs introduced after macOS 10.13.
