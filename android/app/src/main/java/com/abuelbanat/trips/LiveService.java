package com.abuelbanat.trips;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Build;
import android.os.Bundle;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;

/** خدمة اللايف لوكيشن: بتفضل شغالة والتطبيق في الخلفية أو الشاشة مقفولة، وبتبعت المكان للتطبيق */
public class LiveService extends Service implements LocationListener {
    static LiveService running;
    static Listener listener;
    interface Listener { void onFix(Location l); }
    LocationManager lm;
    PowerManager.WakeLock wl;

    static void start(Context c) {
        Intent i = new Intent(c, LiveService.class);
        if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i); else c.startService(i);
    }
    static void stop(Context c) { c.stopService(new Intent(c, LiveService.class)); }

    @Override public int onStartCommand(Intent intent, int flags, int id) {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26 && nm.getNotificationChannel("live") == null)
            nm.createNotificationChannel(new NotificationChannel("live", "اللايف لوكيشن", NotificationManager.IMPORTANCE_LOW));
        Intent open = new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent pi = PendingIntent.getActivity(this, 77, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(this, "live") : new Notification.Builder(this);
        Notification n = b.setSmallIcon(R.drawable.ic_notification).setColor(0xFFF5B841)
            .setContentTitle("اللايف لوكيشن شغال 📍").setContentText("بنشارك مكان العربية مع الركاب")
            .setOngoing(true).setContentIntent(pi).build();
        if (Build.VERSION.SDK_INT >= 29) startForeground(42, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION);
        else startForeground(42, n);
        if (lm == null) {
            lm = (LocationManager) getSystemService(LOCATION_SERVICE);
            try { lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 4000, 10, this, Looper.getMainLooper()); } catch (Exception e) { }
            try { lm.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 8000, 25, this, Looper.getMainLooper()); } catch (Exception e) { }
            try {
                wl = ((PowerManager) getSystemService(POWER_SERVICE)).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "abuelbanat:live");
                wl.acquire(6 * 60 * 60 * 1000L);
            } catch (Exception e) { }
        }
        running = this;
        return START_STICKY;
    }

    long lastGps = 0;
    @Override public void onLocationChanged(Location l) {
        // لو الـ GPS شغال منعتمدش على تحديد الشبكة الأضعف
        if (LocationManager.GPS_PROVIDER.equals(l.getProvider())) lastGps = System.currentTimeMillis();
        else if (System.currentTimeMillis() - lastGps < 20000) return;
        if (listener != null) listener.onFix(l);
    }
    @Override public void onStatusChanged(String p, int s, Bundle e) { }
    @Override public void onProviderEnabled(String p) { }
    @Override public void onProviderDisabled(String p) { }

    @Override public void onDestroy() {
        try { if (lm != null) lm.removeUpdates(this); } catch (Exception e) { }
        try { if (wl != null && wl.isHeld()) wl.release(); } catch (Exception e) { }
        running = null; super.onDestroy();
    }
    @Override public IBinder onBind(Intent i) { return null; }
}
