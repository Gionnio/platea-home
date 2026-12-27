package io.github.gionnio.plateahome;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.View;

/** A title to go on watching: what it is, how long is left and a wavy line for how far it got. */
final class ResumeCard extends View {
    private final Ui ui;
    private final Palette pal;
    private final boolean first;
    private final TextPaint paint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();
    private final Path path = new Path();
    Resume.Item item;

    ResumeCard(Context c, Ui ui, Palette pal, boolean first) {
        super(c);
        this.ui = ui;
        this.pal = pal;
        this.first = first;
        setFocusable(true);
        setFocusableInTouchMode(true);
    }

    void bind(Resume.Item i) {
        item = i;
        setContentDescription(getContext().getString(first ? R.string.resume : R.string.resume_next) + ": " + i.title + ", " + i.line(getContext()));
        invalidate();
    }

    @Override protected void onFocusChanged(boolean gained, int direction, Rect previous) {
        super.onFocusChanged(gained, direction, previous);
        invalidate();
    }

    @Override protected void onDraw(Canvas c) {
        if (item == null) return;
        float w = getWidth(), h = getHeight(), pad = ui.px(36), rad = ui.px(48);
        int bg = first ? pal.accent : pal.surface, fg = first ? pal.onAccent : pal.text;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(bg);
        box.set(0, 0, w, h);
        c.drawRoundRect(box, rad, rad, paint);
        if (isFocused()) {
            float out = ui.s * 7.5f;
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(ui.s * 5);
            paint.setColor(pal.focus);
            box.set(-out, -out, w + out, h + out);
            c.drawRoundRect(box, rad + out, rad + out, paint);
        }
        float x = pad;
        if (first) {
            float u = ui.px(30) / 24f;
            IconButton.icon(c, paint, box, IconButton.PLAY, x - 4 * u, ui.px(34), u, fg);
            x += ui.px(34);
        }
        text(c, getContext().getString(first ? R.string.resume : R.string.resume_next), x, ui.px(57), w - pad - x, 24, 600, fg);
        text(c, item.title, pad, h - ui.px(120), w - pad * 2, first ? 42 : 32, 600, fg);
        text(c, item.line(getContext()), pad, h - ui.px(78), w - pad * 2, 24, 400, first ? fg : pal.sec);
        Shapes.wave(c, paint, path, ui, pad, h - ui.px(40), w - pad * 2, item.done(), first ? fg : pal.focus,
                Palette.blend(bg, fg, .22f));
    }

    private void text(Canvas c, String t, float x, float y, float room, float size, int weight, int color) {
        paint.setStyle(Paint.Style.FILL);
        paint.setTypeface(ui.face(weight));
        paint.setTextSize(ui.px(size));
        paint.setColor(color);
        c.drawText(TextUtils.ellipsize(t, paint, room, TextUtils.TruncateAt.END).toString(), x, y, paint);
    }
}
