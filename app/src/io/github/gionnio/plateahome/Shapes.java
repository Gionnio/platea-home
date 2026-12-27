package io.github.gionnio.plateahome;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

/** The soft shapes of the launcher: a circle whose edge waves in and out (flower, clover, star), and the wavy line. */
final class Shapes {
    static final int FLOWER = 0, CLOVER = 1, STAR = 2, HEXAGON = 3;

    private Shapes() {}

    /** Fills path with a shape centred on (cx, cy), r at its widest. */
    static void shape(Path path, int kind, float cx, float cy, float r) {
        int lobes = kind == CLOVER ? 4 : kind == STAR ? 8 : kind == HEXAGON ? 6 : 12;
        float wave = kind == CLOVER ? .13f : kind == STAR ? .07f : kind == HEXAGON ? .08f : .055f;
        double turn = kind == CLOVER ? Math.PI / 4 : 0;
        path.rewind();
        int n = 180;
        for (int i = 0; i < n; i++) {
            double t = 2 * Math.PI * i / n, d = r / (1 + wave) * (1 + wave * Math.cos(lobes * t));
            float x = (float) (cx + d * Math.cos(t + turn)), y = (float) (cy + d * Math.sin(t + turn));
            if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
        }
        path.close();
    }

    /** Progress as a wave for what is done and a straight line for the rest; width w, centred on y. */
    static void wave(Canvas c, Paint p, Path path, Ui ui, float x, float y, float w, float done, int color, int rest) {
        float sw = ui.s * 7, edge = sw / 2, len = ui.s * 34, high = ui.s * 5;
        float end = Math.max(0, Math.min(1, done)) * w;
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(sw);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        float from = end > edge * 3 ? end + sw : edge;
        if (from < w - edge) {
            p.setColor(rest);
            c.drawLine(x + from, y, x + w - edge, y, p);
        }
        if (end <= edge * 3) return;
        path.rewind();
        float step = Math.max(1, ui.s * 2);
        for (float at = edge; at <= end - edge; at += step) {
            float yy = y + high * (float) Math.sin(2 * Math.PI * at / len);
            if (at == edge) path.moveTo(x + at, yy); else path.lineTo(x + at, yy);
        }
        p.setColor(color);
        c.drawPath(path, p);
    }
}
