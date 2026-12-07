/**
 * Devmail push relay for mail.devh.in.
 *
 *   mail server webhook ──► POST /webhook/mail ──► FCM data message ──► Devmail app ──► IMAP sync + notification
 *
 * The push carries NO message content, only "new mail for <address>". The app wakes up,
 * syncs over IMAP with its own credentials and builds the notification locally, so a
 * leaked push token can never expose mail metadata.
 *
 * Secrets (wrangler secret put ...):
 *   GCP_SERVICE_ACCOUNT_KEY  Firebase service account JSON (needs the FCM send role)
 *   WEBHOOK_SECRET           shared secret the mail server sends with each webhook
 *   REGISTER_KEY             app key sent by Devmail when it registers a device
 */

export interface Env {
  FCM_TOKENS: KVNamespace;
  GCP_SERVICE_ACCOUNT_KEY: string;
  WEBHOOK_SECRET: string;
  REGISTER_KEY: string;
  /** Comma-separated mail domains served by mail.devh.in (default: all three). */
  MAIL_DOMAINS?: string;
  GCP_PROJECT_ID?: string;
  INSTALLATION_TTL_SECONDS?: string;
}

interface Installation {
  email: string;
  installationId: string;
  fcmToken: string;
  expiresAt: number;
}

interface ServiceAccount {
  client_email: string;
  private_key: string;
  project_id?: string;
}

const MAX_BODY_BYTES = 64 * 1024;
/** Mox incoming webhooks carry the first text and HTML parts (each up to 1MB, JSON-escaped). */
const MAX_WEBHOOK_BODY_BYTES = 8 * 1024 * 1024;
const DEFAULT_TTL_SECONDS = 60 * 24 * 3600;
const EMAIL_RE = /[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}/g;

class HttpError extends Error {
  status: number;
  constructor(status: number, message: string) {
    super(message);
    this.status = status;
  }
}

export default {
  async fetch(request: Request, env: Env): Promise<Response> {
    const url = new URL(request.url);
    try {
      if (request.method === 'GET' && url.pathname === '/') return json({ ok: true, service: 'devmail-push' });
      if (request.method === 'POST' && url.pathname === '/register') return await handleRegister(request, env);
      if (request.method === 'POST' && url.pathname === '/unregister') return await handleUnregister(request, env);
      if (request.method === 'POST' && url.pathname === '/webhook/mail') return await handleMailWebhook(request, env, url);
      return json({ error: 'Not found' }, 404);
    } catch (error) {
      if (error instanceof HttpError) return json({ error: error.message }, error.status);
      console.error('Unhandled error:', error instanceof Error ? error.message : error);
      return json({ error: 'Internal error' }, 500);
    }
  }
};

// ---------------------------------------------------------------- handlers

async function handleRegister(request: Request, env: Env): Promise<Response> {
  requireSecret(request.headers.get('X-Register-Key'), env.REGISTER_KEY);
  const body = await readJson(request);
  const email = normalizeEmail(body.email, env);
  const installationId = validId(body.installationId);
  const fcmToken = typeof body.fcmToken === 'string' && /^[\w:.\-]{20,4096}$/.test(body.fcmToken)
    ? body.fcmToken : fail(400, 'Invalid fcmToken');
  await enforceRateLimit(env.FCM_TOKENS, `reg:${installationId}`, 30, 3600);

  const ttl = ttlSeconds(env);
  const record: Installation = { email, installationId, fcmToken, expiresAt: Date.now() + ttl * 1000 };
  await env.FCM_TOKENS.put(installKey(email, installationId), JSON.stringify(record), { expirationTtl: ttl });
  return json({ ok: true });
}

async function handleUnregister(request: Request, env: Env): Promise<Response> {
  requireSecret(request.headers.get('X-Register-Key'), env.REGISTER_KEY);
  const body = await readJson(request);
  const email = normalizeEmail(body.email, env);
  const installationId = validId(body.installationId);
  await env.FCM_TOKENS.delete(installKey(email, installationId));
  return json({ ok: true });
}

async function handleMailWebhook(request: Request, env: Env, url: URL): Promise<Response> {
  const supplied = request.headers.get('X-Webhook-Secret')
    ?? /^Bearer (.+)$/.exec(request.headers.get('Authorization') ?? '')?.[1]
    ?? url.searchParams.get('secret');
  requireSecret(supplied, env.WEBHOOK_SECRET);

  const text = await readText(request, MAX_WEBHOOK_BODY_BYTES);
  const domains = mailDomains(env);
  const recipients = extractRecipients(text, request.headers.get('Content-Type') ?? '', domains);
  if (recipients.length === 0) return json({ ok: true, delivered: 0, note: 'no recipient on a supported domain found' });

  let delivered = 0;
  for (const email of recipients) {
    const installs = await listInstallations(env.FCM_TOKENS, email);
    const results = await Promise.allSettled(installs.map((install) => sendPush(env, install)));
    results.forEach((result, index) => {
      if (result.status === 'fulfilled') delivered++;
      else console.error('FCM delivery failed:', String(result.reason));
      void index;
    });
  }
  return json({ ok: true, delivered });
}

