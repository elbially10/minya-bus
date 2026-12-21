package com.abuelbanat.trips;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;
import java.util.Map;

/** بيستقبل الإشعارات من جوجل حتى والتطبيق مقفول */
public class PushService extends FirebaseMessagingService {
    static void save(Context c, String t) { c.getSharedPreferences("push", 0).edit().putString("fcm", t).apply(); }
    static String token(Context c) { return c.getSharedPreferences("push", 0).getString("fcm", ""); }

    @Override public void onNewToken(String t) { save(this, t); }

    @Override public void onMessageReceived(RemoteMessage m) {
        Map<String, String> d = m.getData();
        String title = d.get("title"), body = d.get("body");
        if (m.getNotification() != null) {
            if (title == null) title = m.getNotification().getTitle();
            if (body == null) body = m.getNotification().getBody();
        }
        String tag = d.get("tag");
        show(this, title == null ? "أبو البنات للرحلات" : title, body == null ? "" : body, d.get("url"), tag == null ? (int) (System.currentTimeMillis() & 0xffffff) : tag.hashCode());
    }

    static void show(Context c, String title, String body, String url, int id) {
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26 && nm.getNotificationChannel("trips") == null) {
            NotificationChannel ch = new NotificationChannel("trips", "الرحلات والحجوزات", NotificationManager.IMPORTANCE_HIGH);
            ch.enableVibration(true); nm.createNotificationChannel(ch);
        }
        Intent i = new Intent(c, MainActivity.class);
        if (url != null && url.startsWith("/")) i.putExtra("url", url);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent pi = PendingIntent.getActivity(c, id, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder n = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(c, "trips") : new Notification.Builder(c);
        n.setSmallIcon(R.drawable.ic_notification).setColor(0xFFF5B841).setContentTitle(title).setContentText(body)
         .setStyle(new Notification.BigTextStyle().bigText(body)).setAutoCancel(true).setContentIntent(pi);
        if (Build.VERSION.SDK_INT < 26) n.setPriority(Notification.PRIORITY_HIGH).setDefaults(Notification.DEFAULT_ALL);
        try { nm.notify(id, n.build()); } catch (Exception e) { }
    }
}
