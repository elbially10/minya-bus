// سيرفر توصيل إشعارات أبو البنات للرحلات (Cloudflare Workers)
// - إشعارات الموقع: الموقع بيشفّرها بنفسه، والسيرفر ده بيوصّلها بس
// - إشعارات تطبيق الأندرويد: بتتبعت عن طريق خدمة جوجل (FCM) بمفتاح الخدمة المحفوظ سرّي هنا (FCM_SA)
const PROJECT = "menyet-elnasr";
const ORIGINS = ["https://menyet-elnasr.web.app", "https://menyet-elnasr.firebaseapp.com"];
const HOSTS = /(^|\.)(fcm\.googleapis\.com|push\.services\.mozilla\.com|push\.apple\.com|notify\.windows\.com|push\.microsoft\.com)$/;
const enc = new TextEncoder();
const unb64u = s => { s = s.replace(/-/g, "+").replace(/_/g, "/"); while (s.length % 4) s += "="; return Uint8Array.from(atob(s), c => c.charCodeAt(0)); };
const b64u = b => btoa(String.fromCharCode(...new Uint8Array(b))).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
const b64uS = s => b64u(enc.encode(s));
let jwks = null, jwksAt = 0;
async function verify(tok) {
  const [h, p, s] = (tok || "").split("."); if (!s) throw 0;
  const hd = JSON.parse(new TextDecoder().decode(unb64u(h))), pl = JSON.parse(new TextDecoder().decode(unb64u(p)));
  if (!jwks || Date.now() - jwksAt > 3600e3) { jwks = await (await fetch("https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com")).json(); jwksAt = Date.now(); }
  const jwk = jwks.keys.find(k => k.kid === hd.kid); if (!jwk) throw 0;
  const key = await crypto.subtle.importKey("jwk", jwk, { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" }, false, ["verify"]);
  if (!await crypto.subtle.verify("RSASSA-PKCS1-v1_5", key, unb64u(s), enc.encode(h + "." + p))) throw 0;
  if (pl.aud !== PROJECT || pl.iss !== "https://securetoken.google.com/" + PROJECT || pl.exp < Date.now() / 1000 || !pl.sub) throw 0;
  return pl.sub;
}
// تصريح دخول لخدمة FCM من مفتاح الخدمة (بيتجدد كل ساعة)
let gTok = null, gExp = 0;
async function googleToken(env) {
  if (gTok && Date.now() < gExp) return gTok;
  const sa = JSON.parse(env.FCM_SA), now = Math.floor(Date.now() / 1000);
  const head = b64uS(JSON.stringify({ alg: "RS256", typ: "JWT" }));
  const body = b64uS(JSON.stringify({ iss: sa.client_email, scope: "https://www.googleapis.com/auth/firebase.messaging", aud: "https://oauth2.googleapis.com/token", iat: now, exp: now + 3600 }));
  const der = Uint8Array.from(atob(sa.private_key.replace(/-----[^-]+-----|\s/g, "")), c => c.charCodeAt(0));
  const k = await crypto.subtle.importKey("pkcs8", der, { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" }, false, ["sign"]);
  const sig = b64u(await crypto.subtle.sign("RSASSA-PKCS1-v1_5", k, enc.encode(head + "." + body)));
  const r = await fetch("https://oauth2.googleapis.com/token", { method: "POST", headers: { "content-type": "application/x-www-form-urlencoded" }, body: "grant_type=urn%3Aietf%3Aparams%3Aoauth%3Agrant-type%3Ajwt-bearer&assertion=" + head + "." + body + "." + sig });
  const j = await r.json(); if (!j.access_token) throw new Error("token");
  gTok = j.access_token; gExp = Date.now() + (j.expires_in - 120) * 1000; return gTok;
}
const S = (v, n) => String(v == null ? "" : v).slice(0, n);
async function sendFcm(env, m) {
  if (!env.FCM_SA || typeof m.fcm !== "string" || m.fcm.length > 400) return 400;
  const p = m.data || {};
  const data = { title: S(p.title, 120) || "أبو البنات للرحلات", body: S(p.body, 600), tag: S(p.tag, 80), url: S(p.url, 200).startsWith("/") ? S(p.url, 200) : "/" };
  const msg = { message: { token: m.fcm, data, android: { priority: "HIGH", ttl: "21600s", notification: { title: data.title, body: data.body, tag: data.tag || undefined, channel_id: /^new-/.test(data.tag) ? "book" : /^(pay|rp)-/.test(data.tag) ? "pay" : "trips", sound: "default", default_vibrate_timings: true } }, notification: { title: data.title, body: data.body } } };
  const r = await fetch(`https://fcm.googleapis.com/v1/projects/${PROJECT}/messages:send`, { method: "POST", headers: { authorization: "Bearer " + await googleToken(env), "content-type": "application/json" }, body: JSON.stringify(msg) });
  return r.status;
}
export default {
  async fetch(req, env, ctx) {
    const o = req.headers.get("origin") || "";
    const h = { "Access-Control-Allow-Origin": ORIGINS.includes(o) ? o : ORIGINS[0], "Access-Control-Allow-Headers": "content-type,authorization", "Access-Control-Allow-Methods": "GET,POST,OPTIONS", "Content-Type": "application/json", "Cache-Control": "no-store" };
    const J = (x, st = 200) => new Response(JSON.stringify(x), { status: st, headers: h });
    if (req.method === "OPTIONS") return new Response(null, { headers: h });
    const u = new URL(req.url);
    // ملف التطبيق وبيانات آخر نسخة: دايمًا من الملفات المرفوعة
    // اللينك من غير ملف (أو /app.apk أو /download): يحوّل على ملف التطبيق
    if (req.method === "GET" && (u.pathname === "/app.apk" || u.pathname === "/download" || (u.pathname === "/" && /text\/html/.test(req.headers.get("accept") || ""))))
      return new Response(null, { status: 302, headers: { Location: "/abu-elbanat.apk?v=" + Date.now(), "Cache-Control": "no-store" } });
    if (env.ASSETS && (u.pathname === "/abu-elbanat.apk" || u.pathname === "/app.json")) { const r = await env.ASSETS.fetch(new Request(u.origin + u.pathname, { headers: req.headers, method: req.method })); const h = new Headers(r.headers); h.set("Cache-Control", "no-store"); return new Response(r.body, { status: r.status, headers: h }); }
    if (u.pathname === "/send" && req.method === "POST") {
      try { await verify((req.headers.get("authorization") || "").replace(/^Bearer\s+/i, "")); } catch { return J({ error: "auth" }, 401); }
      let b; try { b = await req.json(); } catch { return J({ error: "bad" }, 400); }
      const msgs = Array.isArray(b.msgs) ? b.msgs.slice(0, 20) : [];
      // إشعار تجربة: بيتبعت بعد شوية عشان الشخص يلحق يقفل التطبيق ويشوفه بيوصل
      const wait = Math.min(Math.max(+b.delay || 0, 0), 25);
      const run = () => Promise.all(msgs.map(async m => {
        try {
          if (m.fcm) return await sendFcm(env, m);
          const ep = new URL(m.endpoint); if (ep.protocol !== "https:" || !HOSTS.test(ep.hostname)) return 400;
          const r = await fetch(ep, { method: "POST", body: unb64u(m.body), headers: { Authorization: String(m.auth || ""), "Content-Encoding": "aes128gcm", "Content-Type": "application/octet-stream", TTL: "21600", Urgency: "high" } });
          return r.status;
        } catch { return 500; }
      }));
      if (wait && ctx) { ctx.waitUntil(new Promise(k => setTimeout(k, wait * 1000)).then(run)); return J({ queued: msgs.length }); }
      const res = await run();
      return J({ res });
    }
    return J({ ok: true, app: "minya-push", fcm: !!env.FCM_SA });
  }
};
