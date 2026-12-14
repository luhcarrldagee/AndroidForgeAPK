#!/bin/bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
APP="$ROOT/dist/DroidForge Beta.app"
mkdir -p "$ROOT/dist" "$APP/Contents/MacOS" "$APP/Contents/Resources"
SDK="$(xcrun --sdk macosx --show-sdk-path)"
swiftc -O -target x86_64-apple-macosx10.13 -sdk "$SDK" \
  "$ROOT/macos/Sources/DroidForgeMac/main.swift" \
  -framework Cocoa -o "$APP/Contents/MacOS/DroidForge"
mkdir -p "$APP/Contents/Frameworks"
xcrun swift-stdlib-tool --copy --destination "$APP/Contents/Frameworks" --scan-executable "$APP/Contents/MacOS/DroidForge" --platform macosx
cp "$ROOT/macos/Info.plist" "$APP/Contents/Info.plist"
echo "Built Intel x86_64 app targeting macOS 10.13: $APP"
