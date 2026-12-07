# Devmail push relay

A tiny Cloudflare Worker that turns a **mail.devh.in new-mail webhook** into an **FCM wake-up** for the Devmail app.

```
mail server ──webhook──► Worker (/webhook/mail) ──FCM data push──► Devmail ──IMAP sync──► notification
```

The push contains no message content, only "new mail for `you@devh.in`". The app wakes, syncs over IMAP with its own stored credentials and builds the notification locally. A leaked FCM token or webhook secret therefore cannot expose mail metadata.

## Endpoints

| Route | Auth | Purpose |
|---|---|---|
| `POST /register` | `X-Register-Key` | `{ "email", "fcmToken", "installationId" }`. Called by the app. |
| `POST /unregister` | `X-Register-Key` | `{ "email", "installationId" }`. Called on sign-out. |
| `POST /webhook/mail` | `X-Webhook-Secret` header, `Authorization: Bearer`, or `?secret=` | Called by the mail server. Any JSON, form or plain-text body is accepted. Every `@devh.in` address found in it is treated as a recipient. |
| `GET /` | none | Health check. |

Only addresses on `devh.in`, `reviewbanchlabs.com` and `satyendra.in` are accepted (`MAIL_DOMAINS`, a comma-separated list; the default already contains all three). Registrations expire after `INSTALLATION_TTL_SECONDS` (default 60 days) and the app renews them on every launch.

## Deploy

```bash
cd backend && npm install
npx wrangler kv namespace create FCM_TOKENS      # paste the id into wrangler.toml
npx wrangler secret put GCP_SERVICE_ACCOUNT_KEY  # Firebase service account JSON (Firebase Admin / Cloud Messaging)
npx wrangler secret put WEBHOOK_SECRET           # long random string, also configured in the mail server webhook
npx wrangler secret put REGISTER_KEY             # long random string, also put in the app (below)
npx wrangler deploy
```

Test: `npm test`

## Point the app at it

1. In the Firebase console create a project, add an Android app with package `in.devh.mail`, and download `google-services.json` to `app/google-services.json` (git-ignored).
2. Create `secrets.properties` in the repo root (git-ignored):

```properties
PUSH_BACKEND_URL=https://devmail-push.<your-subdomain>.workers.dev
PUSH_REGISTER_KEY=<same value as REGISTER_KEY>
```

For CI release builds set the matching `PUSH_BACKEND_URL`, `PUSH_REGISTER_KEY` and `GOOGLE_SERVICES_JSON` (base64) repository secrets.

Without these the app still works and falls back to periodic background sync.

## Mail server webhook

mail.devh.in runs Mox. Per account, set an incoming webhook (account web page → Webhooks, or `IncomingWebhook` in `domains.conf`):

```
IncomingWebhook:
	URL: https://devmail-push.<your-subdomain>.workers.dev/webhook/mail
	Authorization: Bearer <WEBHOOK_SECRET>
```

Mox posts one webhook per delivered message; the Worker pushes only to `Meta.RcptTo` and accepts bodies up to 8MB (Mox includes the first text and HTML parts). Failed calls are retried by Mox with backoff.

Any other server works too: POST whenever a message is delivered, for example:

```
POST https://devmail-push.<your-subdomain>.workers.dev/webhook/mail
X-Webhook-Secret: <WEBHOOK_SECRET>
Content-Type: application/json

{ "to": "naveenxd@devh.in" }
```

The body format is flexible; only the recipient address needs to appear somewhere in it. Check delivery with:

```bash
curl -X POST "$WORKER_URL/webhook/mail" -H "X-Webhook-Secret: $WEBHOOK_SECRET" \
     -H 'Content-Type: application/json' -d '{"to":"you@devh.in"}'
# {"ok":true,"delivered":1}
```
