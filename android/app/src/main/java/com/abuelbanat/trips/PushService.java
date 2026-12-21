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
        show(this, title == null ? "أبو البنات للرحلات" : title, body == null ? "" : body, d.get("url"), tag == null ? (int) (System.currentTimeMillis() & 0xffffff) : tag.hashCode(), chanFor(tag));
    }

    /** نوع الإشعار بيحدد النغمة: الحجز الجديد، التحويلات، وباقي الإشعارات */
    static String chanFor(String tag) {
        if (tag == null) return "trips";
        if (tag.startsWith("new-")) return "book";
        if (tag.startsWith("pay-") || tag.startsWith("rp-")) return "pay";
        return "trips";
    }
    static void channels(Context c) {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        String[][] list = {{"trips", "الرحلات والتنبيهات"}, {"book", "حجز جديد"}, {"pay", "التحويلات (محفظة وإنستاباي)"}};
        for (String[] x : list) if (nm.getNotificationChannel(x[0]) == null) {
            NotificationChannel ch = new NotificationChannel(x[0], x[1], NotificationManager.IMPORTANCE_HIGH);
            ch.enableVibration(true); nm.createNotificationChannel(ch);
        }
    }
    static void show(Context c, String title, String body, String url, int id) { show(c, title, body, url, id, "trips"); }
    static void show(Context c, String title, String body, String url, int id, String chan) {
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        channels(c);
        Intent i = new Intent(c, MainActivity.class);
        if (url != null && url.startsWith("/")) i.putExtra("url", url);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent pi = PendingIntent.getActivity(c, id, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder n = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(c, chan) : new Notification.Builder(c);
        n.setSmallIcon(R.drawable.ic_notification).setColor(0xFFF5B841).setContentTitle(title).setContentText(body)
         .setStyle(new Notification.BigTextStyle().bigText(body)).setAutoCancel(true).setContentIntent(pi);
        if (Build.VERSION.SDK_INT < 26) n.setPriority(Notification.PRIORITY_HIGH).setDefaults(Notification.DEFAULT_ALL);
        try { nm.notify(id, n.build()); } catch (Exception e) { }
    }
}
