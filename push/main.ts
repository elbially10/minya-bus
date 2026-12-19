// سيرفر إشعارات أبو ملك للرحلات (Deno Deploy — مجاني ومن غير كارت)
// GET  /key   → المفتاح العام للإشعارات
// POST /send  → يبعت إشعار لأجهزة معيّنة (لازم يكون معاه دخول صالح من الموقع)
const PROJECT = "menyet-elnasr";
const ORIGINS = ["https://menyet-elnasr.web.app", "https://menyet-elnasr.firebaseapp.com"];
const enc = new TextEncoder();
const b64u = (b: ArrayBuffer | Uint8Array) => btoa(String.fromCharCode(...new Uint8Array(b))).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
const unb64u = (s: string) => { s = s.replace(/-/g, "+").replace(/_/g, "/"); while (s.length % 4) s += "="; return Uint8Array.from(atob(s), c => c.charCodeAt(0)); };
const cat = (...a: Uint8Array[]) => { const o = new Uint8Array(a.reduce((n, x) => n + x.length, 0)); let i = 0; for (const x of a) { o.set(x, i); i += x.length; } return o; };
async function hmac(key: Uint8Array, data: Uint8Array) { const k = await crypto.subtle.importKey("raw", key, { name: "HMAC", hash: "SHA-256" }, false, ["sign"]); return new Uint8Array(await crypto.subtle.sign("HMAC", k, data)); }

// ---- مفاتيح VAPID: بتتعمل مرة واحدة وتتحفظ (KV أو متغيرات البيئة)
let kv: Deno.Kv | null = null;
try { kv = await Deno.openKv(); } catch { kv = null; }
type Vk = { pub: string; jwk: JsonWebKey };
let VK: Vk | null = null;
async function vapid(): Promise<{ pub: string; key: CryptoKey }> {
  if (!VK) {
    const envJ = Deno.env.get("VAPID_JWK");
    if (envJ) VK = JSON.parse(envJ);
    else if (kv) { const r = await kv.get<Vk>(["vapid"]); VK = r.value; }
    if (!VK) {
      const p = await crypto.subtle.generateKey({ name: "ECDSA", namedCurve: "P-256" }, true, ["sign", "verify"]) as CryptoKeyPair;
      const pub = b64u(await crypto.subtle.exportKey("raw", p.publicKey)), jwk = await crypto.subtle.exportKey("jwk", p.privateKey);
      const v = { pub, jwk };
      if (kv) { const r = await kv.get<Vk>(["vapid"]); if (r.value) VK = r.value; else { await kv.atomic().check(r).set(["vapid"], v).commit(); VK = (await kv.get<Vk>(["vapid"])).value || v; } }
      else VK = v;
    }
  }
  return { pub: VK!.pub, key: await crypto.subtle.importKey("jwk", VK!.jwk, { name: "ECDSA", namedCurve: "P-256" }, false, ["sign"]) };
}
async function vapidJWT(endpoint: string) {
  const { pub, key } = await vapid(), aud = new URL(endpoint).origin;
  const h = b64u(enc.encode(JSON.stringify({ typ: "JWT", alg: "ES256" }))), p = b64u(enc.encode(JSON.stringify({ aud, exp: Math.floor(Date.now() / 1000) + 12 * 3600, sub: "mailto:admin@minyabus.app" })));
  const sig = await crypto.subtle.sign({ name: "ECDSA", hash: "SHA-256" }, key, enc.encode(h + "." + p));
  return { auth: `vapid t=${h}.${p}.${b64u(sig)}, k=${pub}` };
}

