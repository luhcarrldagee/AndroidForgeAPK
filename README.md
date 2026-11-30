# Flasher X Studio

Hybrid Android device command center for ADB, wireless debugging, Fastboot workflows, firmware flashing and recovery sideloading.

## Initial implementation
- Jetpack Compose hybrid command-center interface
- Wireless ADB pairing and TCP ADB shell connection through Kadb
- USB ADB interface discovery and USB permission flow through Android USB Host and Kadb
- Device model query
- Flash image / recovery ZIP selection and operation review screens
- Activity log
- Dedicated GitHub Actions debug/release APK build and artifact upload

## Not yet implemented / hardware validation required
- Actual Fastboot USB transport and partition flashing
- Recovery ADB sideload transport
- Persistent USB ADB sessions and complete USB device tools
- Device-specific firmware compatibility database
- Signed release APK (requires signing credentials)

The flash and sideload screens are intentionally guarded; this source does not claim to flash or sideload successfully. These destructive functions must be completed and tested against real supported devices before use.

## Build
Run **Build Flasher X Studio** in GitHub Actions. Select debug for an installable test APK. Release currently produces an unsigned release APK until signing credentials are configured.

## Requirements
- Android 8.0+ on the controlling phone
- USB OTG host support and a data-capable cable for USB ADB
- Target USB debugging enabled and authorization accepted
- Wireless debugging enabled for Wi-Fi pairing/connection
- Fastboot target mode and compatible USB host transport for future flashing support

## Acknowledgements
- [Kadb](https://github.com/flyfishxu/Kadb) — ADB client for Android USB and wireless pairing (Apache-2.0)
- AndroidX / Jetpack Compose

Independent project; not an official Google product.
