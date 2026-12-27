package io.github.gionnio.plateahome;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Le scelte fatte sulla TV: ordine del dock e app nascoste. Senza scelte valgono quelle del config. */
final class Store {
    private Store() {}

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("platea_home", Context.MODE_PRIVATE);
    }

    static List<String> dock(Context c) {
        String saved = prefs(c).getString("dock", null);
        if (saved == null) return new ArrayList<>(Config.get(c).dock);
        List<String> out = new ArrayList<>();
        for (String p : saved.split(",")) if (!p.isEmpty()) out.add(p);
        return out;
    }

    static void setDock(Context c, List<String> dock) {
        prefs(c).edit().putString("dock", String.join(",", dock)).apply();
    }

    static Set<String> hidden(Context c) {
        String saved = prefs(c).getString("hidden", null);
        if (saved == null) return new HashSet<>(Config.get(c).hidden);
        return new HashSet<>(Arrays.asList(saved.split(",")));
    }

    static void setHidden(Context c, Set<String> hidden) {
        prefs(c).edit().putString("hidden", String.join(",", hidden)).apply();
    }

    /** Before 0.9 one name held both the colour and light or dark ("Auto Notte blu", "Giorno"): still read, from the config too. */
    private static String oldName(Context c) { return prefs(c).getString("palette", Config.get(c).palette); }

    private static boolean known(String color) { return Arrays.asList(Palette.COLORS).contains(color); }

    /** One of Palette.COLORS: chosen on the TV, else from the config. */
    static String color(Context c) {
        String v = prefs(c).getString("color", null);
        if (v != null && known(v)) return v;
        if (known(Config.get(c).color)) return Config.get(c).color;
        v = oldName(c).replace("Auto ", "").replace(" chiaro", "");
        return known(v) ? v : "Notte blu".equals(v) ? "Oceano" : "Grafite";
    }

    static void setColor(Context c, String name) { prefs(c).edit().putString("color", name).apply(); }

    static final int DARK = 0, LIGHT = 1, SUN = 2;

    /** DARK, LIGHT, or SUN: light from sunrise to sunset (Daylight). */
    static int mode(Context c) {
        String old = oldName(c);
        int was = old.startsWith("Auto ") ? SUN : old.equals("Giorno") || old.endsWith(" chiaro") ? LIGHT : DARK;
        return prefs(c).getInt("mode", was);
    }

    static void setMode(Context c, int mode) { prefs(c).edit().putInt("mode", mode).apply(); }

    static boolean light(Context c) {
        int m = mode(c);
        return m == LIGHT || m == SUN && Daylight.isDay(System.currentTimeMillis());
    }

    /** A colour's name in Palette for how the screen is now, light or dark. */
    static String shade(Context c, String color) { return light(c) ? color + " chiaro" : color; }

    /** The palette to use now. */
    static String effective(Context c) { return shade(c, color(c)); }

    static Palette pal(Context c) { return Palette.of(effective(c)); }

    /** On Home the colour follows the app in focus. */
    static boolean follow(Context c) { return prefs(c).getBoolean("follow", false); }

    static void setFollow(Context c, boolean on) { prefs(c).edit().putBoolean("follow", on).apply(); }

    /** Home shows what to go on watching in Platea. */
    static boolean resume(Context c) { return prefs(c).getBoolean("resume", true); }

    static void setResume(Context c, boolean on) { prefs(c).edit().putBoolean("resume", on).apply(); }

    /** Animazioni ridotte: niente sollevamento animato delle tessere. */
    static boolean reducedMotion(Context c) { return prefs(c).getBoolean("reduced_motion", false); }

    static void setReducedMotion(Context c, boolean on) { prefs(c).edit().putBoolean("reduced_motion", on).apply(); }
}
