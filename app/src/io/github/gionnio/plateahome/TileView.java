package io.github.gionnio.plateahome;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.animation.OvershootInterpolator;

/**
 * An app to open. In the dock a wide tile with the app's banner; elsewhere its round icon. In focus the shape changes
 * (the wide tile rounds off, the round one squares up) inside a ring of the accent, with a gap between the two.
 */
final class TileView extends View {
    interface Listener { void onTileFocus(TileView tile, boolean focused); }

    static final int WIDE = 0, ROUND = 1;

    Apps.App app;
    /** Tessera speciale "Tutte le app" (app == null). */
    boolean allApps;
    /** The TV's settings, beside "All apps". */
    boolean tvSettings;
    /** In modalità Sposta: sollevata, con le frecce ai lati. */
    boolean moving;
    /** Tessera cartella: la chiave (Folders.KEYS) e le sue app, le prime 4 disegnate in piccolo. */
    String folder;
    java.util.List<Apps.App> folderApps;

    private final Ui ui;
    private final Palette pal;
    private final int form;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Path clip = new Path(), small = new Path();
    private final RectF box = new RectF(), mini = new RectF();
    /** 0 at rest, 1 in focus; the shape and the ring are drawn from it. */
    private float on;
    private ValueAnimator morph;
    private Listener listener;

    TileView(Context c, Ui ui, Palette pal, int form) {
        super(c);
        this.ui = ui;
        this.pal = pal;
        this.form = form;
        setFocusable(true);
        setFocusableInTouchMode(true);
    }

    void setListener(Listener l) { listener = l; }

    void bind(Apps.App app, boolean allApps) { bind(app, allApps, false, null, null); }

    void bindFolder(String key, java.util.List<Apps.App> apps) { bind(null, false, false, key, apps); }

    void bindSettings() { bind(null, false, true, null, null); }

    private void bind(Apps.App app, boolean allApps, boolean settings, String folder, java.util.List<Apps.App> apps) {
        this.app = app;
        this.allApps = allApps;
        this.tvSettings = settings;
        this.folder = folder;
        this.folderApps = apps;
        setContentDescription(label());
        invalidate();
    }

    String label() {
        if (folder != null) return Folders.label(getContext(), folder);
        if (allApps) return getContext().getString(R.string.all_apps);
        if (tvSettings) return getContext().getString(R.string.settings);
        return app == null ? "" : app.label;
    }

    /** Corner radius for where the shape is between rest and focus. */
    private float radius(float w, float h) {
        float t = Math.max(0, Math.min(1, on)), side = Math.min(w, h);
        if (form == WIDE) return ui.s * 32 + (side / 2 - ui.s * 32) * t;
        return folder != null ? side * .3f : side / 2 - side * .2f * t;
    }

    @Override protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight();
        float rad = radius(w, h);
        box.set(0, 0, w, h);
        clip.rewind();
        clip.addRoundRect(box, rad, rad, Path.Direction.CW);
        c.save();
        c.clipPath(clip);
        Drawable banner = form == WIDE && app != null ? app.banner() : null;
        if (banner != null) cover(c, banner, w, h);
        else if (form == ROUND && app != null) icon(c, app, 0, 0, w);
        else {
            c.drawColor(pal.tile);
            if (folder != null) drawFolder(c, w);
            else if (allApps || tvSettings) {
                float u = Math.min(w, h) * .39f / 24;
                IconButton.icon(c, paint, mini, allApps ? IconButton.LAUNCHER : IconButton.SETTINGS, w / 2f - 12 * u, h / 2f - 12 * u, u, pal.text);
            } else if (app != null && app.icon() != null) {
                int size = Math.round(h * 0.42f), top = Math.round(h * 0.16f);
                app.icon().setBounds((w - size) / 2, top, (w + size) / 2, top + size);
                app.icon().draw(c);
                drawLabel(c, app.label, w, Math.round(h * 0.84f));
            }
        }
        c.restore();

