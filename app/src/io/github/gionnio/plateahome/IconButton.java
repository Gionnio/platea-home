package io.github.gionnio.plateahome;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.view.View;

/** Pulsante tondo solo icona dell'intestazione (Ingressi, Rete, Impostazioni). Col focus diventa pieno. */
final class IconButton extends View {
    static final int INPUTS = 0, NETWORK = 1, SETTINGS = 2, PICTURE = 3, SOUND = 4, BLUETOOTH = 5,
            SCREENSAVER = 6, ACCESSIBILITY = 7, LAUNCHER = 8;

    private final int kind;
    private final Ui ui;
    private final Palette pal;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();

    IconButton(Context c, Ui ui, Palette pal, int kind, String description) {
        super(c);
        this.ui = ui; this.pal = pal; this.kind = kind;
        setFocusable(true);
        setFocusableInTouchMode(true);
        setContentDescription(description);
    }

    @Override protected void onFocusChanged(boolean gained, int direction, Rect previous) {
        super.onFocusChanged(gained, direction, previous);
        animate().scaleX(gained ? 1.1f : 1f).scaleY(gained ? 1.1f : 1f).setDuration(120).start();
        invalidate();
    }

    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight(), cx = w / 2, cy = h / 2, rad = Math.min(w, h) / 2f;
        boolean f = isFocused();
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(f ? pal.focus : pal.surface);
        c.drawCircle(cx, cy, rad, paint);
        if (!f) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1, ui.px(1)));
            paint.setColor(pal.line);
            c.drawCircle(cx, cy, rad - paint.getStrokeWidth() / 2, paint);
        }
        // Icona su griglia 24×24, centrata.
        float u = ui.px(24) / 24f;
        icon(c, paint, r, kind, cx - 12 * u, cy - 12 * u, u, f ? pal.onFocus : pal.sec);
    }

    /** Disegna un'icona al tratto su griglia 24×24, con l'angolo in alto a sinistra in (ox, oy); u = un'unità. */
    static void icon(Canvas c, Paint paint, RectF r, int kind, float ox, float oy, float u, int color) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.8f * u);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setColor(color);
        switch (kind) {
            case INPUTS:
                r.set(ox + 3 * u, oy + 5 * u, ox + 21 * u, oy + 17 * u);
                c.drawRoundRect(r, 2 * u, 2 * u, paint);
                c.drawLine(ox + 8 * u, oy + 21 * u, ox + 16 * u, oy + 21 * u, paint);
                c.drawLine(ox + 12 * u, oy + 17 * u, ox + 12 * u, oy + 21 * u, paint);
                break;
            case NETWORK: {
                float bx = ox + 12 * u, by = oy + 20 * u;
                for (int i = 1; i <= 3; i++) {
                    float rr = (i * 5.2f) * u;
                    r.set(bx - rr, by - rr, bx + rr, by + rr);
                    c.drawArc(r, 225, 90, false, paint);
                }
                paint.setStyle(Paint.Style.FILL);
                c.drawCircle(bx, by - 0.5f * u, 1.2f * u, paint);
                break;
            }
            case PICTURE:
                // Sole: luminosità e immagine.
                c.drawCircle(ox + 12 * u, oy + 12 * u, 4 * u, paint);
                for (int i = 0; i < 8; i++) {
                    double a = Math.PI / 4 * i;
                    float dx = (float) Math.cos(a), dy = (float) Math.sin(a);
                    c.drawLine(ox + (12 + 7.5f * dx) * u, oy + (12 + 7.5f * dy) * u,
                            ox + (12 + 9.6f * dx) * u, oy + (12 + 9.6f * dy) * u, paint);
                }
                break;
            case SOUND:
                lines(c, paint, ox, oy, u, 3, 9.5f, 6.5f, 9.5f, 11, 5.5f, 11, 18.5f, 6.5f, 14.5f, 3, 14.5f, 3, 9.5f);
                r.set(ox + 10.5f * u, oy + 8.5f * u, ox + 17.5f * u, oy + 15.5f * u);
                c.drawArc(r, -50, 100, false, paint);
                r.set(ox + 7.5f * u, oy + 5 * u, ox + 21.5f * u, oy + 19 * u);
                c.drawArc(r, -50, 100, false, paint);
                break;
            case BLUETOOTH:
                lines(c, paint, ox, oy, u, 6.5f, 7.5f, 17, 16.5f, 12, 21, 12, 3, 17, 7.5f, 6.5f, 16.5f);
                break;
            case SCREENSAVER:
                // Falce di luna: due archi con le stesse punte.
                r.set(ox + 3.5f * u, oy + 3.5f * u, ox + 20.5f * u, oy + 20.5f * u);
                c.drawArc(r, 4.5f, 261, false, paint);
                r.set(ox + 9.94f * u, oy + 1.06f * u, ox + 22.94f * u, oy + 14.06f * u);
                c.drawArc(r, 51.7f, 166.6f, false, paint);
                break;
            case ACCESSIBILITY:
                paint.setStyle(Paint.Style.FILL);
                c.drawCircle(ox + 12 * u, oy + 4 * u, 2 * u, paint);
                paint.setStyle(Paint.Style.STROKE);
                lines(c, paint, ox, oy, u, 4.5f, 8.5f, 12, 10, 19.5f, 8.5f);
                lines(c, paint, ox, oy, u, 12, 10, 12, 14.5f);
                lines(c, paint, ox, oy, u, 8, 21, 12, 14.5f, 16, 21);
                break;
            case LAUNCHER:
                for (int i = 0; i < 4; i++) {
                    float x = ox + (i % 2 == 0 ? 4 : 13.5f) * u, y = oy + (i < 2 ? 4 : 13.5f) * u;
                    r.set(x, y, x + 6.5f * u, y + 6.5f * u);
                    c.drawRoundRect(r, 1.6f * u, 1.6f * u, paint);
                }
                break;
            default:
                // Ingranaggio: anello, foro centrale e 8 denti larghi.
                c.drawCircle(ox + 12 * u, oy + 12 * u, 2.6f * u, paint);
                c.drawCircle(ox + 12 * u, oy + 12 * u, 6.6f * u, paint);
                paint.setStrokeWidth(3.2f * u);
                paint.setStrokeCap(Paint.Cap.BUTT);
                for (int i = 0; i < 8; i++) {
                    double a = Math.PI / 4 * i;
                    float dx = (float) Math.cos(a), dy = (float) Math.sin(a);
                    c.drawLine(ox + (12 + 7.2f * dx) * u, oy + (12 + 7.2f * dy) * u,
                            ox + (12 + 9.6f * dx) * u, oy + (12 + 9.6f * dy) * u, paint);
                }
        }
    }

    /** Spezzata per i punti x,y dati in unità della griglia. */
    private static void lines(Canvas c, Paint paint, float ox, float oy, float u, float... p) {
        for (int i = 0; i + 3 < p.length; i += 2)
            c.drawLine(ox + p[i] * u, oy + p[i + 1] * u, ox + p[i + 2] * u, oy + p[i + 3] * u, paint);
    }
}
