package com.abuelbanat.trips;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DownloadManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.widget.Toast;
import androidx.core.content.FileProvider;
import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import org.json.JSONObject;

/** بيشوف لو فيه نسخة جديدة من التطبيق، وينزّلها ويفتح شاشة التحديث على طول */
public class Updater {
    static final String BASE = "https://minya-bus.melbialy10911.workers.dev/";
    static long dlId = -1;

    static void check(Activity a) {
        new Thread(() -> {
            try {
                HttpURLConnection c = (HttpURLConnection) new URL(BASE + "app.json?t=" + System.currentTimeMillis()).openConnection();
                c.setConnectTimeout(8000); c.setReadTimeout(8000);
                if (c.getResponseCode() != 200) return;
                StringBuilder sb = new StringBuilder();
                try (BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream()))) { String l; while ((l = r.readLine()) != null) sb.append(l); }
                JSONObject j = new JSONObject(sb.toString());
                long latest = j.optLong("vc", 0);
                long mine = a.getPackageManager().getPackageInfo(a.getPackageName(), 0).versionCode;
                if (latest > mine) a.runOnUiThread(() -> ask(a, j.optString("note", "")));
            } catch (Exception e) { }
        }).start();
    }

    static void ask(Activity a, String note) {
        if (a.isFinishing()) return;
        new AlertDialog.Builder(a)
            .setTitle("فيه تحديث جديد للتطبيق 🎉")
            .setMessage((note.isEmpty() ? "" : note + "\n\n") + "دوس «حدّث دلوقتي» وهينزل لوحده، وبعدها دوس «تحديث». بياناتك وحسابك مش هيتمسحوا.")
            .setPositiveButton("حدّث دلوقتي", (d, w) -> download(a))
            .setNegativeButton("بعدين", null)
            .show();
    }

    static void download(Activity a) {
        try {
            File dir = new File(a.getExternalFilesDir(null), "upd"); dir.mkdirs();
            File f = new File(dir, "abu-elbanat.apk"); if (f.exists()) f.delete();
            DownloadManager dm = (DownloadManager) a.getSystemService(Context.DOWNLOAD_SERVICE);
            DownloadManager.Request r = new DownloadManager.Request(Uri.parse(BASE + "abu-elbanat.apk?t=" + System.currentTimeMillis()))
                .setTitle("تحديث أبو البنات للرحلات").setDescription("بينزل التحديث…")
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE)
                .setDestinationUri(Uri.fromFile(f));
            dlId = dm.enqueue(r);
            Toast.makeText(a, "التحديث بينزل… استنى ثواني", Toast.LENGTH_LONG).show();
            BroadcastReceiver br = new BroadcastReceiver() {
                @Override public void onReceive(Context c, Intent i) {
                    if (i.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -2) != dlId) return;
                    try { a.unregisterReceiver(this); } catch (Exception e) { }
                    install(a, f);
                }
            };
            IntentFilter fl = new IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE);
            if (Build.VERSION.SDK_INT >= 33) a.registerReceiver(br, fl, Context.RECEIVER_EXPORTED); else a.registerReceiver(br, fl);
        } catch (Exception e) { Toast.makeText(a, "التحديث منزلش، جرّب تاني", Toast.LENGTH_LONG).show(); }
    }

    static File pending;
    static void install(Activity a, File f) {
        if (!f.exists() || f.length() < 100000) { Toast.makeText(a, "التحديث منزلش كامل، جرّب تاني", Toast.LENGTH_LONG).show(); return; }
        if (Build.VERSION.SDK_INT >= 26 && !a.getPackageManager().canRequestPackageInstalls()) {
            pending = f;
            Toast.makeText(a, "فعّل «السماح من المصدر ده» وارجع، والتحديث هيكمل لوحده", Toast.LENGTH_LONG).show();
            a.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + a.getPackageName())));
            return;
        }
        Uri u = FileProvider.getUriForFile(a, a.getPackageName() + ".files", f);
        Intent i = new Intent(Intent.ACTION_VIEW).setDataAndType(u, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
        a.startActivity(i);
    }

    /** لو رجع من شاشة السماح، نكمل التثبيت */
    static void resume(Activity a) {
        if (pending != null && (Build.VERSION.SDK_INT < 26 || a.getPackageManager().canRequestPackageInstalls())) { File f = pending; pending = null; install(a, f); }
    }
}