// ---------------------------------------------------------------- recipients

/** Mail servers disagree on webhook shapes, so accept anything: JSON, form data or plain text. */
export const DEFAULT_MAIL_DOMAINS = ['devh.in', 'reviewbanchlabs.com', 'satyendra.in'];

export function mailDomains(env: Env): string[] {
  const configured = (env.MAIL_DOMAINS ?? '').split(',').map((d) => d.trim().toLowerCase()).filter(Boolean);
  return configured.length > 0 ? configured : DEFAULT_MAIL_DOMAINS;
}

export function extractRecipients(raw: string, contentType: string, domainOrDomains: string | string[]): string[] {
  const domains = Array.isArray(domainOrDomains) ? domainOrDomains : [domainOrDomains];
  const found = new Set<string>();
  let haystack = raw;
  if (/json/i.test(contentType) || raw.trim().startsWith('{') || raw.trim().startsWith('[')) {
    try {
      const parsed = JSON.parse(raw);
      // Mox incoming webhook: one call per delivered message, the account's address is Meta.RcptTo.
      // Ignore From/CC/body text, which can name other local addresses.
      const moxRcpt = parsed?.Meta?.RcptTo;
      haystack = typeof moxRcpt === 'string' ? moxRcpt : collectStrings(parsed, []).join('\n');
    } catch {
      // fall back to scanning the raw text
    }
  }
  for (const match of haystack.matchAll(EMAIL_RE)) {
    const address = match[0].toLowerCase();
    if (domains.some((domain) => address.endsWith(`@${domain}`))) found.add(address);
  }
  return [...found].slice(0, 20);
}

function collectStrings(value: unknown, out: string[]): string[] {
  if (typeof value === 'string') out.push(value);
  else if (Array.isArray(value)) value.forEach((item) => collectStrings(item, out));
  else if (value && typeof value === 'object') Object.values(value).forEach((item) => collectStrings(item, out));
  return out;
}

// ---------------------------------------------------------------- storage

const installKey = (email: string, installationId: string) => `inst:${email}:${installationId}`;

async function listInstallations(kv: KVNamespace, email: string): Promise<Installation[]> {
  const listed = await kv.list({ prefix: `inst:${email}:` });
  const records = await Promise.all(listed.keys.map((key) => kv.get<Installation>(key.name, 'json')));
  return records.filter((record): record is Installation => !!record && record.expiresAt > Date.now());
}

async function enforceRateLimit(kv: KVNamespace, key: string, limit: number, windowSec: number): Promise<void> {
  const rlKey = `rl:${key}`;
  const current = Number.parseInt((await kv.get(rlKey)) ?? '0', 10) || 0;
  if (current >= limit) throw new HttpError(429, 'Too many requests');
  await kv.put(rlKey, String(current + 1), { expirationTtl: Math.max(windowSec, 60) });
}

// ---------------------------------------------------------------- FCM

async function sendPush(env: Env, install: Installation): Promise<void> {
  const serviceAccount = JSON.parse(env.GCP_SERVICE_ACCOUNT_KEY) as ServiceAccount;
  const projectId = serviceAccount.project_id ?? env.GCP_PROJECT_ID;
  if (!projectId) throw new Error('GCP project id missing');
  const accessToken = await googleAccessToken(serviceAccount);
  const response = await fetch(`https://fcm.googleapis.com/v1/projects/${projectId}/messages:send`, {
    method: 'POST',
    headers: { Authorization: `Bearer ${accessToken}`, 'Content-Type': 'application/json' },
    body: JSON.stringify({
      message: {
        token: install.fcmToken,
        data: { type: 'new_email', email: install.email },
        android: { priority: 'HIGH', ttl: '600s', collapse_key: 'new_email' }
      }
    })
  });
  if (response.ok) return;
  const text = await response.text();
  if (response.status === 404 || text.includes('UNREGISTERED')) {
    await env.FCM_TOKENS.delete(installKey(install.email, install.installationId));
    return;
  }
  throw new Error(`FCM returned ${response.status}`);
}

let cachedToken: { value: string; expiresAt: number } | null = null;

