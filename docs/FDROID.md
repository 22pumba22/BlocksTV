# BlocksTV on F-Droid

Build the release from the exact version tag with JDK 17, Android SDK 35 and the Gradle wrapper.

```sh
sh gradlew assembleRelease
```

Compare the unsigned APK in app/build/outputs/apk/release/ with the signed GitHub release asset BlocksTV_v1.1.1_release.apk for v1.1.1 (version code 15). Keep each tag on the commit used for the corresponding APK. Store metadata and changelogs are in fastlane/metadata/android.

## Online leaderboard

The game works offline without an account. INTERNET and ACCESS_NETWORK_STATE support the optional leaderboard. The app reads the top ten when opened from the menu, after a game and when checking a pending score after reconnecting. Publishing requires confirmation. The service receives a public nickname, score, line count, level and random match ID. It displays the nickname, score, lines and UTC date.

The [Worker source](../server/worker.js) uses Cloudflare D1. The Android app requires no server credentials. Run the server tests with Node.js 24 using `node server/test.mjs`.
