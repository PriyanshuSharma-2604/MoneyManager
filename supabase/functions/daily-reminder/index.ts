// Money Manager daily reminder: a Supabase Edge Function.
// A cron job calls it every 15 minutes. It sends each person's reminder once a day, at the
// time they chose in their own time zone, by email (Resend) and as a notification (Web Push).
// It never sees anyone's records: those stay encrypted in the vaults table. It only reads the
// reminders table, which holds a time, a time zone, the account email and push addresses.
//
// Secrets (Edge Functions > Secrets): CRON_SECRET, VAPID_PUBLIC_KEY, VAPID_PRIVATE_KEY,
// APP_URL, and RESEND_API_KEY for email. SUPABASE_URL and SUPABASE_SERVICE_ROLE_KEY are
// provided by Supabase.
// No libraries: push encryption (RFC 8291) and VAPID (RFC 8292) use Web Crypto directly.

const env = (k) => (globalThis.Deno ? Deno.env.get(k) : process.env[k]) || '';
const te = new TextEncoder();
const b64u = (u) => btoa(String.fromCharCode(...new Uint8Array(u))).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
const unb64u = (s) => Uint8Array.from(atob(s.replace(/-/g, '+').replace(/_/g, '/') + '==='.slice((s.length + 3) % 4)), (c) => c.charCodeAt(0));
const cat = (...a) => { const o = new Uint8Array(a.reduce((n, x) => n + x.length, 0)); let i = 0; for (const x of a) { o.set(x, i); i += x.length; } return o; };

// ---------- database (service role, server side only) ----------
function db(path, o = {}) {
  const key = env('SUPABASE_SERVICE_ROLE_KEY');
  return fetch(env('SUPABASE_URL') + '/rest/v1/' + path, {
    method: o.method || 'GET',
    headers: { apikey: key, ...(key.startsWith('eyJ') ? { Authorization: 'Bearer ' + key } : {}), 'Content-Type': 'application/json', Prefer: 'return=representation' },
    body: o.body && JSON.stringify(o.body),
  }).then(async (r) => { if (!r.ok) throw new Error('db ' + r.status + ' ' + (await r.text()).slice(0, 200)); return r.json(); });
}

