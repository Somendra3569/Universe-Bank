# Universe Vault

A manifestation app for Android. Enter your name, pick a colour, and receive a
make-believe six-figure arrival every hour: cash, stocks, bonds, gold and more.

**This is not a bank or financial service.** All balances are make-believe, and the app has no
internet access.

## Install

Open [Releases](../../releases/latest), download `app-debug.apk` on your phone
and open it.

## How it is built

- `index.html` is the whole app.
- `android/` is the Android shell that shows it and sends the hourly notifications.
- Every push to `main` builds the APK and publishes it under Releases.

The signing key in `android/app` is public, so that updates install over each
other. Use your own private key for a store release.

## License

[MIT](LICENSE) © 2026 Somendra Adithya. The bundled fonts, Manrope and
Unbounded, are under the SIL Open Font License (see `licenses/`).
