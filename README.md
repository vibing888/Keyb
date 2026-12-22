# LeanOn

A floating button that switches your external (Bluetooth/USB) keyboard on and off. Two Java files, no libraries.

- Tap the button: toggle. White = keyboard ON. Dark grey = keyboard OFF (keys are swallowed).
- Drag the button: move it (position is remembered).
- Long-press the button: menu with **Settings** (colours, symbol, size, opacity, snap to edge, vibration, reset position) and **Close** (hides the button and turns the keyboard back on; open LeanOn to bring it back).
- Only physical alphabetic keyboards are blocked. Touch screen, on-screen keyboard, volume and power keys always work.
- No internet permission, nothing stored except on/off and button position.

## Build
- Android Studio: File > Open this folder, then Build > Build APK(s).
- Or push to GitHub: the included workflow builds `LeanOn-apk` under the Actions tab.

## Install
1. Install the APK (allow "install unknown apps" if asked).
2. Open LeanOn: it jumps to Accessibility settings. Turn on "LeanOn keyboard switch".
3. The button appears over all apps.

## Security
- Asks for **no permissions**: no internet, no storage, no contacts. It cannot send anything anywhere.
- Never reads what you type: it only checks which device a key came from, then passes or drops the key.
- Saves only three things on the phone: on/off and the button position. Backups are disabled.
- The accessibility service is not exported and can only be bound by Android itself.
- Built by GitHub from this public code; every build actions step is pinned to an exact commit, and the release includes a SHA-256 checksum.
- Signing: each build is signed with a fresh throwaway key, so to update you uninstall the old version first. A permanent key (stored as a GitHub secret) is the next step before any Play Store release.

## Versions
- **Basic** (`main` branch, release `latest`, `LeanOn.apk`): the simple on/off button. Kept as-is.
- **Test** (`test` branch, release `test`, `LeanOn-Test.apk`, app id `lean.on.test`): installs as a separate "LeanOn Test" app next to the basic one. Adds: button appears automatically when a USB or Bluetooth keyboard is connected (and hides when it is removed), long-press menu, settings, auto-off while touching the screen, and keeping real typing done while off. Turn on only one of the two in Accessibility settings at a time.
- The test app can read text boxes (needed to type kept text into them). Kept typing stays in memory only, is never saved or sent (no internet permission), is never offered in password boxes, and is forgotten after 2 minutes. It can be switched off in Settings.