// ---------- time ----------
function localNow(now, tz) {
  try {
    const p = Object.fromEntries(new Intl.DateTimeFormat('en-CA', { timeZone: tz, year: 'numeric', month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit', hourCycle: 'h23' }).formatToParts(now).map((x) => [x.type, x.value]));
    return { date: `${p.year}-${p.month}-${p.day}`, min: +p.hour * 60 + +p.minute };
  } catch { return null; }
}

// ---------- web push ----------
async function hkdf(salt, ikm, info, bytes) {
  const k = await crypto.subtle.importKey('raw', ikm, 'HKDF', false, ['deriveBits']);
  return new Uint8Array(await crypto.subtle.deriveBits({ name: 'HKDF', hash: 'SHA-256', salt, info }, k, bytes * 8));
}
// RFC 8291: encrypt the message so only the subscribed browser can read it.
async function encrypt(sub, text) {
  const ua = unb64u(sub.keys.p256dh), auth = unb64u(sub.keys.auth);
  const eph = await crypto.subtle.generateKey({ name: 'ECDH', namedCurve: 'P-256' }, true, ['deriveBits']);
  const as = new Uint8Array(await crypto.subtle.exportKey('raw', eph.publicKey));
  const uaKey = await crypto.subtle.importKey('raw', ua, { name: 'ECDH', namedCurve: 'P-256' }, false, []);
  const shared = new Uint8Array(await crypto.subtle.deriveBits({ name: 'ECDH', public: uaKey }, eph.privateKey, 256));
  const ikm = await hkdf(auth, shared, cat(te.encode('WebPush: info\0'), ua, as), 32);
  const salt = crypto.getRandomValues(new Uint8Array(16));
  const cek = await hkdf(salt, ikm, te.encode('Content-Encoding: aes128gcm\0'), 16);
  const nonce = await hkdf(salt, ikm, te.encode('Content-Encoding: nonce\0'), 12);
  const key = await crypto.subtle.importKey('raw', cek, 'AES-GCM', false, ['encrypt']);
  const ct = new Uint8Array(await crypto.subtle.encrypt({ name: 'AES-GCM', iv: nonce }, key, cat(te.encode(text), new Uint8Array([2]))));
  return cat(salt, new Uint8Array([0, 0, 16, 0]), new Uint8Array([as.length]), as, ct);
}
// RFC 8292: a signed token that tells the push service this server owns the keys.
let signKey;
async function vapid(endpoint) {
  const pub = unb64u(env('VAPID_PUBLIC_KEY'));
  signKey ||= await crypto.subtle.importKey('jwk', { kty: 'EC', crv: 'P-256', x: b64u(pub.slice(1, 33)), y: b64u(pub.slice(33, 65)), d: env('VAPID_PRIVATE_KEY'), ext: true }, { name: 'ECDSA', namedCurve: 'P-256' }, false, ['sign']);
  const part = (o) => b64u(te.encode(JSON.stringify(o)));
  const body = part({ typ: 'JWT', alg: 'ES256' }) + '.' + part({ aud: new URL(endpoint).origin, exp: Math.floor(Date.now() / 1000) + 12 * 3600, sub: env('APP_URL') || 'mailto:noreply@example.invalid' });
  const sig = await crypto.subtle.sign({ name: 'ECDSA', hash: 'SHA-256' }, signKey, te.encode(body));
  return `vapid t=${body}.${b64u(sig)}, k=${env('VAPID_PUBLIC_KEY')}`;
}
// Push addresses come from the browser, but a signed-in person could save any address. Only the
// real browser push services are contacted, so this server can't be made to call anywhere else.
const PUSH_HOSTS = /^(fcm\.googleapis\.com|updates\.push\.services\.mozilla\.com|push\.services\.mozilla\.com|web\.push\.apple\.com|[a-z0-9-]+\.push\.apple\.com|[a-z0-9-]+\.notify\.windows\.com)$/;
function pushable(endpoint) {
  try {
    const u = new URL(endpoint);
    if (env('PUSH_ALLOW_HTTP')) return true; // local tests only
    return u.protocol === 'https:' && !u.port && PUSH_HOSTS.test(u.hostname);
  } catch { return false; }
}
// Returns 'ok', 'gone' (the browser unsubscribed, or the address isn't a push service; forget it) or 'failed'.
async function push(sub, msg) {
  try {
    if (!sub || typeof sub.endpoint !== 'string' || !pushable(sub.endpoint)) return 'gone';
    const r = await fetch(sub.endpoint, { method: 'POST', headers: { Authorization: await vapid(sub.endpoint), TTL: '43200', Urgency: 'normal', 'Content-Encoding': 'aes128gcm', 'Content-Type': 'application/octet-stream' }, body: await encrypt(sub, JSON.stringify(msg)) });
    return r.ok ? 'ok' : r.status === 404 || r.status === 410 ? 'gone' : 'failed';
  } catch { return 'failed'; }
}

// ---------- email ----------
async function email(to, link) {
  if (!env('RESEND_API_KEY') || !to) return 'skipped';
  const html = `<div style="font-family:system-ui,sans-serif;font-size:16px;line-height:1.5;color:#211428">
<p>Hi,</p><p>Take a minute to add today’s spending and income to Money Manager, while you still remember it.</p>
<p><a href="${link}" style="display:inline-block;background:#ff8fa3;color:#211428;padding:10px 18px;border-radius:10px;text-decoration:none;font-weight:600">Add today’s entries</a></p>
<p style="color:#7a6b85;font-size:13px">You get this because you turned on the daily reminder in Money Manager. To stop it, open Settings &gt; Daily reminder.</p></div>`;
  const r = await fetch('https://api.resend.com/emails', {
    method: 'POST', headers: { Authorization: 'Bearer ' + env('RESEND_API_KEY'), 'Content-Type': 'application/json' },
    body: JSON.stringify({ from: env('EMAIL_FROM') || 'Money Manager <onboarding@resend.dev>', to: [to], subject: 'Add today’s entries', html, text: `Take a minute to add today’s spending and income to Money Manager: ${link}` }),
  }).catch(() => null);
  return r && r.ok ? 'ok' : 'failed';
}

// ---------- the job ----------
export async function run(now = new Date()) {
  const rows = await db('reminders?select=user_id,at_min,tz,email,push,last_sent,addr');
  const app = env('APP_URL'), link = app ? new URL('./?add=1', app).href : '';
  const out = { due: 0, emails: 0, pushes: 0 };
  for (const r of rows) {
    const t = localNow(now, r.tz);
    // Due from the chosen time for an hour, once a day.
    if (!t || r.last_sent === t.date || t.min < r.at_min || t.min >= r.at_min + 60) continue;
    // Claim the day first so two overlapping runs can't both send.
    const got = await db(`reminders?user_id=eq.${r.user_id}&or=(last_sent.is.null,last_sent.neq.${t.date})`, { method: 'PATCH', body: { last_sent: t.date } });
    if (!got.length) continue;
    out.due++;
    if (r.email && (await email(r.addr, link)) === 'ok') out.emails++;
    const subs = Array.isArray(r.push) ? r.push : [], keep = [];
    for (const s of subs) {
      const res = await push(s, { title: 'Money Manager', body: 'Add today’s entries while you still remember them.', url: './?add=1' });
      if (res !== 'gone') keep.push(s);
      if (res === 'ok') out.pushes++;
    }
    if (keep.length !== subs.length) await db(`reminders?user_id=eq.${r.user_id}`, { method: 'PATCH', body: { push: keep } });
  }
  return out;
}

// Compares in constant time, so response timing can't reveal the secret a character at a time.
function same(a, b) {
  const x = te.encode(a), y = te.encode(b);
  let d = x.length ^ y.length;
  for (let i = 0; i < y.length; i++) d |= (x[i] ?? 0) ^ y[i];
  return d === 0;
}

if (globalThis.Deno) {
  Deno.serve(async (req) => {
    const secret = env('CRON_SECRET');
    if (!secret || !same(req.headers.get('x-cron-secret') || '', secret)) return new Response('Not allowed', { status: 401 });
    try { return Response.json(await run()); }
    catch (e) { console.error(e); return new Response('Failed', { status: 500 }); }
  });
}