async function googleAccessToken(serviceAccount: ServiceAccount): Promise<string> {
  if (cachedToken && cachedToken.expiresAt > Date.now() + 60_000) return cachedToken.value;
  const now = Math.floor(Date.now() / 1000);
  const signingInput = `${b64url(JSON.stringify({ alg: 'RS256', typ: 'JWT' }))}.${b64url(JSON.stringify({
    iss: serviceAccount.client_email,
    scope: 'https://www.googleapis.com/auth/firebase.messaging',
    aud: 'https://oauth2.googleapis.com/token',
    exp: now + 3600,
    iat: now
  }))}`;
  const pem = serviceAccount.private_key.replace(/-----[A-Z ]+-----/g, '').replace(/\s+/g, '');
  const keyBytes = Uint8Array.from(atob(pem), (c) => c.charCodeAt(0));
  const key = await crypto.subtle.importKey('pkcs8', keyBytes, { name: 'RSASSA-PKCS1-v1_5', hash: 'SHA-256' }, false, ['sign']);
  const signature = await crypto.subtle.sign('RSASSA-PKCS1-v1_5', key, new TextEncoder().encode(signingInput));
  const response = await fetch('https://oauth2.googleapis.com/token', {
    method: 'POST',
    headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
    body: new URLSearchParams({ grant_type: 'urn:ietf:params:oauth:grant-type:jwt-bearer', assertion: `${signingInput}.${b64url(signature)}` })
  });
  if (!response.ok) throw new Error(`Google token exchange returned ${response.status}`);
  const data = (await response.json()) as { access_token?: string; expires_in?: number };
  if (!data.access_token) throw new Error('Google token exchange returned no token');
  cachedToken = { value: data.access_token, expiresAt: Date.now() + (data.expires_in ?? 3000) * 1000 };
  return data.access_token;
}

function b64url(input: string | ArrayBuffer): string {
  const bytes = typeof input === 'string' ? new TextEncoder().encode(input) : new Uint8Array(input);
  let binary = '';
  bytes.forEach((b) => (binary += String.fromCharCode(b)));
  return btoa(binary).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
}

// ---------------------------------------------------------------- helpers

function json(body: unknown, status = 200): Response {
  return new Response(JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json' } });
}

function fail(status: number, message: string): never {
  throw new HttpError(status, message);
}

function requireSecret(supplied: string | null | undefined, expected: string | undefined): void {
  if (!expected || expected.length < 16) throw new HttpError(500, 'Server secret is not configured');
  if (!supplied || !timingSafeEqual(supplied, expected)) throw new HttpError(401, 'Unauthorized');
}

function timingSafeEqual(a: string, b: string): boolean {
  const ea = new TextEncoder().encode(a);
  const eb = new TextEncoder().encode(b);
  let diff = ea.length ^ eb.length;
  for (let i = 0; i < Math.max(ea.length, eb.length); i++) diff |= (ea[i] ?? 0) ^ (eb[i] ?? 0);
  return diff === 0;
}

async function readText(request: Request, maxBytes = MAX_BODY_BYTES): Promise<string> {
  const text = await request.text();
  if (new TextEncoder().encode(text).length > maxBytes) throw new HttpError(413, 'Request body too large');
  return text;
}

async function readJson(request: Request): Promise<Record<string, unknown>> {
  try {
    const value = JSON.parse(await readText(request));
    if (value && typeof value === 'object' && !Array.isArray(value)) return value as Record<string, unknown>;
  } catch (error) {
    if (error instanceof HttpError) throw error;
  }
  throw new HttpError(400, 'Invalid JSON body');
}

function normalizeEmail(value: unknown, env: Env): string {
  const domains = mailDomains(env);
  if (typeof value !== 'string') throw new HttpError(400, 'Invalid email');
  const email = value.trim().toLowerCase();
  if (!/^[a-z0-9._%+-]{1,64}@[a-z0-9.-]+\.[a-z]{2,}$/.test(email) || !domains.some((d) => email.endsWith(`@${d}`))) {
    throw new HttpError(400, `Only ${domains.map((d) => '@' + d).join(', ')} addresses are supported`);
  }
  return email;
}

function validId(value: unknown): string {
  if (typeof value !== 'string' || !/^[A-Za-z0-9-]{8,64}$/.test(value)) throw new HttpError(400, 'Invalid installationId');
  return value;
}

function ttlSeconds(env: Env): number {
  const parsed = Number.parseInt(env.INSTALLATION_TTL_SECONDS ?? '', 10);
  return Number.isFinite(parsed) && parsed >= 3600 && parsed <= 7776000 ? parsed : DEFAULT_TTL_SECONDS;
}
