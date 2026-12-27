package io.github.gionnio.plateahome;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** The panel on the right (quick, Network, Inputs) and what goes in it: rows and tiles, with a dot or a tick for their state. */
final class Sheet {
    final LinearLayout box;
    /** Chi prende il focus all'apertura; null = il primo elemento. */
    View first;
    /** As tall as what is in it, instead of the whole screen. */
    boolean wrap;
    private final Ui ui;
    private final Palette pal;

    Sheet(Context c, Ui ui, Palette pal, String title, String subtitle) {
        this(c, ui, pal);
        TextView t = ui.text(title, 50, pal.text, 700);
        t.setLetterSpacing(-0.02f);
        LinearLayout.LayoutParams tp = wrap();
        tp.leftMargin = tp.topMargin = ui.px(12);
        box.addView(t, tp);
        TextView s = ui.text(subtitle, 23, pal.sec, 500);
        LinearLayout.LayoutParams sp = wrap();
        sp.leftMargin = ui.px(12);
        sp.topMargin = ui.px(8);
        sp.bottomMargin = ui.px(26);
        box.addView(s, sp);
    }

    /** Pannello senza intestazione: la mette chi lo apre. */
    Sheet(Context c, Ui ui, Palette pal) {
        this.ui = ui;
        this.pal = pal;
        box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(ui.px(36), ui.px(36), ui.px(36), ui.px(36));
        box.setBackground(box(pal.surface, ui.px(60)));
    }

    static GradientDrawable box(int color, float radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(radius);
        return d;
    }

    void focusFirst() { (first != null ? first : box).requestFocus(View.FOCUS_DOWN); }

    FrameLayout.LayoutParams params() {
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(ui.px(660), wrap ? -2 : -1, Gravity.END);
        p.topMargin = ui.px(32);
        p.bottomMargin = ui.px(32);
        p.rightMargin = ui.px(40);
        return p;
    }

    static LinearLayout.LayoutParams wrap() { return new LinearLayout.LayoutParams(-2, -2); }

    TextView section(String label) {
        TextView v = ui.text(label, 21, pal.sec, 600);
        LinearLayout.LayoutParams p = wrap();
        p.leftMargin = ui.px(12);
        p.topMargin = ui.px(18);
        p.bottomMargin = ui.px(10);
        box.addView(v, p);
        return v;
    }

    /** Una riga selezionabile: titolo, sottotitolo, pallino di stato facoltativo (0 = nessuno). */
    Item row(String title, String sub, int dot, Runnable action) {
        Item it = new Item(box.getContext(), ui, pal, title, sub, dot, -1);
        it.setOnClickListener(v -> action.run());
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, ui.px(sub == null ? 76 : 98));
        p.bottomMargin = ui.px(8);
        box.addView(it, p);
        return it;
    }

    void spacer() {
        box.addView(new View(box.getContext()), new LinearLayout.LayoutParams(-1, 0, 1f));
    }

    /** Something to choose in the panel: an icon, a title, a line only when it says something. In focus it fills with the accent. */
    static final class Item extends LinearLayout {
        final TextView title, sub;
        private final Palette pal;
        private final Ui ui;
        private final GradientDrawable bg = new GradientDrawable();
        private final int dot, icon;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();
        /** On: a tick at the right end. */
        boolean active;
        private float left = 24;

        /** icon: one of IconButton's, or -1. dot: a colour for the state at the right end, or 0. */
        Item(Context c, Ui ui, Palette pal, String t, String s, int dot, int icon) {
            super(c);
            this.ui = ui; this.pal = pal; this.dot = dot; this.icon = icon;
            setOrientation(VERTICAL);
            setGravity(Gravity.CENTER_VERTICAL);
            setPadding(ui.px(icon < 0 ? 30 : 72), 0, ui.px(dot != 0 ? 60 : 20), 0);
            setFocusable(true);
            setFocusableInTouchMode(true);
            setWillNotDraw(false);
            bg.setCornerRadius(ui.px(30));
            setBackground(bg);
            title = ui.text(t, 25, pal.text, 600);
            addView(title, wrap());
            if (s != null) {
                sub = ui.text(s, 20, pal.sec, 500);
                LinearLayout.LayoutParams p = wrap();
                p.topMargin = ui.px(3);
                addView(sub, p);
            } else sub = null;
            paint(false);
        }

        /** The one that matters most in the panel: taller, fully round, larger text. */
        Item large(int height) {
            left = 40;
            setPadding(ui.px(98), 0, ui.px(40), 0);
            bg.setCornerRadius(ui.px(height / 2f));
            title.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, 30 * ui.s);
            title.setTypeface(ui.face(700));
            return this;
        }

        Item active(boolean on) {
            active = on;
            if (on) setPadding(getPaddingLeft(), 0, ui.px(62), 0);
            return this;
        }

        private void paint(boolean f) {
            bg.setColor(f ? pal.focus : pal.tile);
            title.setTextColor(f ? pal.onFocus : pal.text);
            if (sub != null) sub.setTextColor(f ? pal.onFocus : pal.sec);
        }

        @Override protected void onFocusChanged(boolean gained, int direction, android.graphics.Rect previous) {
            super.onFocusChanged(gained, direction, previous);
            paint(gained);
            invalidate();
        }

        @Override protected void onDraw(Canvas c) {
            super.onDraw(c);
            boolean f = isFocused();
            float cy = getHeight() / 2f;
            if (icon >= 0) {
                float u = ui.s * 32 / 24;
                IconButton.icon(c, paint, r, icon, ui.px(left), cy - 12 * u, u, f ? pal.onFocus : pal.text);
            }
            if (active) {
                float rad = ui.s * 17, cx = getWidth() - ui.s * 20 - rad, u = ui.s * 20 / 24;
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(f ? pal.onFocus : pal.accent);
                c.drawCircle(cx, cy, rad, paint);
                IconButton.icon(c, paint, r, IconButton.CHECK, cx - 12 * u, cy - 12 * u, u, f ? pal.focus : pal.onAccent);
            }
            if (dot == 0) return;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(dot);
            c.drawCircle(getWidth() - ui.px(34), cy, ui.px(7), paint);
        }
    }
}
