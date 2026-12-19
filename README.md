# LeanOn

A floating button that switches your external (Bluetooth/USB) keyboard on and off. Two Java files, no libraries.

- Tap the button: toggle. White = keyboard ON. Dark grey = keyboard OFF (keys are swallowed).
- Drag the button: move it (position is remembered).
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
