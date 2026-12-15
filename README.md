# Re:Pulse — Re:Born Music
0.2.1 Alpha · Android 8+ · Java 17

Native local music player with six themes, artwork, queue, sleep timer, optional Re:Sonance-inspired DSP (off by default), and service links.

## APK
Actions → RePulse Android build → successful run → Artifacts. Debug signed APK and checksum. Debug certificates may change between runners; use a permanent signing key for stable updates and OAuth.

## Accounts
VK and Yandex sign-in is performed in their official clients or websites. This does not grant Re:Pulse access to their catalogs. YouTube read-only playlist OAuth requires Google Cloud project, YouTube Data API v3 enabled, an Android OAuth client for io.reborn.repulse with SHA-1 of the installed APK, and consent screen/test users. No passwords or tokens are stored by Re:Pulse. Official clients handle restricted playback. No private API extraction.

Re:Sonance Core is a basic session-local EQ/BassBoost, not the original neural engine. OFF releases internal effects. Alpha 0.2.0 compiled and APK signature verified in CI. 0.2.1 fixes API 26 theme compatibility and transient audio-focus handling. Device playback and OAuth still require runtime tests. APK publication is gated on Android Lint.
