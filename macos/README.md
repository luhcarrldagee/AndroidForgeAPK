# DroidForge Beta — macOS Edition

This is a separate native AppKit desktop companion to the Android APK. It is built for Intel x86_64 Macs and targets macOS 10.13 High Sierra.

## Build

On a Mac with Xcode command-line tools installed:

```sh
chmod +x macos/build.sh
macos/build.sh
```

The app bundle is created at `dist/DroidForge Beta.app`.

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

This is an unsigned beta build. Gatekeeper may require the user to control-click the app and choose Open. Do not bypass security warnings for files from untrusted sources.


High Sierra compatibility note: the desktop UI uses the legacy Menlo font and avoids AppKit tint/font APIs introduced after macOS 10.13.
