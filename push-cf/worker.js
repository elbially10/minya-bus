// سيرفر توصيل إشعارات أبو ملك للرحلات (Cloudflare Workers — مجاني ومن غير كارت)
// الموقع بيشفّر الإشعار بنفسه، والسيرفر ده بيوصّله لخدمة الإشعارات بتاعة الموبايل بس
const PROJECT = "menyet-elnasr";
const ORIGINS = ["https://menyet-elnasr.web.app", "https://menyet-elnasr.firebaseapp.com"];
const HOSTS = /(^|\.)(fcm\.googleapis\.com|push\.services\.mozilla\.com|push\.apple\.com|notify\.windows\.com|push\.microsoft\.com)$/;
const enc = new TextEncoder();
const unb64u = s => { s = s.replace(/-/g, "+").replace(/_/g, "/"); while (s.length % 4) s += "="; return Uint8Array.from(atob(s), c => c.charCodeAt(0)); };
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
export default {
  async fetch(req) {
    const o = req.headers.get("origin") || "";
    const h = { "Access-Control-Allow-Origin": ORIGINS.includes(o) ? o : ORIGINS[0], "Access-Control-Allow-Headers": "content-type,authorization", "Access-Control-Allow-Methods": "GET,POST,OPTIONS", "Content-Type": "application/json" };
    const J = (x, st = 200) => new Response(JSON.stringify(x), { status: st, headers: h });
    if (req.method === "OPTIONS") return new Response(null, { headers: h });
    const u = new URL(req.url);
    if (u.pathname === "/send" && req.method === "POST") {
      try { await verify((req.headers.get("authorization") || "").replace(/^Bearer\s+/i, "")); } catch { return J({ error: "auth" }, 401); }
      let b; try { b = await req.json(); } catch { return J({ error: "bad" }, 400); }
      const msgs = Array.isArray(b.msgs) ? b.msgs.slice(0, 20) : [];
      const res = await Promise.all(msgs.map(async m => {
        try {
          const ep = new URL(m.endpoint); if (ep.protocol !== "https:" || !HOSTS.test(ep.hostname)) return 400;
          const r = await fetch(ep, { method: "POST", body: unb64u(m.body), headers: { Authorization: String(m.auth || ""), "Content-Encoding": "aes128gcm", "Content-Type": "application/octet-stream", TTL: "900", Urgency: "high" } });
          return r.status;
        } catch { return 500; }
      }));
      return J({ res });
    }
    return J({ ok: true, app: "minya-push" });
  }
};
