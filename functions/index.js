// إشعارات أبو ملك للرحلات: بتوصل للموبايل حتى لو الموقع مقفول
const { onDocumentUpdated, onDocumentCreated } = require('firebase-functions/v2/firestore');
const { setGlobalOptions } = require('firebase-functions/v2');
const admin = require('firebase-admin');
const webpush = require('web-push');

admin.initializeApp();
const db = admin.firestore();
setGlobalOptions({ region: process.env.FN_REGION || 'us-central1', maxInstances: 5, memory: '256MiB' });

let vapidReady = false;
function vapid() {
  if (!vapidReady) { webpush.setVapidDetails('mailto:admin@minyabus.app', process.env.VAPID_PUB, process.env.VAPID_PRIV); vapidReady = true; }
}

// يبعت إشعار لكل أجهزة الحساب، ويشيل الأجهزة اللي بطّلت تستقبل
async function push(uid, payload) {
  if (!uid) return;
  vapid();
  const ref = db.doc('pushSubs/' + uid), s = await ref.get();
  if (!s.exists) return;
  const subs = s.data().subs || [], keep = [];
  for (const sub of subs) {
    try { await webpush.sendNotification(sub, JSON.stringify(payload), { TTL: 900, urgency: 'high' }); keep.push(sub); }
    catch (e) { if (e.statusCode !== 404 && e.statusCode !== 410) keep.push(sub); }
  }
  if (keep.length !== subs.length) await ref.update({ subs: keep });
}
async function pushDriver(driverId, payload) {
  if (!driverId) return;
  const us = await db.collection('users').where('driverId', '==', driverId).get();
  await Promise.all(us.docs.map(d => push(d.id, payload)));
}

const hav = (a, b, c, d) => { const t = x => x * Math.PI / 180, dl = t(c - a), dn = t(d - b), h = Math.sin(dl / 2) ** 2 + Math.cos(t(a)) * Math.cos(t(c)) * Math.sin(dn / 2) ** 2; return 12742 * Math.asin(Math.sqrt(h)); };
let ptsCache = null, ptsAt = 0;
async function points() {
  if (!ptsCache || Date.now() - ptsAt > 5 * 60000) { const q = await db.collection('points').get(); ptsCache = {}; q.docs.forEach(d => ptsCache[d.id] = d.data()); ptsAt = Date.now(); }
  return ptsCache;
}

// 1) العربية بتتحرك: لما تقرب من مكان ركوب أي راكب، نعلّم "وصلت" (وده بيبعت الإشعار تحت)
exports.carNearPickup = onDocumentUpdated('trips/{id}', async ev => {
  const a = ev.data.before.data() || {}, b = ev.data.after.data() || {}, l = b.live;
  if (!l || !l.lat || (a.live && a.live.at === l.at)) return;
  const bs = await db.collection('bookings').where('tripId', '==', ev.params.id).where('status', '==', 'active').get();
  if (bs.empty) return;
  const P = await points();
  await Promise.all(bs.docs.map(async d => {
    const x = d.data(); if (x.arrived || x.boarded) return;
    const pp = x.pickup && x.pickup.lat ? x.pickup : (x.point && P[x.point.id] && P[x.point.id].lat ? P[x.point.id] : null);
    if (pp && hav(pp.lat, pp.lng, l.lat, l.lng) < 0.35) await d.ref.update({ arrived: Date.now() });
  }));
});

// 2) تغييرات الحجز: العربية وصلت / الدفع اتأكد أو اترفض
exports.bookingChanged = onDocumentUpdated('bookings/{id}', async ev => {
  const a = ev.data.before.data() || {}, b = ev.data.after.data() || {}, id = ev.params.id;
  if (!a.arrived && b.arrived && !b.boarded && b.status === 'active')
    await push(b.uid, { title: 'العربية وصلت 🚐', body: 'العربية عند ' + (b.point && b.point.name ? b.point.name : 'مكان ركوبك') + ' دلوقتي. افتح ودوس "ركبت" لما تركب.', tag: 'arr-' + id, url: '/?go=tickets', vib: 1 });
  if (a.payStatus !== b.payStatus && b.payStatus === 'paid' && a.payStatus === 'pending')
    await push(b.uid, { title: 'الدفع اتأكد ✓', body: 'التحويل وصل والإيصال بتاعك جاهز.', tag: 'pay-' + id, url: '/?go=tickets' });
  if (a.payStatus !== b.payStatus && b.payStatus === 'rejected')
    await push(b.uid, { title: 'التحويل موصلش', body: 'افتح الحجز وابعت رقم العملية تاني.', tag: 'pay-' + id, url: '/?go=tickets' });
  if (!a.boarded && b.boarded)
    await pushDriver(b.driverId, { title: 'ركب ✓', body: (b.name || 'راكب') + ' ركب العربية.', tag: 'brd-' + id, url: '/?go=d_home' });
});

// 3) حجز جديد: إشعار للسواق
exports.bookingCreated = onDocumentCreated('bookings/{id}', async ev => {
  const b = ev.data.data() || {};
  await pushDriver(b.driverId, { title: 'حجز جديد 🎫', body: (b.name || 'راكب') + ' حجز ' + (b.whole ? 'العربية كلها' : (b.seats || []).length + ' كرسي') + (b.point && b.point.name ? ' من ' + b.point.name : '') + (b.trip ? ' · ' + b.trip.date + ' ' + b.trip.time : ''), tag: 'new-' + ev.params.id, url: '/?go=d_home' });
});

// 4) الحساب اتفعّل
exports.userChanged = onDocumentUpdated('users/{uid}', async ev => {
  const a = ev.data.before.data() || {}, b = ev.data.after.data() || {};
  if (a.status !== 'approved' && b.status === 'approved')
    await push(ev.params.uid, { title: 'حسابك اتفعّل ✓', body: 'تقدر تحجز كرسيك دلوقتي.', tag: 'acc', url: '/' });
});
