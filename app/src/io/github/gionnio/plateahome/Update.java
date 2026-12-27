package io.github.gionnio.plateahome;

import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.net.ConnectivityManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;

/**
 * Platea Home's update of itself, the only thing it uses the internet for. At most once a day, when Home comes to the
 * front, it reads latest.json from the last GitHub release; nothing is downloaded or installed until the person says so
 * in the launcher's settings. The APK must have the size and SHA-256 written there and the key of the one installed.
 */
final class Update {
    static final int IDLE = 0, CHECKING = 1, CURRENT = 2, AVAILABLE = 3, DOWNLOADING = 4, INSTALLING = 5, FAILED = 6,
            /** Built by hand with another key: Android would refuse the public APK. */
            OTHER_KEY = 7;

    interface Listener { void onUpdate(); }

    /** Not final only for the tests. */
    static String base = "https://github.com/Gionnio/platea-home/releases/latest/download/";
    private static final long HOUR = 60 * 60 * 1000L, DAY = 24 * HOUR;
    private static final int MANIFEST_MAX = 16 * 1024, APK_MAX = 8 * 1024 * 1024;

    static final class Release {
        int code;
        long size;
        String name, file, sha256, cert;

        static Release read(String json) throws Exception {
            JSONObject o = new JSONObject(json);
            Release r = new Release();
            r.code = o.getInt("versionCode");
            r.name = o.getString("versionName");
            r.file = o.getString("file");
            r.sha256 = o.getString("sha256").toLowerCase(java.util.Locale.ROOT);
            r.size = o.getLong("size");
            r.cert = o.getString("cert").toLowerCase(java.util.Locale.ROOT);
            if (!r.file.matches("[A-Za-z0-9._-]+\\.apk") || r.size <= 0 || r.size > APK_MAX) throw new IOException("latest.json");
            return r;
        }
    }

    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static int state = IDLE, percent;
    private static Release release;
    private static Listener listener;

    private Update() {}

    static int state() { return state; }
    static int percent() { return percent; }

    /** The version waiting to be installed, or null. Kept between starts, so that Home can say it without asking again. */
    static String waiting(Context c) {
        SharedPreferences p = prefs(c);
        return p.getInt("code", 0) > installed(c) ? p.getString("name", "") : null;
    }

    static boolean automatic(Context c) { return prefs(c).getBoolean("automatic", true); }

    static void setAutomatic(Context c, boolean on) { prefs(c).edit().putBoolean("automatic", on).apply(); }

    /** Who shows the progress now; null when it goes away. */
    static void listen(Listener l) { listener = l; }

    private static SharedPreferences prefs(Context c) { return c.getSharedPreferences("update", Context.MODE_PRIVATE); }

    private static int installed(Context c) {
        try { return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionCode; }
        catch (PackageManager.NameNotFoundException e) { return Integer.MAX_VALUE; }
    }

    private static boolean busy() { return state == CHECKING || state == DOWNLOADING || state == INSTALLING; }

    private static void set(int s) {
        if (Looper.myLooper() != Looper.getMainLooper()) { MAIN.post(() -> set(s)); return; }
        state = s;
        if (listener != null) listener.onUpdate();
    }

    /** The daily look, from Home. It waits for a connection (at power-on Home comes first); a failure stays quiet for an hour. */
    static void daily(Context c, Runnable found) {
        long now = System.currentTimeMillis(), last = prefs(c).getLong("checked", 0);
        if (!automatic(c) || busy() || now >= last && now - last < DAY) return;
        ConnectivityManager net = c.getSystemService(ConnectivityManager.class);
        if (net == null || net.getActiveNetwork() == null) return;
        check(c, false, found);
    }

    static void check(Context context, boolean asked, Runnable found) {
        if (busy()) return;
        Context c = context.getApplicationContext();
        prefs(c).edit().putLong("checked", System.currentTimeMillis()).apply();
        set(CHECKING);
        new Thread(() -> {
            int next;
            try {
                Release r = Release.read(new String(fetch(base + "latest.json", MANIFEST_MAX), "UTF-8"));
                boolean newer = r.code > installed(c), same = r.cert.equals(certificate(c));
                release = newer && same ? r : null;
                prefs(c).edit().putInt("code", release == null ? 0 : r.code).putString("name", r.name).apply();
                next = !newer ? CURRENT : same ? AVAILABLE : OTHER_KEY;
            } catch (Exception e) {
                next = asked ? FAILED : IDLE;
                prefs(c).edit().putLong("checked", System.currentTimeMillis() - DAY + HOUR).apply();
            }
            set(next);
            if (next == AVAILABLE && found != null) MAIN.post(found);
        }, "update").start();
    }

