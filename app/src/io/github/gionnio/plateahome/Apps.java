package io.github.gionnio.plateahome;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.provider.Settings;
import android.widget.Toast;

import java.text.Collator;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Le app avviabili della TV, con banner (16:9) o icona. */
final class Apps {
    /** Banner, icon and colour are read only when a tile on screen asks for them, and kept at the size it needs. */
    static final class App {
        final String pkg, label;
        private final ActivityInfo info;
        private final PackageManager pm;
        private Bitmap banner, icon;
        private boolean noBanner;
        private String color;

        App(String pkg, String label, ActivityInfo info, PackageManager pm) {
            this.pkg = pkg; this.label = label; this.info = info; this.pm = pm;
        }

        /** Installed by the person, not part of the TV's system. */
        boolean installed() { return (info.applicationInfo.flags & android.content.pm.ApplicationInfo.FLAG_SYSTEM) == 0; }

        /**
         * The app's banner filling w by h, or null if it has none; what sticks out is cut. Only this copy at the size of
         * the tile stays in memory: the pictures inside the apps are several times larger.
         */
        Bitmap banner(int w, int h) {
            if (noBanner || w <= 0 || h <= 0) return null;
            if (banner != null && banner.getWidth() == w && banner.getHeight() == h) return banner;
            Drawable d = info.loadBanner(pm);
            if (d == null) d = info.applicationInfo.loadBanner(pm);
            if (d == null) { noBanner = true; return null; }
            banner = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            fit(d, w, h, 0, true);
            d.draw(new Canvas(banner));
            return banner;
        }

        /** The app's icon filling a square, ready to be cut to any shape; clear around it when the icon has its own shape. */
        Bitmap icon(int side) {
            if (side <= 0) return null;
            if (icon != null && icon.getWidth() >= side) return icon;
            Drawable d = info.loadIcon(pm);
            if (d == null) return null;
            icon = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(icon);
            if (d instanceof AdaptiveIconDrawable) {
                // The two layers are half as large again as what shows, so that a mask of any shape fits inside.
                AdaptiveIconDrawable ad = (AdaptiveIconDrawable) d;
                int more = Math.round(side * .25f);
                for (Drawable layer : new Drawable[]{ad.getBackground(), ad.getForeground()}) {
                    if (layer == null) continue;
                    layer.setBounds(-more, -more, side + more, side + more);
                    layer.draw(c);
                }
                return icon;
            }
            // A plain picture that reaches its corners fills the square; any other keeps some room around.
            int[] px = pixels(d, 24, 24);
            boolean full = Color.alpha(px[25]) > 240 && Color.alpha(px[46]) > 240
                    && Color.alpha(px[24 * 22 + 1]) > 240 && Color.alpha(px[24 * 22 + 22]) > 240;
            fit(d, side, side, full ? 0 : Math.round(side * .17f), full);
            d.draw(c);
            return icon;
        }

        /** Places a picture in the middle of w by h keeping its proportions: covering it all, or whole inside the margin. */
        private static void fit(Drawable d, int w, int h, int margin, boolean cover) {
            float dw = d.getIntrinsicWidth(), dh = d.getIntrinsicHeight(), rw = w - margin * 2, rh = h - margin * 2;
            if (dw <= 0 || dh <= 0) { dw = rw; dh = rh; }
            float k = cover ? Math.max(rw / dw, rh / dh) : Math.min(rw / dw, rh / dh);
            int bw = Math.round(dw * k), bh = Math.round(dh * k), x = (w - bw) / 2, y = (h - bh) / 2;
            d.setBounds(x, y, x + bw, y + bh);
        }

        /** The launcher colour closest to the app's own, from its icon: the hue most of its vivid pixels share. */
        String color() {
            if (color != null) return color;
            Drawable d = info.loadIcon(pm);
            if (d == null) return color = "Grafite";
            float[] hues = new float[24], hsv = new float[3];
            float vivid = 0, solid = 0;
            for (int p : pixels(d, 32, 32)) {
                if (Color.alpha(p) < 128) continue;
                solid++;
                Color.colorToHSV(p, hsv);
                float w = hsv[1] * hsv[2];
                if (hsv[1] < .25f || hsv[2] < .2f) continue;
                hues[(int) (hsv[0] / 15) % 24] += w;
                vivid += w;
            }
            if (solid == 0 || vivid / solid < .06f) return color = "Grafite";
            int best = 0;
            for (int i = 1; i < 24; i++) if (hues[i] > hues[best]) best = i;
            return color = Palette.nearest(best * 15 + 7.5f);
        }

