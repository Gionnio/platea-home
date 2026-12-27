package io.github.gionnio.plateahome;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * Sipario: on black, a large flower that turns slowly around the time, the date and what waits on Platea. Everything
 * moves a little each minute, so as not to mark the panel.
 */
final class SiparioView extends FrameLayout {
    private final TextView weekday, day, waiting, title, left;
    private final FlowerClock flower;
    private final LinearLayout side, next;
    private final Wave wave;
    private final Ui ui;
    private final Palette pal;
    private final Random random = new Random();
    private float done;
    private final BroadcastReceiver tick = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { update(true); }
    };

    SiparioView(Context c) {
        super(c);
        ui = new Ui(c);
        String own = Config.get(c).siparioPalette;
        pal = "Nero".equals(own) ? Palette.onBlack(Store.color(c)) : Palette.of(own);
        setBackgroundColor(pal.ground);

        flower = new FlowerClock(c, ui, pal, true);
        addView(flower, ui.at(190, 150, ui.px(780), ui.px(780)));

        side = new LinearLayout(c);
        side.setOrientation(LinearLayout.VERTICAL);
        weekday = add(side, "", 38, pal.sec, 500, 0);
        day = add(side, "", 84, pal.text, 600, 4);
        day.setLetterSpacing(-0.02f);
        next = new LinearLayout(c);
        next.setOrientation(LinearLayout.VERTICAL);
        waiting = add(next, c.getString(R.string.waits_on_platea), 28, pal.sec, 500, 0);
        title = add(next, "", 42, pal.text, 600, 10);
        wave = new Wave(c);
        LinearLayout.LayoutParams wp = new LinearLayout.LayoutParams(ui.px(520), ui.px(28));
        wp.topMargin = wp.bottomMargin = ui.px(14);
        next.addView(wave, wp);
        left = add(next, "", 26, pal.sec, 400, 0);
        LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(-1, -2);
        np.topMargin = ui.px(56);
        side.addView(next, np);
        next.setVisibility(GONE);
        FrameLayout.LayoutParams sp = ui.at(1120, 0, ui.px(640), -2);
        sp.gravity = android.view.Gravity.CENTER_VERTICAL | android.view.Gravity.START;
        addView(side, sp);
    }

    private TextView add(LinearLayout to, String text, float size, int color, int weight, float top) {
        TextView t = ui.text(text, size, color, weight);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = ui.px(top);
        to.addView(t, p);
        return t;
    }

    private final class Wave extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();

        Wave(Context c) { super(c); }

        @Override protected void onDraw(Canvas c) {
            Shapes.wave(c, paint, path, ui, 0, getHeight() / 2f, getWidth(), done, pal.focus, pal.tile);
        }
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        getContext().registerReceiver(tick, new IntentFilter(Intent.ACTION_TIME_TICK));
        update(false);
        Resume.load(getContext(), this::waiting);
    }

    private void waiting(List<Resume.Item> items) {
        next.setVisibility(items.isEmpty() ? GONE : VISIBLE);
        if (items.isEmpty()) return;
        Resume.Item i = items.get(0);
        title.setText(i.title);
        left.setText(i.line(getContext()));
        done = i.done();
        wave.invalidate();
    }

    @Override protected void onDetachedFromWindow() {
        try { getContext().unregisterReceiver(tick); } catch (IllegalArgumentException ignored) { }
        super.onDetachedFromWindow();
    }

    private void update(boolean drift) {
        flower.update();
        Locale l = Locale.getDefault();
        String w = new SimpleDateFormat("EEEE", l).format(new Date());
        weekday.setText(w.isEmpty() ? w : w.substring(0, 1).toUpperCase(l) + w.substring(1));
        day.setText(new SimpleDateFormat(getContext().getString(R.string.day_pattern), l).format(new Date()));
        if (!drift) return;
        move(flower, 140, 220);
        move(side, 160, 300);
    }

    private void move(View v, float w, float h) {
        v.animate().translationX((random.nextFloat() - 0.5f) * ui.px(w)).translationY((random.nextFloat() - 0.5f) * ui.px(h))
                .setDuration(4000).start();
    }
}
