package io.github.gionnio.plateahome;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.View;
import android.animation.ValueAnimator;

/** A scene: small, a shape with its name, in the quick panel; large, a card, on the scenes page. In focus the shape turns. */
final class SceneView extends View {
    private final Ui ui;
    private final Palette pal;
    private final Scenes.Scene scene;
    private final boolean card;
    private final TextPaint paint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final Path shape = new Path();
    private final RectF r = new RectF();
    private float on;
    private ValueAnimator turn;

    SceneView(Context c, Ui ui, Palette pal, Scenes.Scene scene, boolean card) {
        super(c);
        this.ui = ui;
        this.pal = pal;
        this.scene = scene;
        this.card = card;
        setFocusable(true);
        setFocusableInTouchMode(true);
        setContentDescription(card && !scene.line.isEmpty() ? scene.name + ": " + scene.line : scene.name);
    }

    @Override protected void onFocusChanged(boolean gained, int direction, Rect previous) {
        super.onFocusChanged(gained, direction, previous);
        if (turn != null) turn.cancel();
        if (Store.reducedMotion(getContext()) || !isAttachedToWindow()) { on = gained ? 1 : 0; invalidate(); return; }
        turn = ValueAnimator.ofFloat(on, gained ? 1 : 0);
        turn.setDuration(320);
        turn.addUpdateListener(v -> { on = (float) v.getAnimatedValue(); invalidate(); });
        turn.start();
    }

    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight(), side = ui.px(card ? 256 : 96), cx = w / 2, cy = card ? ui.px(92) + side / 2 : side / 2;
        boolean f = isFocused();
        if (card) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Palette.blend(pal.surface, pal.focus, on));
            r.set(0, 0, w, h);
            c.drawRoundRect(r, ui.px(64), ui.px(64), paint);
        }
        int in = card ? Palette.blend(pal.accent, pal.onFocus, on) : Palette.blend(pal.accent, pal.focus, on);
        int ink = card ? Palette.blend(pal.onAccent, pal.focus, on) : Palette.blend(pal.onAccent, pal.onFocus, on);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(in);
        Shapes.shape(shape, scene.shape, cx, cy, side / 2 * (card ? 1 + .06f * on : 1));
        c.save();
        c.rotate(30 * on, cx, cy);
        c.drawPath(shape, paint);
        c.restore();
        float u = side * (card ? .41f : .36f) / 24;
        IconButton.icon(c, paint, r, scene.icon, cx - 12 * u, cy - 12 * u, u, ink);

        int text = card ? Palette.blend(pal.text, pal.onFocus, on) : pal.text;
        paint.setStyle(Paint.Style.FILL);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setColor(text);
        paint.setTypeface(ui.face(f ? 700 : 600));
        paint.setTextSize(ui.px(card ? 44 : 21));
        float y = cy + side / 2 + ui.px(card ? 72 : 27);
        c.drawText(TextUtils.ellipsize(scene.name, paint, w - ui.px(card ? 48 : 6), TextUtils.TruncateAt.END).toString(), cx, y, paint);
        if (!card || scene.line.isEmpty()) return;
        paint.setTypeface(ui.face(500));
        paint.setTextSize(ui.px(26));
        // Centred by its own alignment, so the paint goes back to starting at the left.
        paint.setTextAlign(Paint.Align.LEFT);
        int room = Math.round(w - ui.px(56));
        StaticLayout l = StaticLayout.Builder.obtain(scene.line, 0, scene.line.length(), paint, room)
                .setAlignment(Layout.Alignment.ALIGN_CENTER).setMaxLines(3).setEllipsize(TextUtils.TruncateAt.END).build();
        c.save();
        c.translate((w - room) / 2, y + ui.px(24));
        l.draw(c);
        c.restore();
    }
}
