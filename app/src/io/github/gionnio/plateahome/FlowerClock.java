package io.github.gionnio.plateahome;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/** The time on two lines inside a flower. On the screen saver the flower turns, slowly; the digits stay upright. */
final class FlowerClock extends View {
    /** One full turn on the screen saver, and how often it is redrawn: slow enough to need no smooth animation. */
    private static final long TURN_MS = 180_000, FRAME_MS = 66;

    private final Ui ui;
    private final Palette pal;
    private final boolean turning;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path flower = new Path();
    private String hours = "", minutes = "";
    private final Runnable frame = new Runnable() {
        @Override public void run() { invalidate(); postDelayed(this, FRAME_MS); }
    };

    FlowerClock(Context c, Ui ui, Palette pal, boolean turning) {
        super(c);
        this.ui = ui;
        this.pal = pal;
        this.turning = turning && !Store.reducedMotion(c);
        update();
    }

    void update() {
        String[] t = Ui.clock().split(":");
        hours = t[0];
        minutes = t.length > 1 ? t[1] : "";
        setContentDescription(Ui.clock());
        invalidate();
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (turning) post(frame);
    }

    @Override protected void onDetachedFromWindow() {
        removeCallbacks(frame);
        super.onDetachedFromWindow();
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        Shapes.shape(flower, Shapes.FLOWER, w / 2f, h / 2f, Math.min(w, h) / 2f);
    }

    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight(), size = Math.min(w, h);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(pal.accent);
        c.save();
        if (turning) c.rotate(360f * (android.os.SystemClock.uptimeMillis() % TURN_MS) / TURN_MS, w / 2, h / 2);
        c.drawPath(flower, paint);
        c.restore();
        paint.setTypeface(ui.face(700));
        paint.setTextSize(size * .43f);
        paint.setLetterSpacing(-.02f);
        paint.setTextAlign(Paint.Align.CENTER);
        // Figtree's digits are .7 of the size: the two lines share the middle with a gap of .09.
        float digit = paint.getTextSize() * .7f, gap = size * .045f;
        paint.setColor(pal.onAccent);
        c.drawText(hours, w / 2, h / 2 - gap, paint);
        paint.setColor(pal.focus);
        c.drawText(minutes, w / 2, h / 2 + gap + digit, paint);
    }
}
