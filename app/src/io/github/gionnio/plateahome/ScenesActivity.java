package io.github.gionnio.plateahome;

import android.app.Activity;
import android.os.Bundle;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/** "What shall we do?": the config's scenes as large cards, and under them the TV's inputs. */
public final class ScenesActivity extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui ui = new Ui(this);
        Palette pal = Store.pal(this);
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(pal.ground);
        root.setClipChildren(false);

        TextView title = ui.text(getString(R.string.scenes_title), 92, pal.text, 600);
        title.setLetterSpacing(-0.03f);
        root.addView(title, ui.at(112, 72, -2, -2));
        root.addView(ui.text(getString(R.string.scenes_sub), 30, pal.sec, 400), ui.at(112, 188, -2, -2));

        List<Scenes.Scene> scenes = Scenes.of(this);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        View first = null;
        for (Scenes.Scene s : scenes) {
            SceneView v = new SceneView(this, ui, pal, s, true);
            v.setOnClickListener(x -> { KeyActivity.run(this, s.open); finish(); });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ui.px(400), ui.px(560));
            if (first == null) first = v; else lp.leftMargin = ui.px(32);
            row.addView(v, lp);
        }
        root.addView(row, ui.at(112, 272, -2, ui.px(560)));

        // The inputs with something on them, by name; the rest are in the Inputs panel.
        LinearLayout pill = new LinearLayout(this);
        pill.setOrientation(LinearLayout.HORIZONTAL);
        pill.setGravity(Gravity.CENTER_VERTICAL);
        pill.setPadding(ui.px(40), 0, ui.px(20), 0);
        pill.setBackground(Sheet.box(pal.surface, ui.px(60)));
        pill.addView(ui.text(getString(R.string.inputs), 28, pal.text, 600), new LinearLayout.LayoutParams(0, -2, 1f));
        int shown = 0;
        for (Panels.Input in : Panels.inputs(this)) {
            if (shown == 5 || !in.connected && !in.standby) continue;
            Pill p = new Pill(ui, pal, in.name.equals(in.port) ? in.name : in.name + " · " + in.port);
            p.setOnClickListener(v -> { Panels.switchTo(this, in, Config.get(this).liveTv); finish(); });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, ui.px(80));
            lp.leftMargin = ui.px(14);
            pill.addView(p, lp);
            shown++;
        }
        if (shown > 0) {
            FrameLayout.LayoutParams pp = new FrameLayout.LayoutParams(-1, ui.px(120), Gravity.TOP);
            pp.leftMargin = pp.rightMargin = ui.px(112);
            pp.topMargin = ui.px(884);
            root.addView(pill, pp);
        }
        setContentView(root);
        final View f = first;
        if (f != null) f.post(f::requestFocus);
    }

    /** A rounded button with only text. */
    private static final class Pill extends TextView {
        private final Palette pal;
        private final int px;

        Pill(Ui ui, Palette pal, String label) {
            super(ui.context);
            this.pal = pal;
            px = ui.px(40);
            setText(label);
            setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, 26 * ui.s);
            setTypeface(ui.face(600));
            setIncludeFontPadding(false);
            setSingleLine(true);
            setMaxWidth(ui.px(420));
            setEllipsize(android.text.TextUtils.TruncateAt.END);
            setGravity(Gravity.CENTER);
            setPadding(ui.px(32), 0, ui.px(32), 0);
            setFocusable(true);
            setFocusableInTouchMode(true);
            paint(false);
        }

        private void paint(boolean f) {
            setBackground(Sheet.box(f ? pal.focus : pal.tile, px));
            setTextColor(f ? pal.onFocus : pal.text);
        }

        @Override protected void onFocusChanged(boolean gained, int direction, android.graphics.Rect previous) {
            super.onFocusChanged(gained, direction, previous);
            paint(gained);
        }
    }

    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        KeyService.ownFocus(this, focused);
    }

    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        return KeyActivity.handle(this, e) || super.dispatchKeyEvent(e);
    }
}
