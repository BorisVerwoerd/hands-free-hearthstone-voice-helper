#!/bin/bash
# Installs Hearthstone Voice on your phone over wireless debugging.
cd "$(dirname "$0")" || exit 1
ADB=$(command -v adb)
if [ -z "$ADB" ]; then
  [ "$(uname)" = Darwin ] && os=darwin || os=linux
  if [ ! -x platform-tools/adb ]; then
    echo "Downloading adb from Google..."
    curl -fL -o pt.zip "https://dl.google.com/android/repository/platform-tools-latest-$os.zip" && unzip -q pt.zip && rm pt.zip || exit 1
  fi
  ADB=./platform-tools/adb
fi
echo "On the phone: Settings > Developer options > Wireless debugging (same Wi-Fi as this computer)."
read -r -p "Already paired with this computer? (y/n) " paired
if [ "$paired" != y ]; then
  echo "Tap 'Pair device with pairing code'."
  read -r -p "Address in that popup (like 192.168.1.20:37123): " a
  read -r -p "Pairing code: " c
  "$ADB" pair "$a" "$c" || exit 1
fi
read -r -p "Address on the main Wireless debugging screen (a different port!): " a
"$ADB" connect "$a"
"$ADB" -s "$a" install -r hearthstone-voice.apk && echo "Done. Open Hearthstone Voice on your phone."