    /** Downloads the version found and hands it to Android, which asks to confirm the first time. */
    static void install(Context context) {
        if (busy()) return;
        Context c = context.getApplicationContext();
        percent = 0;
        set(DOWNLOADING);
        new Thread(() -> {
            File apk = new File(c.getCacheDir(), "update.apk");
            try {
                // After a restart only the version's name is known: read the rest again, it may even be newer.
                Release r = release != null ? release : Release.read(new String(fetch(base + "latest.json", MANIFEST_MAX), "UTF-8"));
                if (r.code <= installed(c)) { set(CURRENT); return; }
                if (!r.cert.equals(certificate(c))) { set(OTHER_KEY); return; }
                download(r, apk);
                set(INSTALLING);
                commit(c, apk);
            } catch (Exception e) {
                set(FAILED);
            } finally {
                apk.delete();
            }
        }, "update").start();
    }

    private static HttpURLConnection open(String url) throws IOException {
        HttpURLConnection h = (HttpURLConnection) new URL(url).openConnection();
        h.setConnectTimeout(10_000);
        h.setReadTimeout(15_000);
        // GitHub sees a request like any other: no version, no model of the TV.
        h.setRequestProperty("User-Agent", "PlateaHome");
        if (h.getResponseCode() != 200) { h.disconnect(); throw new IOException("HTTP " + h.getResponseCode()); }
        return h;
    }

    private static byte[] fetch(String url, int max) throws IOException {
        HttpURLConnection h = open(url);
        try (InputStream in = h.getInputStream()) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            for (int n; (n = in.read(buf)) > 0; ) {
                out.write(buf, 0, n);
                if (out.size() > max) throw new IOException("too long");
            }
            return out.toByteArray();
        } finally { h.disconnect(); }
    }

    private static void download(Release r, File to) throws Exception {
        MessageDigest sha = MessageDigest.getInstance("SHA-256");
        long done = 0;
        HttpURLConnection h = open(base + r.file);
        try (InputStream in = h.getInputStream(); OutputStream out = new FileOutputStream(to)) {
            byte[] buf = new byte[16384];
            for (int n; (n = in.read(buf)) > 0; ) {
                done += n;
                if (done > r.size) break;
                out.write(buf, 0, n);
                sha.update(buf, 0, n);
                int now = (int) (done * 100 / r.size);
                if (now / 10 != percent / 10) { percent = now; set(DOWNLOADING); }
            }
        } finally { h.disconnect(); }
        if (done != r.size || !hex(sha.digest()).equals(r.sha256)) throw new IOException("damaged");
    }

    private static void commit(Context c, File apk) throws IOException {
        PackageInstaller installer = c.getPackageManager().getPackageInstaller();
        PackageInstaller.SessionParams p = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        p.setAppPackageName(c.getPackageName());
        p.setSize(apk.length());
        if (Build.VERSION.SDK_INT >= 31) p.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED);
        int id = installer.createSession(p);
        try (PackageInstaller.Session s = installer.openSession(id)) {
            try (InputStream in = new FileInputStream(apk); OutputStream out = s.openWrite("platea-home.apk", 0, apk.length())) {
                byte[] buf = new byte[16384];
                for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
                s.fsync(out);
            }
            int flags = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0);
            s.commit(PendingIntent.getBroadcast(c, id, new Intent(c, Result.class), flags).getIntentSender());
        }
    }

    /** What the installer says. When it succeeds there is nothing to do: Android restarts Home by itself. */
    public static final class Result extends BroadcastReceiver {
        @Override public void onReceive(Context c, Intent i) {
            int status = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
            if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
                Intent ask = i.getParcelableExtra(Intent.EXTRA_INTENT);
                // Until the answer comes, the row can be pressed again: Back from that screen says nothing.
                set(AVAILABLE);
                if (ask == null) { set(FAILED); return; }
                try { c.startActivity(ask.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (RuntimeException e) { set(FAILED); }
            } else if (status == PackageInstaller.STATUS_FAILURE_ABORTED) set(AVAILABLE);
            else if (status != PackageInstaller.STATUS_SUCCESS) set(FAILED);
        }
    }

    /** SHA-256 of the certificate this copy is signed with. */
    @SuppressWarnings("deprecation")
    private static String certificate(Context c) throws Exception {
        PackageManager pm = c.getPackageManager();
        Signature[] s;
        if (Build.VERSION.SDK_INT >= 28) {
            PackageInfo i = pm.getPackageInfo(c.getPackageName(), PackageManager.GET_SIGNING_CERTIFICATES);
            s = i.signingInfo == null ? null : i.signingInfo.getApkContentsSigners();
        } else s = pm.getPackageInfo(c.getPackageName(), PackageManager.GET_SIGNATURES).signatures;
        if (s == null || s.length == 0) return "";
        return hex(MessageDigest.getInstance("SHA-256").digest(s[0].toByteArray()));
    }

    private static String hex(byte[] b) {
        StringBuilder out = new StringBuilder();
        for (byte x : b) out.append(String.format("%02x", x));
        return out.toString();
    }
}