        if (on > 0.01f) {
            float sw = ui.s * 5, out = ui.s * 7.5f * on;
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(sw);
            paint.setColor(pal.focus);
            paint.setAlpha(Math.round(255 * Math.min(1, on)));
            box.set(-out, -out, w + out, h + out);
            c.drawRoundRect(box, rad + out, rad + out, paint);
            paint.setAlpha(255);
        }
        if (moving) drawArrows(c, w, h);
    }

    /** Fills the tile keeping the picture's proportions; what sticks out is cut. */
    private static void cover(Canvas c, Drawable d, int w, int h) {
        int dw = d.getIntrinsicWidth(), dh = d.getIntrinsicHeight(), bw = w, bh = h;
        if (dw > 0 && dh > 0) {
            float k = Math.max(w / (float) dw, h / (float) dh);
            bw = Math.round(dw * k);
            bh = Math.round(dh * k);
        }
        d.setBounds((w - bw) / 2, (h - bh) / 2, (w - bw) / 2 + bw, (h - bh) / 2 + bh);
        d.draw(c);
    }

    /** An app's icon filling a square of the given side; the caller cuts it to shape. */
    private void icon(Canvas c, Apps.App a, float x, float y, float side) {
        Drawable d = a.icon();
        int l = Math.round(x), t = Math.round(y), r = Math.round(x + side), b = Math.round(y + side);
        if (d instanceof AdaptiveIconDrawable) {
            // The two layers are half as large again as what shows, so that a mask of any shape fits inside.
            AdaptiveIconDrawable ad = (AdaptiveIconDrawable) d;
            int more = Math.round(side * .25f);
            for (Drawable layer : new Drawable[]{ad.getBackground(), ad.getForeground()}) {
                if (layer == null) continue;
                layer.setBounds(l - more, t - more, r + more, b + more);
                layer.draw(c);
            }
            return;
        }
        if (d == null || !a.iconFull()) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(pal.tile);
            c.drawRect(x, y, x + side, y + side, paint);
        }
        if (d == null) return;
        int in = a.iconFull() ? 0 : Math.round(side * .17f);
        int dw = Math.max(1, d.getIntrinsicWidth()), dh = Math.max(1, d.getIntrinsicHeight());
        float room = side - in * 2, k = a.iconFull() ? room / Math.min(dw, dh) : room / Math.max(dw, dh);
        int hw = Math.round(dw * k / 2), hh = Math.round(dh * k / 2), cx = (l + r) / 2, cy = (t + b) / 2;
        d.setBounds(cx - hw, cy - hh, cx + hw, cy + hh);
        d.draw(c);
    }

    /** The first four apps of a folder, small and round. */
    private void drawFolder(Canvas c, int w) {
        float gap = w * .07f, side = (w - gap) * .33f, x0 = (w - side * 2 - gap) / 2;
        int n = folderApps == null ? 0 : Math.min(4, folderApps.size());
        for (int i = 0; i < n; i++) {
            float x = x0 + (i % 2) * (side + gap), y = x0 + (i / 2) * (side + gap);
            mini.set(x, y, x + side, y + side);
            c.save();
            small.rewind();
            small.addOval(mini, Path.Direction.CW);
            c.clipPath(small);
            icon(c, folderApps.get(i), x, y, side);
            c.restore();
        }
    }

    private void drawLabel(Canvas c, String text, int w, int baseline) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(pal.sec);
        paint.setTypeface(ui.face(500));
        paint.setTextSize(ui.px(22));
        paint.setTextAlign(Paint.Align.CENTER);
        String t = text;
        while (t.length() > 3 && paint.measureText(t) > w - ui.px(24)) t = t.substring(0, t.length() - 2);
        if (!t.equals(text)) t = t + "…";
        c.drawText(t, w / 2f, baseline, paint);
    }

    private void drawArrows(Canvas c, int w, int h) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(ui.px(5));
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setColor(pal.text);
        float cy = h / 2f, a = ui.px(10), off = ui.px(28);
        small.rewind();
        small.moveTo(-off + a / 2, cy - a); small.lineTo(-off - a / 2, cy); small.lineTo(-off + a / 2, cy + a);
        small.moveTo(w + off - a / 2, cy - a); small.lineTo(w + off + a / 2, cy); small.lineTo(w + off - a / 2, cy + a);
        c.drawPath(small, paint);
    }

    @Override protected void onFocusChanged(boolean gained, int direction, Rect previous) {
        super.onFocusChanged(gained, direction, previous);
        shapeTo(gained || moving);
        if (listener != null) listener.onTileFocus(this, gained);
    }

    private void shapeTo(boolean focused) {
        float to = focused ? 1 : 0;
        if (morph != null) morph.cancel();
        if (Store.reducedMotion(getContext()) || !isAttachedToWindow()) { on = to; invalidate(); return; }
        if (on == to) return;
        morph = ValueAnimator.ofFloat(on, to);
        morph.setDuration(focused ? 260 : 160);
        if (focused) morph.setInterpolator(new OvershootInterpolator(1.4f));
        morph.addUpdateListener(v -> { on = (float) v.getAnimatedValue(); invalidate(); });
        morph.start();
    }

    /** Move mode: the tile being carried rises, the others wait. */
    void carry(boolean carried) {
        moving = carried;
        shapeTo(carried || isFocused());
        animate().scaleX(carried ? 1.06f : 1).scaleY(carried ? 1.06f : 1).translationY(carried ? -ui.px(30) : 0)
                .setDuration(Store.reducedMotion(getContext()) ? 0 : 140).start();
        invalidate();
    }
}
