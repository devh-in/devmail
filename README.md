# Devmail

An Android email client for accounts hosted on **mail.devh.in** (addresses on `devh.in`, `reviewbanchlabs.com` and `satyendra.in`), built with Kotlin, Jetpack Compose, and Material 3.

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

- Inbox, Sent, Archive, Starred, Snoozed, Spam and Trash with threaded conversations
- Instant new-mail notifications through a small push relay (see [backend](backend/README.md)), with Reply, Mark read, Archive, Trash and Snooze actions. Without it the app falls back to periodic background sync
- Reliable offline cache: bodies and inline images are stored locally
- Search, attachments, compose, reply, forward, scheduled send and templates
- Themed launcher icon, light/dark themes, swipe actions

## Build

Requires Android Studio, JDK 21, Android SDK Platform 37, and Build Tools 36. Minimum supported device: Android 8.0 (API 26).

```bash
./gradlew assembleGithubDebug
./gradlew testGithubDebugUnitTest
```

Both `github` and `playstore` variants use the same IMAP/SMTP password login and the same push code. Debug builds need an `app/google-services.json` (CI creates a placeholder; push only works with a real Firebase config). Push also needs `PUSH_BACKEND_URL` and `PUSH_REGISTER_KEY` in `secrets.properties`. Release builds additionally need signing details in `keystore.properties`.

The Cloudflare Worker in [backend](backend/README.md) relays your mail server's new-mail webhook to the app through FCM.

## Project structure

- `app`: navigation, application setup, notifications
- `feature`: authentication, inbox, compose, detail, settings, attachments
- `core/data`: accounts, repositories, background work
- `core/network`: IMAP/SMTP transport
- `core/database`: Room and SQLCipher mail cache
- `core/pgp`: encryption and secure credential storage
- `core/designsystem`: shared Compose components and themes

## License

[GPL-3.0](LICENSE). Originally based on Devmail by Shrivatsav; original copyright and GPL notices retained.

Android application ID: `in.devh.mail`. This installs separately from older builds and requires signing in again.
