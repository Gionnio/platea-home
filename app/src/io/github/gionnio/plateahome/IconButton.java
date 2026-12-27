package io.github.gionnio.plateahome;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.view.View;

/**
 * An icon-only button: round, or a segment of the group at the top of Home (the ends rounded, the inner corners almost
 * square). In focus it fills with the accent and a segment rounds off.
 */
final class IconButton extends View {
    static final int INPUTS = 0, NETWORK = 1, SETTINGS = 2, PICTURE = 3, SOUND = 4, BLUETOOTH = 5,
            SCREENSAVER = 6, ACCESSIBILITY = 7, LAUNCHER = 8, TUNE = 9, SCENES = 10, FILM = 11, GAME = 12, DISC = 13,
            PLAY = 14, CHECK = 15, MUSIC = 16;
    static final int ROUND = 0, FIRST = 1, MIDDLE = 2, LAST = 3;

    private final int kind;
    private final Ui ui;
    private final Palette pal;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final Path path = new Path();
    private final float[] radii = new float[8];
    private final int place;
    /** Something new behind this button: a dot in the corner. */
    private boolean news;

    IconButton(Context c, Ui ui, Palette pal, int kind, String description) { this(c, ui, pal, kind, description, ROUND); }

    IconButton(Context c, Ui ui, Palette pal, int kind, String description, int place) {
        super(c);
        this.ui = ui; this.pal = pal; this.kind = kind; this.place = place;
        setFocusable(true);
        setFocusableInTouchMode(true);
        setContentDescription(description);
    }

    void news(boolean on) {
        if (news != on) { news = on; invalidate(); }
    }

