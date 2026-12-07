import assert from 'node:assert/strict';
import { test } from 'bun:test';
import worker, { extractRecipients } from '../src/index.ts';

class MemoryKv {
  values = new Map();
  async get(key, type) {
    const value = this.values.get(key);
    if (value === undefined) return null;
    return type === 'json' ? JSON.parse(value) : value;
  }
  async put(key, value) { this.values.set(key, value); }
  async delete(key) { this.values.delete(key); }
  async list({ prefix = '' }) {
    return { keys: [...this.values.keys()].filter((k) => k.startsWith(prefix)).map((name) => ({ name })) };
  }
}

// Random per run so no credential-looking literals live in the repository.
const randomSecret = () => crypto.randomUUID() + crypto.randomUUID();

const env = () => ({
  FCM_TOKENS: new MemoryKv(),
  WEBHOOK_SECRET: randomSecret(),
  REGISTER_KEY: randomSecret(),
  GCP_SERVICE_ACCOUNT_KEY: '{}',
  MAIL_DOMAINS: 'devh.in,reviewbanchlabs.com,satyendra.in'
});

const post = (path, body, headers = {}) =>
  new Request(`https://push.test${path}`, { method: 'POST', body: typeof body === 'string' ? body : JSON.stringify(body), headers });

test('extractRecipients finds only domain addresses in JSON, form and text', () => {
  assert.deepEqual(extractRecipients('{"to":["Naveen@devh.in","x@gmail.com"]}', 'application/json', 'devh.in'), ['naveen@devh.in']);
  assert.deepEqual(extractRecipients('rcpt=a%40devh.in', 'text/plain', 'devh.in'), []);
  assert.deepEqual(extractRecipients('delivered to <a@devh.in> and <a@devh.in>', 'text/plain', 'devh.in'), ['a@devh.in']);
});

test('recipients on every supported domain are found', () => {
  const domains = ['devh.in', 'reviewbanchlabs.com', 'satyendra.in'];
  assert.deepEqual(
    extractRecipients('{"to":["a@devh.in","b@reviewbanchlabs.com","c@satyendra.in","d@gmail.com"]}', 'application/json', domains),
    ['a@devh.in', 'b@reviewbanchlabs.com', 'c@satyendra.in']
  );
});

test('register requires the app key and a devh.in address', async () => {
  const e = env();
  const token = 'f'.repeat(40);
  const body = { email: 'me@devh.in', installationId: 'install-1234', fcmToken: token };
  assert.equal((await worker.fetch(post('/register', body), e)).status, 401);
  assert.equal((await worker.fetch(post('/register', { ...body, email: 'me@gmail.com' }, { 'X-Register-Key': e.REGISTER_KEY }), e)).status, 400);
  assert.equal((await worker.fetch(post('/register', body, { 'X-Register-Key': e.REGISTER_KEY }), e)).status, 200);
  assert.equal(e.FCM_TOKENS.values.has('inst:me@devh.in:install-1234'), true);
  assert.equal((await worker.fetch(post('/unregister', body, { 'X-Register-Key': e.REGISTER_KEY }), e)).status, 200);
  assert.equal(e.FCM_TOKENS.values.has('inst:me@devh.in:install-1234'), false);
});

test('webhook rejects a bad secret and ignores unknown recipients', async () => {
  const e = env();
  assert.equal((await worker.fetch(post('/webhook/mail', { to: 'me@devh.in' }, { 'X-Webhook-Secret': 'nope' }), e)).status, 401);
  const res = await worker.fetch(post('/webhook/mail', { to: 'me@devh.in' }, { 'X-Webhook-Secret': e.WEBHOOK_SECRET }), e);
  assert.equal(res.status, 200);
  assert.equal((await res.json()).delivered, 0);
});

test('Mox incoming webhook: only Meta.RcptTo is a recipient', () => {
  const payload = {
    Version: 0,
    From: [{ Name: '', Address: 'friend@devh.in' }],
    To: [{ Name: '', Address: 'me@devh.in' }],
    CC: [{ Name: '', Address: 'other@satyendra.in' }],
    Subject: 'hi',
    Text: 'ping third@devh.in',
    Meta: { MsgID: 1, MailFrom: 'friend@devh.in', RcptTo: 'Me@devh.in', MailboxName: 'Inbox' }
  };
  assert.deepEqual(extractRecipients(JSON.stringify(payload), 'application/json', ['devh.in', 'satyendra.in']), ['me@devh.in']);
});

test('webhook accepts a large Mox body and Bearer auth', async () => {
  const e = env();
  const body = { Text: 'x'.repeat(1024 * 1024), Meta: { RcptTo: 'me@devh.in' } };
  const res = await worker.fetch(post('/webhook/mail', body, { Authorization: `Bearer ${e.WEBHOOK_SECRET}` }), e);
  assert.equal(res.status, 200);
});