// ---- تشفير الرسالة (RFC 8291 aes128gcm)
async function encrypt(sub: { keys: { p256dh: string; auth: string } }, text: string) {
  const ua = unb64u(sub.keys.p256dh), secret = unb64u(sub.keys.auth);
  const as = await crypto.subtle.generateKey({ name: "ECDH", namedCurve: "P-256" }, true, ["deriveBits"]) as CryptoKeyPair;
  const asPub = new Uint8Array(await crypto.subtle.exportKey("raw", as.publicKey));
  const uaKey = await crypto.subtle.importKey("raw", ua, { name: "ECDH", namedCurve: "P-256" }, false, []);
  const ecdh = new Uint8Array(await crypto.subtle.deriveBits({ name: "ECDH", public: uaKey }, as.privateKey, 256));
  const prkKey = await hmac(secret, ecdh);
  const ikm = await hmac(prkKey, cat(enc.encode("WebPush: info\0"), ua, asPub, new Uint8Array([1])));
  const salt = crypto.getRandomValues(new Uint8Array(16)), prk = await hmac(salt, ikm);
  const cek = (await hmac(prk, cat(enc.encode("Content-Encoding: aes128gcm\0"), new Uint8Array([1])))).slice(0, 16);
  const nonce = (await hmac(prk, cat(enc.encode("Content-Encoding: nonce\0"), new Uint8Array([1])))).slice(0, 12);
  const k = await crypto.subtle.importKey("raw", cek, "AES-GCM", false, ["encrypt"]);
  const ct = new Uint8Array(await crypto.subtle.encrypt({ name: "AES-GCM", iv: nonce }, k, cat(enc.encode(text), new Uint8Array([2]))));
  const rs = new Uint8Array([0, 0, 16, 0]);
  return cat(salt, rs, new Uint8Array([asPub.length]), asPub, ct);
}
async function sendOne(sub: { endpoint: string; keys: { p256dh: string; auth: string } }, text: string) {
  if (!/^https:\/\//.test(sub?.endpoint || "") || !sub.keys?.p256dh || !sub.keys?.auth) return 400;
  const { auth } = await vapidJWT(sub.endpoint), body = await encrypt(sub, text);
  const r = await fetch(sub.endpoint, { method: "POST", headers: { Authorization: auth, "Content-Encoding": "aes128gcm", "Content-Type": "application/octet-stream", TTL: "900", Urgency: "high" }, body });
  await r.body?.cancel();
  return r.status;
}

// ---- التأكد إن الطلب جاي من حد داخل على الموقع
let jwks: { keys: JsonWebKey[] } | null = null, jwksAt = 0;
async function verify(tok: string) {
  const [h, p, s] = tok.split("."); if (!s) throw 0;
  const hd = JSON.parse(new TextDecoder().decode(unb64u(h))), pl = JSON.parse(new TextDecoder().decode(unb64u(p)));
  if (!jwks || Date.now() - jwksAt > 3600e3) { jwks = await (await fetch("https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com")).json(); jwksAt = Date.now(); }
  const jwk = jwks!.keys.find((k: JsonWebKey & { kid?: string }) => k.kid === hd.kid); if (!jwk) throw 0;
  const key = await crypto.subtle.importKey("jwk", jwk, { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" }, false, ["verify"]);
  if (!await crypto.subtle.verify("RSASSA-PKCS1-v1_5", key, unb64u(s), enc.encode(h + "." + p))) throw 0;
  const now = Date.now() / 1000;
  if (pl.aud !== PROJECT || pl.iss !== "https://securetoken.google.com/" + PROJECT || pl.exp < now || !pl.sub) throw 0;
  return pl.sub as string;
}

const lim = new Map<string, number[]>();
Deno.serve(async req => {
  const o = req.headers.get("origin") || "";
  const h = { "Access-Control-Allow-Origin": ORIGINS.includes(o) ? o : ORIGINS[0], "Access-Control-Allow-Headers": "content-type,authorization", "Access-Control-Allow-Methods": "GET,POST,OPTIONS", "Content-Type": "application/json" };
  const J = (x: unknown, st = 200) => new Response(JSON.stringify(x), { status: st, headers: h });
  if (req.method === "OPTIONS") return new Response(null, { headers: h });
  const u = new URL(req.url);
  if (u.pathname === "/key") return J({ key: (await vapid()).pub });
  if (u.pathname === "/send" && req.method === "POST") {
    let uid = ""; try { uid = await verify((req.headers.get("authorization") || "").replace(/^Bearer\s+/i, "")); } catch { return J({ error: "auth" }, 401); }
    const t = Date.now(), a = (lim.get(uid) || []).filter(x => t - x < 60e3); if (a.length > 40) return J({ error: "slow" }, 429); a.push(t); lim.set(uid, a);
    let b: { subs?: unknown[]; payload?: Record<string, unknown> }; try { b = await req.json(); } catch { return J({ error: "bad" }, 400); }
    const subs = Array.isArray(b.subs) ? b.subs.slice(0, 20) : [], text = JSON.stringify(b.payload || {}).slice(0, 2500);
    const res = await Promise.all(subs.map(s => sendOne(s as never, text).catch(() => 500)));
    return J({ res });
  }
  return J({ ok: true, app: "minya-push" });
});
