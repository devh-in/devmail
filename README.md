# Devmail

An Android email client for accounts hosted on **mail.devh.in**, built with Kotlin, Jetpack Compose, and Material 3.

## Sign in

Enter your full email address (for example, `naveenxd@devh.in`) and your account password. The app verifies both IMAP and SMTP before saving the account, then opens the inbox and syncs the last seven days in the background.

| Setting | Value |
|---|---|
| Username | Full email address |
| Password | Account password |
| IMAP | `mail.devh.in:993` — implicit TLS |
| SMTP | `mail.devh.in:465` — implicit TLS |

The server and ports are fixed. Google sign-in, Microsoft sign-in, OAuth client IDs, provider presets, and custom server setup are removed. SMTP submission on port 587 is available on the server, but this app uses port 465.

Credentials are encrypted with Android KeyStore. TLS certificate and hostname checks stay enabled. Existing OAuth accounts are no longer restored or synced; sign in with your hosted mailbox credentials. Existing IMAP accounts for other servers must be signed in again for Devh Mail. This change does not erase cached messages.

## Features

- Multiple accounts and a unified inbox
- Threaded conversations, search, folders, and attachments
- Compose, reply, forward, scheduled send, and templates
- PGP encryption and signatures
- Offline mail cache and WorkManager background sync
- Themes, swipe actions, and notification settings

## Build

Requires Android Studio, JDK 21, Android SDK Platform 37, and Build Tools 36. Minimum supported device: Android 8.0 (API 26).

```bash
./gradlew assembleGithubDebug
./gradlew testGithubDebugUnitTest
```

Both `github` and `playstore` variants use the same IMAP/SMTP password login. No Google or Azure authentication configuration is needed. The `playstore` variant retains optional Firebase/push infrastructure; release builds require its Firebase configuration, `PUSH_BACKEND_URL` in `secrets.properties`, and signing details in `keystore.properties`.

The Cloudflare worker in [backend](backend/README.md) is legacy Gmail/Outlook push infrastructure and is not required for IMAP/SMTP login or mail delivery.

## Project structure

- `app`: navigation, application setup, notifications
- `feature`: authentication, inbox, compose, detail, settings, attachments
- `core/data`: accounts, repositories, background work
- `core/network`: IMAP/SMTP transport
- `core/database`: Room and SQLCipher mail cache
- `core/pgp`: encryption and secure credential storage
- `core/designsystem`: shared Compose components and themes

## License

[GPL-3.0](LICENSE). Originally based on MonoMail by Shrivatsav; original copyright and GPL notices retained.

Android application ID: `in.devh.mail`. This installs separately from older builds and requires signing in again.
