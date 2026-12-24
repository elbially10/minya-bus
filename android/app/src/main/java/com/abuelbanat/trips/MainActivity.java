package com.abuelbanat.trips;

import android.Manifest;
import android.app.Activity;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.webkit.*;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.view.Gravity;

/** تطبيق أبو البنات للرحلات: بيعرض التطبيق جوه شاشة خاصة بيه من غير أي متصفح */
public class MainActivity extends Activity {
    static final String HOST = "menyet-elnasr.web.app";
    static final String HOME = "https://" + HOST + "/?src=apk";
    static final String CH = "trips";
    WebView web;
    View offline;
    ValueCallback<Uri[]> fileCb;
    GeolocationPermissions.Callback geoCb; String geoOrigin;
    int nid = 1;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel c = new NotificationChannel(CH, "الرحلات والحجوزات", NotificationManager.IMPORTANCE_HIGH);
            c.enableVibration(true);
            getSystemService(NotificationManager.class).createNotificationChannel(c);
        }
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xFF071B21);
        web = new WebView(this);
        web.setBackgroundColor(0xFF071B21);
        root.addView(web);
        TextView t = new TextView(this);
        t.setText("مفيش إنترنت 📶\nاتأكد إن النت شغال واضغط هنا عشان تحاول تاني");
        t.setTextColor(Color.WHITE); t.setTextSize(18); t.setGravity(Gravity.CENTER);
        t.setBackgroundColor(0xFF071B21); t.setVisibility(View.GONE);
        t.setOnClickListener(v -> { v.setVisibility(View.GONE); web.reload(); });
        offline = t; root.addView(t);
        setContentView(root);

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setGeolocationEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(true);
        s.setSupportZoom(false);
        s.setUserAgentString(s.getUserAgentString() + " AbuElbanatApp/1");
        CookieManager.getInstance().setAcceptCookie(true);
        CookieManager.getInstance().setAcceptThirdPartyCookies(web, true);
        web.addJavascriptInterface(new Bridge(), "AndroidApp");

        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                Uri u = r.getUrl();
                String sc = u.getScheme() == null ? "" : u.getScheme();
                boolean ours = ("https".equals(sc) || "http".equals(sc)) && u.getHost() != null
                        && (u.getHost().equals(HOST) || u.getHost().endsWith(".firebaseapp.com") || u.getHost().endsWith(".googleapis.com"));
                if (ours || !r.isForMainFrame()) return false;
                openOutside(u); return true;
            }
            @Override public void onReceivedError(WebView v, WebResourceRequest r, WebResourceError e) {
                if (r.isForMainFrame()) offline.setVisibility(View.VISIBLE);
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams p) {
                if (fileCb != null) fileCb.onReceiveValue(null);
                fileCb = cb;
                try { startActivityForResult(p.createIntent(), 7); } catch (Exception e) { fileCb = null; return false; }
                return true;
            }
            @Override public void onPermissionRequest(PermissionRequest pr) {
                runOnUiThread(() -> {
                    boolean cam = false; for (String r : pr.getResources()) if (PermissionRequest.RESOURCE_VIDEO_CAPTURE.equals(r)) cam = true;
                    if (!cam) { pr.deny(); return; }
                    if (Build.VERSION.SDK_INT >= 23 && checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
                        camReq = pr; requestPermissions(new String[]{Manifest.permission.CAMERA}, 11);
                    } else pr.grant(new String[]{PermissionRequest.RESOURCE_VIDEO_CAPTURE});
                });
            }
            @Override public void onGeolocationPermissionsShowPrompt(String origin, GeolocationPermissions.Callback cb) {
                if (Build.VERSION.SDK_INT >= 23 && checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
                    geoCb = cb; geoOrigin = origin;
                    requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION}, 8);
                } else cb.invoke(origin, true, true);
            }
        });
        web.setDownloadListener((url, ua, cd, mime, len) -> { if (url.startsWith("http")) openOutside(Uri.parse(url)); });

        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 9);

        // رقم الجهاز عند خدمة إشعارات جوجل: بنبعته للموقع عشان يتحفظ في حساب الشخص
        try {
            com.google.firebase.messaging.FirebaseMessaging.getInstance().getToken().addOnCompleteListener(task -> {
                if (task.isSuccessful() && task.getResult() != null) { PushService.save(this, task.getResult()); tellWeb(); }
            });
        } catch (Exception e) { }

        takeShare(getIntent());
        if (b != null) web.restoreState(b); else web.loadUrl(startUrl(getIntent()));
        PushService.channels(this);
        Updater.check(this);
    }

    boolean pendingLive = false;
    void startLiveNow() {
        LiveService.listener = l -> runOnUiThread(() -> web.evaluateJavascript("window.onNativeFix&&onNativeFix(" + l.getLatitude() + "," + l.getLongitude() + "," + (l.hasSpeed() ? l.getSpeed() : "null") + "," + (l.hasBearing() ? l.getBearing() : "null") + ")", null));
        LiveService.start(this);
    }

    void tellWeb() { runOnUiThread(() -> web.evaluateJavascript("window.onFcmToken&&onFcmToken()", null)); }

    /** صورة أو كلام اتشارك للتطبيق (إيصال إنستاباي أو المحفظة) */
    String sharedImg = "", sharedText = "";
    boolean takeShare(Intent i) {
        if (i == null || !Intent.ACTION_SEND.equals(i.getAction())) return false;
        String t = i.getStringExtra(Intent.EXTRA_TEXT), sub = i.getStringExtra(Intent.EXTRA_SUBJECT);
        sharedText = ((sub == null ? "" : sub + " ") + (t == null ? "" : t)).trim();
        sharedImg = "";
        Uri u = i.getParcelableExtra(Intent.EXTRA_STREAM);
        if (u != null) {
            try {
                android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options();
                o.inJustDecodeBounds = true;
                try (java.io.InputStream in = getContentResolver().openInputStream(u)) { android.graphics.BitmapFactory.decodeStream(in, null, o); }
                int s = 1; while (Math.max(o.outWidth, o.outHeight) / s > 2000) s *= 2;
                o = new android.graphics.BitmapFactory.Options(); o.inSampleSize = s;
                android.graphics.Bitmap bm;
                try (java.io.InputStream in = getContentResolver().openInputStream(u)) { bm = android.graphics.BitmapFactory.decodeStream(in, null, o); }
                if (bm != null) {
                    java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
                    bm.compress(android.graphics.Bitmap.CompressFormat.JPEG, 88, bo);
                    sharedImg = "data:image/jpeg;base64," + android.util.Base64.encodeToString(bo.toByteArray(), android.util.Base64.NO_WRAP);
                }
            } catch (Exception e) { }
        }
        if (sharedImg.isEmpty() && sharedText.isEmpty()) return false;
        if (web != null) runOnUiThread(() -> web.evaluateJavascript("window.onSharedImage&&onSharedImage()", null));
        return true;
    }

    String startUrl(Intent i) {
        Uri d = i == null ? null : i.getData();
        if (d != null && HOST.equals(d.getHost())) return d.toString();
        String go = i == null ? null : i.getStringExtra("url");
        if (go != null && go.startsWith("/")) return "https://" + HOST + go;
        return HOME;
    }

    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        if (takeShare(i)) return;
        if ((i.getData() != null) || i.getStringExtra("url") != null) web.loadUrl(startUrl(i));
    }

    void openOutside(Uri u) {
        try {
            Intent i;
            if ("intent".equals(u.getScheme())) i = Intent.parseUri(u.toString(), Intent.URI_INTENT_SCHEME);
            else i = new Intent(Intent.ACTION_VIEW, u);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        } catch (Exception e) { /* مفيش تطبيق يفتحه */ }
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        if (req == 7 && fileCb != null) {
            fileCb.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(res, data));
            fileCb = null;
        } else super.onActivityResult(req, res, data);
    }

    PermissionRequest camReq;
    @Override public void onRequestPermissionsResult(int req, String[] p, int[] r) {
        if (req == 11 && camReq != null) {
            if (r.length > 0 && r[0] == PackageManager.PERMISSION_GRANTED) camReq.grant(new String[]{PermissionRequest.RESOURCE_VIDEO_CAPTURE}); else camReq.deny();
            camReq = null; return;
        }
        if (req == 10) {
            boolean ok = r.length > 0 && r[0] == PackageManager.PERMISSION_GRANTED;
            if (ok && pendingLive) startLiveNow();
            else web.evaluateJavascript("window.onNativeLiveDenied&&onNativeLiveDenied()", null);
            pendingLive = false; return;
        }
        if (req == 8 && geoCb != null) {
            boolean ok = r.length > 0 && r[0] == PackageManager.PERMISSION_GRANTED;
            geoCb.invoke(geoOrigin, ok, ok); geoCb = null;
        }
    }

    @Override public void onBackPressed() {
        if (web.canGoBack()) web.goBack(); else moveTaskToBack(true);
    }

    @Override protected void onDestroy() { LiveService.listener = null; LiveService.stop(this); super.onDestroy(); }

    @Override protected void onSaveInstanceState(Bundle o) { super.onSaveInstanceState(o); web.saveState(o); }
    @Override protected void onResume() { super.onResume(); web.onResume(); Updater.resume(this); }
    @Override protected void onPause() { if (LiveService.running == null) web.onPause(); CookieManager.getInstance().flush(); super.onPause(); }

    /** حاجات الموقع بيطلبها من التطبيق */
    class Bridge {
        @JavascriptInterface public boolean isApp() { return true; }
        @JavascriptInterface public boolean canNotify() {
            return Build.VERSION.SDK_INT < 33 || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
        }
        @JavascriptInterface public void askNotify() {
            if (Build.VERSION.SDK_INT >= 33) runOnUiThread(() -> requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 9));
        }
        @JavascriptInterface public void notify(String title, String body, String url) { PushService.show(MainActivity.this, title, body, url, nid++); }
        /** تشغيل/إيقاف اللايف لوكيشن في الخلفية */
        @JavascriptInterface public boolean canLiveBg() { return true; }
        @JavascriptInterface public void startLive() {
            runOnUiThread(() -> {
                if (Build.VERSION.SDK_INT >= 23 && checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
                    pendingLive = true;
                    requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION}, 10);
                    return;
                }
                startLiveNow();
            });
        }
        @JavascriptInterface public void stopLive() { runOnUiThread(() -> { LiveService.listener = null; LiveService.stop(MainActivity.this); }); }
        /** يفتح إعدادات النغمة لنوع الإشعار ده (من نغمات الموبايل أو أي أغنية) */
        @JavascriptInterface public void openTone(String ch) {
            runOnUiThread(() -> {
                PushService.channels(MainActivity.this);
                try {
                    Intent i = Build.VERSION.SDK_INT >= 26
                        ? new Intent(android.provider.Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, getPackageName()).putExtra(android.provider.Settings.EXTRA_CHANNEL_ID, ch)
                        : new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()));
                    startActivity(i);
                } catch (Exception e) { }
            });
        }
        @JavascriptInterface public String getShared() { String x = sharedImg; sharedImg = ""; return x; }
        @JavascriptInterface public String getSharedText() { String x = sharedText; sharedText = ""; return x; }
        @JavascriptInterface public String getFcmToken() { return PushService.token(MainActivity.this); }
        @JavascriptInterface public void openExternal(String url) { runOnUiThread(() -> openOutside(Uri.parse(url))); }
        /** البطارية: لو الموبايل مسموحله يوقف التطبيق، الإشعارات ممكن متوصلش والتطبيق مقفول */
        @JavascriptInterface public boolean batteryOk() {
            if (Build.VERSION.SDK_INT < 23) return true;
            try { return ((android.os.PowerManager) getSystemService(POWER_SERVICE)).isIgnoringBatteryOptimizations(getPackageName()); } catch (Exception e) { return true; }
        }
        @JavascriptInterface public void askBattery() {
            runOnUiThread(() -> {
                if (Build.VERSION.SDK_INT < 23) return;
                try { startActivity(new Intent(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + getPackageName()))); }
                catch (Exception e) { try { startActivity(new Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)); } catch (Exception x) { appInfo(); } }
            });
        }
        /** التشغيل التلقائي (تكنو وإنفينكس وشاومي وأوبو وفيفو وهواوي)، ولو مفيش: صفحة معلومات التطبيق */
        @JavascriptInterface public String openAutostart() {
            String[][] L = {
                {"com.transsion.phonemaster", "com.cyin.himgr.autostart.AutoStartActivity"},
                {"com.transsion.phonemaster", "com.cyin.himgr.applicationmanager.view.activities.AutoStartActivity"},
                {"com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"},
                {"com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"},
                {"com.coloros.safecenter", "com.coloros.safecenter.startupapp.StartupAppListActivity"},
                {"com.oplus.safecenter", "com.oplus.safecenter.startupapp.view.StartupAppListActivity"},
                {"com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"},
                {"com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.BgStartUpManager"},
                {"com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"},
                {"com.samsung.android.lool", "com.samsung.android.sm.battery.ui.BatteryActivity"}};
            for (String[] c : L) {
                try {
                    Intent i = new Intent().setComponent(new android.content.ComponentName(c[0], c[1])).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    if (getPackageManager().resolveActivity(i, 0) == null) continue;
                    startActivity(i); return c[0];
                } catch (Exception e) { }
            }
            runOnUiThread(MainActivity.this::appInfo); return "info";
        }
        @JavascriptInterface public String maker() { return String.valueOf(Build.MANUFACTURER); }
    }

    void appInfo() {
        try { startActivity(new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()))); } catch (Exception e) { }
    }
}
