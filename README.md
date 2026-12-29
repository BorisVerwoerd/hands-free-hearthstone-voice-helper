# Hands-free Hearthstone voice helper

Hands-free Hearthstone on Android. You say a move, the app makes that one tap or drag. It never suggests or decides anything.
Speech is recognised on the phone; the app has no internet permission.

## Install (wireless debugging)
The APK is not in this repository; build it, name it `hearthstone-voice.apk` and put it next to the scripts in `install/`.

Put phone and computer on the same Wi-Fi and run `install-windows.bat` or `install-mac-linux.sh`, or, if you already use adb:

    adb pair IP:PAIRING_PORT CODE     # only the first time
    adb connect IP:PORT
    adb install -r hearthstone-voice.apk

Then open the app and follow buttons 1 to 4.

## Set up once (needs a hand)
The label positions are guesses until you adjust them. In a practice game:
- `adjust board`: put the ends of each row where the outermost minions stand on a FULL board of 7.
- `adjust cards`: open your hand first ("cards"), then drag the left, middle and right dots along the fan.
- `adjust buttons`: heroes, hero power, end turn, where you tap to open your hand, and an empty spot.
- `adjust choices`: the outer cards when you are offered a choice, and the confirm button.

Say or tap `finished` to save. The command list is in the app.

## For developers
`core` holds the parser, positions and movements (unit tested), `app` the Android side, `fakegame` a stand-in that logs touches
(it uses Hearthstone's package name: emulator only). The speech model (vosk-model-small-en-us-0.15 from alphacephei.com) goes in
`app/src/main/assets/model-en-us`, with a one-line text file named `uuid` next to its folders.

Build with `gradle :app:assembleRelease` (needs the Android SDK); run just the logic tests with `gradle -PcoreOnly :core:test`.

The signing key (`personal.keystore`) and `signing.properties` (`storePassword`, `keyPassword`) are not in this repository.
Without them the build uses a debug key, and Android will refuse to install it over a copy signed with the personal key.