        private static int[] pixels(Drawable d, int w, int h) {
            Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            Rect was = d.copyBounds();
            d.setBounds(0, 0, w, h);
            d.draw(new Canvas(b));
            d.setBounds(was);
            int[] px = new int[w * h];
            b.getPixels(px, 0, w, 0, 0, w, h);
            b.recycle();
            return px;
        }
    }

    private Apps() {}

    /** Tutte le app avviabili, in ordine alfabetico, senza questo launcher. */
    static List<App> load(Context c) {
        PackageManager pm = c.getPackageManager();
        Map<String, App> byPkg = new LinkedHashMap<>();
        for (String category : new String[]{Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER}) {
            Intent i = new Intent(Intent.ACTION_MAIN).addCategory(category);
            for (ResolveInfo r : pm.queryIntentActivities(i, 0)) {
                ActivityInfo a = r.activityInfo;
                if (a == null || byPkg.containsKey(a.packageName) || a.packageName.equals(c.getPackageName())) continue;
                CharSequence label = r.loadLabel(pm);
                byPkg.put(a.packageName, new App(a.packageName, label == null ? a.packageName : label.toString(), a, pm));
            }
        }
        List<App> out = new ArrayList<>(byPkg.values());
        Collator col = Collator.getInstance(Locale.getDefault());
        out.sort((x, y) -> col.compare(x.label, y.label));
        return out;
    }

    /** The package of the TV's settings, or null. */
    static String settings(Context c) {
        android.content.ComponentName n = new Intent(Settings.ACTION_SETTINGS).resolveActivity(c.getPackageManager());
        return n == null ? null : n.getPackageName();
    }

    /** Hands the pictures already drawn to a list just read again, except for apps updated in the meantime. */
    static void keep(List<App> old, List<App> now) {
        if (old == null) return;
        for (App a : now) {
            App b = find(old, a.pkg);
            if (b == null || !java.util.Objects.equals(a.info.applicationInfo.sourceDir, b.info.applicationInfo.sourceDir)) continue;
            a.banner = b.banner; a.icon = b.icon; a.noBanner = b.noBanner; a.color = b.color;
        }
    }

    static App find(List<App> apps, String pkg) {
        for (App a : apps) if (a.pkg.equals(pkg)) return a;
        return null;
    }

    static void open(Context c, String pkg) {
        Config config = Config.get(c);
        if (!config.liveTvLink.isEmpty() && pkg.equals(config.liveTv)) {
            Intent live = new Intent(Intent.ACTION_VIEW, Uri.parse(config.liveTvLink)).setPackage(pkg).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            try { c.startActivity(live); return; } catch (ActivityNotFoundException | SecurityException e) { /* the app itself, below */ }
        }
        PackageManager pm = c.getPackageManager();
        Intent i = pm.getLeanbackLaunchIntentForPackage(pkg);
        if (i == null) i = pm.getLaunchIntentForPackage(pkg);
        if (i == null) { Toast.makeText(c, c.getString(R.string.cannot_open), Toast.LENGTH_SHORT).show(); return; }
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try { c.startActivity(i); } catch (ActivityNotFoundException | SecurityException e) {
            Toast.makeText(c, c.getString(R.string.open_failed), Toast.LENGTH_SHORT).show();
        }
    }

    static void info(Context c, String pkg) {
        Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + pkg));
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try { c.startActivity(i); } catch (ActivityNotFoundException e) { /* nessuna pagina info */ }
    }

    /** Apre un'azione di sistema, o la prima alternativa che la TV conosce. */
    static boolean action(Context c, String... actions) {
        for (String a : actions) {
            // A fresh settings task each time: otherwise every open stacks one more copy on the last, and Back seems
            // to do nothing. With one copy, Back goes straight back to where the person was.
            Intent i = new Intent(a).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            if (i.resolveActivity(c.getPackageManager()) == null) continue;
            try { c.startActivity(i); return true; } catch (ActivityNotFoundException | SecurityException ignored) { }
        }
        return false;
    }
}
