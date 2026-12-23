// Service worker: الصفحة بتتجاب من السيرفر الأول (علشان التعديلات تظهر على طول)،
// ولو مفيش نت بيفتح آخر نسخة محفوظة.
const C='mb-v6';
self.addEventListener('install',e=>{e.waitUntil(caches.open(C).then(c=>c.addAll(['/','/img/am3-192.png'])).catch(()=>{}));self.skipWaiting()});
self.addEventListener('activate',e=>{e.waitUntil(caches.keys().then(k=>Promise.all(k.filter(x=>x!==C&&x!=='mb-lib').map(x=>caches.delete(x)))).then(()=>self.clients.claim()))});
self.addEventListener('fetch',e=>{const r=e.request,u=new URL(r.url);
  // مشاركة إيصال التحويل من إنستاباي أو المحفظة: بنحفظ الصورة والكلام ونفتح التطبيق
  if(r.method==='POST'&&u.origin===location.origin&&u.pathname==='/share-target'){
    e.respondWith((async()=>{try{const f=await r.formData(),img=f.get('img'),c=await caches.open('mb-share');
      if(img&&img.size)await c.put('/shared-img',new Response(img,{headers:{'content-type':img.type||'image/jpeg'}}));
      const t=[f.get('title'),f.get('text')].filter(Boolean).join(' ');if(t)await c.put('/shared-text',new Response(t));}catch(x){}
      return Response.redirect('/?shared=1',303)})());return}
  if(r.method!=='GET')return;
  // مكتبات ثابتة من بره (Firebase والخريطة والخطوط): من الموبايل على طول بدل ما تتحمّل كل مرة
  if(u.origin!==location.origin){if(/^(www\.gstatic\.com|cdnjs\.cloudflare\.com|fonts\.gstatic\.com|fonts\.googleapis\.com)$/.test(u.hostname)&&!u.pathname.includes('/recaptcha'))
      e.respondWith(caches.open('mb-lib').then(c=>c.match(r).then(m=>m||fetch(r).then(res=>{if(res.ok||res.type==='opaque')c.put(r,res.clone());return res}))));return}
  if(r.mode==='navigate'||u.pathname==='/'||u.pathname.endsWith('.html')){
    // لو النت بطيء (أكتر من 4 ثواني) نفتح النسخة المحفوظة على طول، والجديدة بتتحفظ للمرة الجاية
    const net=fetch(r).then(res=>{if(res.ok){const cp=res.clone();caches.open(C).then(c=>c.put('/',cp))}return res});
    e.respondWith(caches.match('/').then(old=>!old?net:Promise.race([net.catch(()=>old),new Promise(k=>setTimeout(()=>k(old),4000))])));return}
  e.respondWith(caches.match(r).then(m=>m||fetch(r).then(res=>{const cp=res.clone();caches.open(C).then(c=>c.put(r,cp));return res})))});

// الإشعارات: بتظهر حتى لو الموقع مقفول
self.addEventListener('push',e=>{let d={};try{d=e.data.json()}catch(x){d={title:'أبو ملك للرحلات',body:e.data?e.data.text():''}}
  e.waitUntil(self.registration.showNotification(d.title||'أبو ملك للرحلات',{body:d.body||'',tag:d.tag,renotify:!!d.tag,icon:'/img/am3-192.png',badge:'/img/am3-192.png',dir:'rtl',lang:'ar',vibrate:d.vib?[300,120,300,120,500]:[200],requireInteraction:!!d.vib,data:{url:d.url||'/'}}))});
self.addEventListener('notificationclick',e=>{e.notification.close();const u=new URL(e.notification.data&&e.notification.data.url||'/',location.origin).href;
  e.waitUntil(clients.matchAll({type:'window',includeUncontrolled:true}).then(l=>{for(const c of l){if(c.url.startsWith(location.origin)){c.navigate(u).catch(()=>{});return c.focus()}}return clients.openWindow(u)}))});
