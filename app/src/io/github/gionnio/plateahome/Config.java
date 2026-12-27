package io.github.gionnio.plateahome;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * La configurazione della TV, messa nell'APK alla build (assets/config.json, dal config del progetto).
 * Le scelte fatte sulla TV (ordine del dock, app nascoste) stanno in Store e vincono su questa.
 */
final class Config {
    final List<String> dock = new ArrayList<>();
    final Set<String> hidden = new HashSet<>();
    String liveTv = "";
    /** What to open for live TV when starting its app would bring back the last HDMI input instead of the channels. */
    String liveTvLink = "";
    String palette = "Grafite";
    String siparioPalette = "Nero";
    /** One of Palette.COLORS; without it the colour comes from "palette". */
    String color = "";
    List<Scenes.Scene> scenes = new ArrayList<>();
    /** Remote buttons for KeyService: key code → "quick", "settings", "home", "apps", "scenes", "sipario", "hdmi:3", a package or a link. */
    final Map<Integer, String> keys = new HashMap<>();
    /** KeyService stops filtering keys for a moment after a volume change, so a held Volume repeats (see there). */
    boolean volumePausesKeys;
    /** Apps in front of which KeyService filters keys; null = always. Elsewhere the app in front gets them (KeyActivity). */
    Set<String> keysFilterIn;
    /**
     * Screens of the stock launcher that KeyService swaps for ours, "package/class" → a target as in "keys". For TVs
     * where the stock launcher stays on behind Platea Home, so that every button and a held Volume work as from the factory.
     */
    final Map<String, String> redirects = new HashMap<>();
    /** pacchetto → {categoria, riga} per il top shelf. */
    final Map<String, String[]> lines = new HashMap<>();

    private static Config cached;

    static synchronized Config get(Context context) {
        if (cached == null) cached = load(context);
        return cached;
    }

    private static Config load(Context context) {
        Config c = new Config();
        c.defaults(context);
        try {
            JSONObject o = new JSONObject(text(context));
            JSONArray d = o.optJSONArray("dock");
            if (d != null) { c.dock.clear(); for (int i = 0; i < d.length(); i++) c.dock.add(d.getString(i)); }
            JSONArray h = o.optJSONArray("hidden");
            if (h != null) for (int i = 0; i < h.length(); i++) c.hidden.add(h.getString(i));
            c.liveTv = o.optString("live_tv", c.liveTv);
            c.liveTvLink = o.optString("live_tv_link", c.liveTvLink);
            c.palette = o.optString("palette", c.palette);
            c.siparioPalette = o.optString("sipario_palette", c.siparioPalette);
            c.color = o.optString("color", c.color);
            c.scenes = Scenes.read(o.optJSONArray("scenes"));
            c.volumePausesKeys = o.optBoolean("volume_pauses_keys", false);
            JSONArray f = o.optJSONArray("keys_filter_in");
            if (f != null) {
                c.keysFilterIn = new HashSet<>();
                for (int i = 0; i < f.length(); i++) c.keysFilterIn.add(f.getString(i));
            }
            JSONObject r = o.optJSONObject("redirects");
            JSONArray rn = r == null ? null : r.names();
            for (int i = 0; rn != null && i < rn.length(); i++) {
                String target = r.optString(rn.getString(i), "").trim();
                if (!target.isEmpty()) c.redirects.put(rn.getString(i).trim(), target);
            }
            if (!c.redirects.isEmpty() && c.keysFilterIn == null && o.optJSONObject("keys") == null) c.keysFilterIn = new HashSet<>();
            JSONObject k = o.optJSONObject("keys");
            JSONArray kn = k == null ? null : k.names();
            for (int i = 0; kn != null && i < kn.length(); i++) {
                String name = kn.getString(i);
                int code;
                try { code = Integer.parseInt(name.trim()); }
                catch (NumberFormatException e) { code = android.view.KeyEvent.keyCodeFromString(name.trim()); }
                String target = k.optString(name, "").trim();
                if (code > 0 && !target.isEmpty()) c.keys.put(code, target);
            }
            JSONObject l = o.optJSONObject("lines");
            if (l != null) {
                JSONArray names = l.names();
                for (int i = 0; names != null && i < names.length(); i++) {
                    JSONArray v = l.getJSONArray(names.getString(i));
                    c.lines.put(names.getString(i), new String[]{v.getString(0), v.optString(1, "")});
                }
            }
        } catch (Exception ignored) {
            // Nessun config o config non valido: restano i valori di serie.
        }
        if ("Amazon".equalsIgnoreCase(android.os.Build.MANUFACTURER)) {
            // Fire OS lists system screens as launchable apps: keep them off Home (they stay on the Apps page).
            for (String p : FIRE_OS_HIDDEN) c.hidden.add(p);
        }
        return c;
    }

    /**
     * The config in this APK. A TV's own is also kept in the app's files: the public APK, which carries the default one,
     * reads it from there, so an update from GitHub changes neither the dock nor the remote's buttons.
     */
    private static String text(Context context) throws java.io.IOException {
        String packed = read(context.getAssets().open("config.json"));
        boolean standard = Arrays.asList(context.getAssets().list("")).contains("default");
        File kept = new File(context.getFilesDir(), "config.json");
        String own = kept.exists() ? read(new FileInputStream(kept)) : null;
        if (standard) return own != null ? own : packed;
        if (!packed.equals(own)) {
            File part = new File(context.getFilesDir(), "config.part");
            try (FileOutputStream out = new FileOutputStream(part)) { out.write(packed.getBytes("UTF-8")); }
            part.renameTo(kept);
        }
        return packed;
    }

    private static String read(InputStream from) throws java.io.IOException {
        try (InputStream in = from) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
            return out.toString("UTF-8");
        }
    }

    /** Fire OS: Amazon's own Home, profiles, screen savers and settings screens that show up as apps. */
    static final String[] FIRE_OS_HIDDEN = {
            "com.amazon.tv.launcher", "com.amazon.ftv.profilepicker", "com.amazon.tv.earlyaccess",
            "com.amazon.tv.ftvambient", "com.amazon.ftv.screensaver", "com.amazon.ssm",
            "com.amazon.smarthomemapviewapp", "com.amazon.whasettings", "com.amazon.audiohome",
            "com.amazon.firetv.troubleshooting", "tv.dumbtv.home"
    };

    private void defaults(Context context) {
        // More than 6 on purpose: apps that are not installed are skipped, so the same list fits Google TV and Fire TV.
        for (String p : new String[]{"com.google.android.youtube.tv", "com.amazon.firetv.youtube", "com.netflix.ninja",
                "com.amazon.amazonvideo.livingroom", "com.amazon.firebat", "com.disney.disneyplus",
                "com.android.vending", "com.amazon.venezia", "com.android.tv.settings"}) dock.add(p);
        // Categoria e riga di serie per le app note, nella lingua della TV (res/values*/strings.xml).
        for (String item : context.getResources().getStringArray(R.array.default_lines)) {
            String[] f = item.split("\\|", 3);
            if (f.length == 3) lines.put(f[0], new String[]{f[1], f[2]});
        }
    }
}
