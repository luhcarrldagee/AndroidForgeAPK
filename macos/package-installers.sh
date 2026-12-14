#!/bin/bash
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
DIST="$ROOT/dist"
APP="$DIST/DroidForge Beta.app"
STAGE="$DIST/installer-stage"
VERSION="0.3.0"
IDENTIFIER="com.luhhcarrl2x.droidforge.mac"

if [ ! -d "$APP" ]; then
  echo "Missing app bundle: $APP. Run macos/build.sh first." >&2
  exit 1
fi

rm -rf "$STAGE" "$DIST/DroidForge-Beta-High-Sierra-Intel.dmg" "$DIST/DroidForge-Beta-High-Sierra-Intel.pkg"
mkdir -p "$STAGE"

# Build a drag-and-drop disk image.
cp -R "$APP" "$STAGE/"
ln -s /Applications "$STAGE/Applications"
hdiutil create -volname "DroidForge Beta" \
  -srcfolder "$STAGE" \
  -ov -format UDZO \
  "$DIST/DroidForge-Beta-High-Sierra-Intel.dmg"

# Build a standard macOS Installer package that installs into /Applications.
PKGROOT="$DIST/pkgroot"
rm -rf "$PKGROOT"
mkdir -p "$PKGROOT/Applications"
cp -R "$APP" "$PKGROOT/Applications/"
pkgbuild \
  --root "$PKGROOT" \
  --identifier "$IDENTIFIER" \
  --version "$VERSION" \
  --install-location "/" \
  "$DIST/DroidForge-Beta-High-Sierra-Intel.pkg"

echo "Created:"
echo "  $DIST/DroidForge-Beta-High-Sierra-Intel.dmg"
echo "  $DIST/DroidForge-Beta-High-Sierra-Intel.pkg"
