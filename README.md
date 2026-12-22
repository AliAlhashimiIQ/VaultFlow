# VaultFlow

A budget app for Android built around one number: what you can still spend today. Arabic and English, Iraqi dinar first, no account and no server.

- **Today:** the monthly budget, minus bills still to come, divided over the days that are left.
- **Bills and salary** log themselves on their day.
- **Goals** are walls of 40 bricks, **debts** go both ways, **reports** compare you with the same day last month.
- Widget, reminders, app lock, backup file, CSV in and out.

Kotlin, Jetpack Compose, Room, WorkManager. Android 8.0 and newer.

## Two editions

| | `direct` | `play` |
| --- | --- | --- |
| Handed out | as an APK | on Google Play |
| Pro is unlocked by | a signed code, checked offline | Google Play Billing |
| Package | `com.aistudio.financetracker.xpqz.direct` | `com.aistudio.financetracker.xpqz` |

Google Play does not allow outside payment for in-app features, so never upload the `direct` edition there.

## Build

```bash
./gradlew :app:assembleDirectDebug
```

Release builds read `KEYSTORE_PATH`, `STORE_PASSWORD` and `KEY_PASSWORD` from the environment, with the key alias `upload`. Debug and preview builds expect a `debug.keystore` in the root folder with the usual Android debug password.

The price, the sales link and the public licence key are in `gradle.properties`.

## Test

```bash
./gradlew :app:testDirectDebugUnitTest -Proborazzi.test.record=true
```

This runs the money rules, the database migration, a first run through the real app, and draws every screen into `app/build/screens` in English, Arabic, dark and large text. `node tools/store_graphics.js` turns those screens into the store pictures in `store/`.

## Unlock codes

See `tools/license.py`. The private key and the page made from it must never be committed.

## Licences

The Kufam typeface is under the SIL Open Font License, see `licenses/Kufam-OFL.txt`.
