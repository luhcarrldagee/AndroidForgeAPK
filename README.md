# DroidForge Beta

**Developer & Owner:** Luhhcarrl2x

A hybrid Android ROM and recovery command center. This project reuses the existing AndroidForgeAPK repository and its GitHub Actions APK build pipeline.

## Product direction
- Android APK for Google Pixel and other supported Android devices.
- Hybrid Command Center dashboard with black surfaces and electric cyan, purple and green accents.
- USB ADB, wireless ADB pairing/connection, and USB Fastboot device detection.
- Device intelligence, health monitoring, partition exploration, A/B slot inspection and command terminal.
- Device-oriented Downloads & Firmware Center with source directories for ROMs, recoveries, boot images, factory firmware and tools; includes a device-codename GitHub search shortcut.
- Compatibility intelligence, comparison, update tracking and developer/community areas.
- Boot image inspection, backup workflows, build verification and guarded flashing/rescue workflows.

## macOS desktop edition\nA separate native AppKit companion is provided for Intel Macs, with a deployment target of macOS 10.13 High Sierra. It is built independently from the Android APK and includes ADB/Fastboot device listing, Android property retrieval, and ROM/recovery/firmware source shortcuts. See [macos/README.md](macos/README.md) and run the **Build DroidForge Beta for macOS High Sierra** GitHub Actions workflow to produce the Intel app archive. The desktop edition is an early beta; it does not yet provide the full Android app feature set or a tested flashing engine.\n\n## Current implementation status
The Android app has a branded DroidForge Beta dashboard and module workspaces for the 20 selected capabilities. Existing USB ADB and wireless ADB connection flows are retained. Live ADB property, health and A/B slot scans plus selected-file SHA-256 hashing are implemented. Device scans and the command terminal now use the selected USB or wireless ADB transport, rather than requiring USB when wireless ADB is connected. USB Fastboot discovery and a read-only `getvar` handshake are retained.

Some modules are currently interface/workspace foundations, not completed services:
- The Downloads & Firmware Center opens trusted vendor/maintainer source directories and device-specific GitHub searches. It does not yet fetch release metadata, mirror APK/ZIP/IMG assets, or provide in-app download progress; users download from the linked source pages.
- Marketplace, developer profiles, community support, update watcher and device history need service/storage integration.
- SHA-256 file hashing is implemented for selected files; it verifies file identity only, not compatibility, authenticity or safety. Boot image parsing/repacking still needs implementation and test coverage.
- Smart flashing, recovery sideload and rescue execution remain guarded until the corresponding transports and device-specific validation are implemented and hardware-tested.
- Partition image backup requires root and manual verification of the resulting file.

## Build
Run **Build DroidForge Beta** in GitHub Actions. Choose `debug` for an installable test APK. Release output remains unsigned unless signing credentials are configured.

## Requirements
- Android 8.0+ on the controlling phone.
- USB OTG host support and a data-capable cable for USB connections.
- Target USB debugging enabled and authorization accepted for ADB.
- Wireless debugging enabled for wireless pairing/connection.
- Fastboot target mode and compatible USB host transport for bootloader queries.

## Safety
DroidForge must verify exact device codename, Android/firmware base, partition layout, image metadata and checksums before enabling destructive operations. Never flash an unverified or mismatched build.

## Acknowledgements
- [Kadb](https://github.com/flyfishxu/Kadb) — ADB client for Android USB and wireless pairing (Apache-2.0).
- AndroidX / Jetpack Compose.

Independent project; not an official Google product.