    @Override protected void onFocusChanged(boolean gained, int direction, Rect previous) {
        super.onFocusChanged(gained, direction, previous);
        if (place == ROUND) animate().scaleX(gained ? 1.08f : 1f).scaleY(gained ? 1.08f : 1f)
                .setDuration(Store.reducedMotion(getContext()) ? 0 : 140).start();
        invalidate();
    }

    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight(), cx = w / 2, cy = h / 2, full = Math.min(w, h) / 2f;
        boolean f = isFocused();
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(f ? pal.focus : place == ROUND ? pal.tile : pal.surface);
        float in = ui.px(10), left = f || place != MIDDLE && place != LAST ? full : in, right = f || place != MIDDLE && place != FIRST ? full : in;
        for (int i = 0; i < 8; i++) radii[i] = i < 2 || i > 5 ? left : right;
        r.set(0, 0, w, h);
        path.rewind();
        path.addRoundRect(r, radii, Path.Direction.CW);
        c.drawPath(path, paint);
        float u = full * (place == ROUND ? .9f : .94f) / 24f;
        icon(c, paint, r, kind, cx - 12 * u, cy - 12 * u, u, f ? pal.onFocus : pal.text);
        if (news) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(f ? pal.onFocus : pal.focus);
            c.drawCircle(cx + 14 * u, cy - 10 * u, ui.s * 6, paint);
        }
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
            case TUNE:
                // Two sliders.
                c.drawLine(ox + 3.5f * u, oy + 8 * u, ox + 11.5f * u, oy + 8 * u, paint);
                c.drawLine(ox + 17.5f * u, oy + 8 * u, ox + 20.5f * u, oy + 8 * u, paint);
                c.drawCircle(ox + 14.5f * u, oy + 8 * u, 2.8f * u, paint);
                c.drawLine(ox + 3.5f * u, oy + 16 * u, ox + 6.5f * u, oy + 16 * u, paint);
                c.drawLine(ox + 12.5f * u, oy + 16 * u, ox + 20.5f * u, oy + 16 * u, paint);
                c.drawCircle(ox + 9.5f * u, oy + 16 * u, 2.8f * u, paint);
                break;
            case SCENES:
                closed(c, paint, ox, oy, u, 12, 3, 14.2f, 9.8f, 21, 12, 14.2f, 14.2f, 12, 21, 9.8f, 14.2f, 3, 12, 9.8f, 9.8f);
                break;
            case FILM:
                r.set(ox + 3 * u, oy + 5 * u, ox + 21 * u, oy + 19 * u);
                c.drawRoundRect(r, 2.5f * u, 2.5f * u, paint);
                closed(c, paint, ox, oy, u, 10, 9, 10, 15, 15, 12);
                break;
            case GAME: {
                Path g = new Path();
                g.moveTo(ox + 7 * u, oy + 7 * u);
                g.lineTo(ox + 17 * u, oy + 7 * u);
                g.cubicTo(ox + 19.6f * u, oy + 7 * u, ox + 20.9f * u, oy + 9.2f * u, ox + 21.3f * u, oy + 12 * u);
                g.lineTo(ox + 21.9f * u, oy + 15.6f * u);
                g.cubicTo(ox + 22.2f * u, oy + 18 * u, ox + 19.6f * u, oy + 19.2f * u, ox + 18 * u, oy + 17.6f * u);
                g.lineTo(ox + 15.4f * u, oy + 15 * u);
                g.lineTo(ox + 8.6f * u, oy + 15 * u);
                g.lineTo(ox + 6 * u, oy + 17.6f * u);
                g.cubicTo(ox + 4.4f * u, oy + 19.2f * u, ox + 1.8f * u, oy + 18 * u, ox + 2.1f * u, oy + 15.6f * u);
                g.lineTo(ox + 2.7f * u, oy + 12 * u);
                g.cubicTo(ox + 3.1f * u, oy + 9.2f * u, ox + 4.4f * u, oy + 7 * u, ox + 7 * u, oy + 7 * u);
                g.close();
                c.drawPath(g, paint);
                c.drawLine(ox + 8.3f * u, oy + 9.6f * u, ox + 8.3f * u, oy + 12.4f * u, paint);
                c.drawLine(ox + 6.9f * u, oy + 11 * u, ox + 9.7f * u, oy + 11 * u, paint);
                paint.setStyle(Paint.Style.FILL);
                c.drawCircle(ox + 15 * u, oy + 12 * u, 1.1f * u, paint);
                c.drawCircle(ox + 17.4f * u, oy + 10.2f * u, 1.1f * u, paint);
                break;
            }
            case DISC:
                c.drawCircle(ox + 12 * u, oy + 12 * u, 9 * u, paint);
                c.drawCircle(ox + 12 * u, oy + 12 * u, 2.5f * u, paint);
                r.set(ox + 6.2f * u, oy + 6.2f * u, ox + 17.8f * u, oy + 17.8f * u);
                c.drawArc(r, -80, 70, false, paint);
                break;
            case PLAY:
                paint.setStyle(Paint.Style.FILL_AND_STROKE);
                closed(c, paint, ox, oy, u, 8, 5.5f, 8, 18.5f, 18.5f, 12);
                break;
            case CHECK:
                paint.setStrokeWidth(3.2f * u);
                lines(c, paint, ox, oy, u, 5, 12.5f, 9.5f, 17, 19, 7.5f);
                break;
            case MUSIC:
                c.drawCircle(ox + 7 * u, oy + 17.5f * u, 2.8f * u, paint);
                c.drawCircle(ox + 17 * u, oy + 15.5f * u, 2.8f * u, paint);
                lines(c, paint, ox, oy, u, 9.8f, 17.5f, 9.8f, 6, 19.8f, 4, 19.8f, 15.5f);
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

    /** Like lines, but one closed outline: it can be filled too. */
    private static void closed(Canvas c, Paint paint, float ox, float oy, float u, float... p) {
        Path path = new Path();
        for (int i = 0; i + 1 < p.length; i += 2) {
            if (i == 0) path.moveTo(ox + p[i] * u, oy + p[i + 1] * u); else path.lineTo(ox + p[i] * u, oy + p[i + 1] * u);
        }
        path.close();
        c.drawPath(path, paint);
    }
}
