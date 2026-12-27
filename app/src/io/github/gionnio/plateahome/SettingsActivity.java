package io.github.gionnio.plateahome;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.ResolveInfo;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** The launcher's settings: the list on the right, on the left what the one in focus does. Colours are picked there, live. */
public final class SettingsActivity extends Activity {
    private Ui ui;
    private Palette pal;
    private FrameLayout root;
    private TextView bigTitle, bigText;
    private LinearLayout colors, list, seeds;
    private final GradientDrawable seedBox = new GradientDrawable();
    private Follow follow;
    private final List<Row> rows = new ArrayList<>();
    /** The Colour row: Back from the colours returns to it. */
    private Row colorRow, updateRow;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        ui = new Ui(this);
        pal = Store.pal(this);
        root = new FrameLayout(this);

        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        left.setClipChildren(false);
        bigTitle = ui.text("", 92, pal.text, 600);
        bigTitle.setLetterSpacing(-0.03f);
        bigText = ui.text("", 30, pal.sec, 400);
        bigText.setSingleLine(false);
        bigText.setMaxLines(9);
        bigText.setLineSpacing(0, 1.2f);
        left.addView(bigTitle, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout.LayoutParams xp = new LinearLayout.LayoutParams(-1, -2);
        xp.topMargin = ui.px(24);
        left.addView(bigText, xp);

        colors = new LinearLayout(this);
        colors.setOrientation(LinearLayout.VERTICAL);
        colors.setClipChildren(false);
        seeds = new LinearLayout(this);
        seeds.setOrientation(LinearLayout.HORIZONTAL);
        seeds.setPadding(ui.px(28), ui.px(24), ui.px(28), ui.px(24));
        seedBox.setCornerRadius(ui.px(52));
        seeds.setBackground(seedBox);
        for (String name : Palette.COLORS) seeds.addView(new Seed(name), new LinearLayout.LayoutParams(0, ui.px(174), 1f));
        colors.addView(seeds, new LinearLayout.LayoutParams(-1, -2));
        follow = new Follow();
        LinearLayout.LayoutParams fp = new LinearLayout.LayoutParams(-1, ui.px(128));
        fp.topMargin = ui.px(26);
        colors.addView(follow, fp);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, -2);
        cp.topMargin = ui.px(44);
        left.addView(colors, cp);
        root.addView(left, ui.at(112, 108, ui.px(780), -2));

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(0, ui.px(108), 0, ui.px(108));
        scroll.addView(list);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ui.px(800), -1, Gravity.TOP | Gravity.END);
        lp.rightMargin = ui.px(112);
        root.addView(scroll, lp);
        setContentView(root);
        tint();
    }

    @Override protected void onResume() {
        super.onResume();
        Update.listen(() -> updateRow.say(updateValue(), updateText()));
        fill();
    }

    @Override protected void onPause() {
        super.onPause();
        Update.listen(null);
    }

    /** Everything on the page in the palette of the moment. */
    private void tint() {
        root.setBackgroundColor(pal.ground);
        bigTitle.setTextColor(pal.text);
        bigText.setTextColor(pal.sec);
        seedBox.setColor(pal.surface);
        for (int i = 0; i < seeds.getChildCount(); i++) seeds.getChildAt(i).invalidate();
        follow.paint();
        for (Row r : rows) r.paint();
    }

    private void fill() {
        boolean opening = rows.isEmpty();
        int focus = Math.max(0, rows.indexOf(getCurrentFocus()));
        boolean inColors = getCurrentFocus() instanceof Seed || getCurrentFocus() == follow;
        rows.clear();
        list.removeAllViews();
        List<Apps.App> apps = Apps.load(this);
        int dock = 0;
        for (String p : Store.dock(this)) if (Apps.find(apps, p) != null) dock++;
        String dream = Settings.Secure.getString(getContentResolver(), "screensaver_components");
        boolean sipario = dream != null && dream.startsWith(getPackageName());
        ResolveInfo home = getPackageManager().resolveActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0);
        boolean isHome = home != null && home.activityInfo != null && getPackageName().equals(home.activityInfo.packageName);
        String version;
        try { version = getPackageManager().getPackageInfo(getPackageName(), 0).versionName; } catch (Exception e) { version = "?"; }

        colorRow = row(IconButton.PICTURE, R.string.color, colorLabel(Store.color(this)), getString(R.string.color_text),
                () -> current().requestFocus());
        int mode = Store.mode(this);
        String modeText = getString(R.string.mode_text);
        if (mode == Store.SUN) {
            int[] sun = Daylight.today(System.currentTimeMillis());
            modeText = getString(R.string.mode_sun_text, Daylight.hhmm(sun[0]), Daylight.hhmm(sun[1]));
        }
        row(IconButton.SCREENSAVER, R.string.mode, getString(mode == Store.SUN ? R.string.mode_sun : mode == Store.LIGHT ? R.string.mode_light : R.string.mode_dark),
                modeText, () -> {
                    Store.setMode(this, (Store.mode(this) + 1) % 3);
                    pal.set(Store.pal(this));
                    tint();
                    fill();
                });
        row(IconButton.LAUNCHER, R.string.dock_apps, String.valueOf(dock), getString(R.string.dock_apps_text),
                () -> startActivity(new Intent(this, AppsActivity.class)));
        row(IconButton.LAUNCHER, R.string.hidden_apps, String.valueOf(Store.hidden(this).size()), getString(R.string.hidden_apps_text),
                () -> startActivity(new Intent(this, AppsActivity.class)));
        row(IconButton.LAUNCHER, R.string.folders, onOff(Folders.on(this)), getString(R.string.folders_text),
                () -> { Folders.setOn(this, !Folders.on(this)); fill(); });
        if (Apps.find(apps, Resume.PLATEA) != null)
            row(IconButton.PLAY, R.string.resume_setting, onOff(Store.resume(this)), getString(R.string.resume_text),
                    () -> { Store.setResume(this, !Store.resume(this)); fill(); });
        List<Scenes.Scene> scenes = Scenes.of(this);
        if (!scenes.isEmpty()) {
            StringBuilder names = new StringBuilder();
            for (Scenes.Scene s : scenes) names.append(names.length() == 0 ? "" : ", ").append(s.name);
            row(IconButton.SCENES, R.string.scenes, String.valueOf(scenes.size()), getString(R.string.scenes_text, names),
                    () -> startActivity(new Intent(this, ScenesActivity.class)));
        }
        row(IconButton.INPUTS, R.string.screensaver, sipario ? getString(R.string.sipario) : getString(R.string.state_off), getString(R.string.sipario_text),
                () -> Apps.action(this, Settings.ACTION_DREAM_SETTINGS, Settings.ACTION_SETTINGS));
        Map<Integer, String> keys = Config.get(this).keys;
        if (!keys.isEmpty())
            row(IconButton.SETTINGS, R.string.remote_keys, String.valueOf(keys.size()), getString(R.string.remote_keys_text, keyNames(keys, apps)), () -> { });
        row(IconButton.ACCESSIBILITY, R.string.animations, getString(Store.reducedMotion(this) ? R.string.anim_reduced : R.string.anim_normal), getString(R.string.anim_text),
                () -> { Store.setReducedMotion(this, !Store.reducedMotion(this)); fill(); });
        row(IconButton.INPUTS, R.string.default_home, isHome ? "Platea Home" : getString(R.string.another_app), getString(R.string.default_home_text),
                () -> Apps.action(this, Settings.ACTION_HOME_SETTINGS, Settings.ACTION_SETTINGS));
        updateRow = row(IconButton.CHECK, R.string.updates, updateValue(), updateText(), this::update);
        row(IconButton.CHECK, R.string.auto_updates, onOff(Update.automatic(this)), getString(R.string.auto_updates_text),
                () -> { Update.setAutomatic(this, !Update.automatic(this)); fill(); });
        row(IconButton.CHECK, R.string.about, version, getString(R.string.about_text, version), () -> { });
        for (int i = 0; i < rows.size(); i++) rows.get(i).ends(i == 0, i == rows.size() - 1);
        // With an update waiting the page opens on it, further down the list.
        if (opening && Update.waiting(this) != null) focus = rows.indexOf(updateRow);
        if (!inColors) rows.get(Math.min(focus, rows.size() - 1)).requestFocus();
    }

    /** Found already: install it. Otherwise look. */
    private void update() {
        if (Update.waiting(this) != null && Update.state() != Update.OTHER_KEY) Update.install(this);
        else Update.check(this, true, null);
    }

    private String updateValue() {
        String next = Update.waiting(this);
        switch (Update.state()) {
            case Update.CHECKING: return getString(R.string.update_checking);
            case Update.DOWNLOADING: return getString(R.string.update_downloading, Update.percent());
            case Update.INSTALLING: return getString(R.string.update_installing);
            case Update.FAILED: return getString(R.string.update_failed);
            case Update.OTHER_KEY: return getString(R.string.update_by_hand);
            default: return next != null ? getString(R.string.update_available, next)
                    : Update.state() == Update.CURRENT ? getString(R.string.update_none) : getString(R.string.update_look);
        }
    }

    private String updateText() {
        return Update.state() == Update.OTHER_KEY ? getString(R.string.update_other_key)
                : Update.state() == Update.FAILED ? getString(R.string.update_failed_text)
                : getString(Update.waiting(this) != null ? R.string.update_install_text : R.string.update_look_text);
    }

    /** What the remote's extra buttons open, in the config's order, each thing once. */
    private String keyNames(Map<Integer, String> keys, List<Apps.App> apps) {
        List<String> out = new ArrayList<>();
        for (String target : keys.values()) {
            Apps.App a = Apps.find(apps, target.contains("://") ? android.net.Uri.parse(target).getHost() : target);
            String n = a != null ? a.label : "quick".equals(target) ? getString(R.string.quick_settings)
                    : "settings".equals(target) ? getString(R.string.tv_settings) : "apps".equals(target) ? getString(R.string.all_apps)
                    : "scenes".equals(target) ? getString(R.string.scenes) : null;
            if (n != null && !out.contains(n)) out.add(n);
        }
        return android.text.TextUtils.join(", ", out);
    }

    private String onOff(boolean on) { return getString(on ? R.string.state_on : R.string.state_off); }

    private String colorLabel(String color) {
        switch (color) {
            case "Salvia": return getString(R.string.color_salvia);
            case "Oceano": return getString(R.string.color_oceano);
            case "Corallo": return getString(R.string.color_corallo);
            case "Ametista": return getString(R.string.color_ametista);
            default: return getString(R.string.color_grafite);
        }
    }

    private View current() {
        String now = Store.color(this);
        for (int i = 0; i < Palette.COLORS.length; i++) if (Palette.COLORS[i].equals(now)) return seeds.getChildAt(i);
        return seeds.getChildAt(0);
    }

    private Row row(int icon, int title, String value, String text, Runnable action) {
        Row r = new Row(icon, getString(title), value, text);
        r.setOnClickListener(v -> action.run());
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, ui.px(88));
        p.bottomMargin = ui.px(6);
        list.addView(r, p);
        rows.add(r);
        return r;
    }

    /** A setting: icon, name and its value. The first and the last of the list have round ends, and so has the one in focus. */
    private final class Row extends LinearLayout {
        private final TextView name, value;
        private final String title;
        private String text;
        private final int icon;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();
        private final GradientDrawable bg = new GradientDrawable();
        private boolean first, last;

        Row(int icon, String title, String v, String text) {
            super(SettingsActivity.this);
            this.icon = icon; this.title = title; this.text = text;
            setGravity(Gravity.CENTER_VERTICAL);
            setPadding(ui.px(86), 0, ui.px(34), 0);
            setFocusable(true);
            setFocusableInTouchMode(true);
            setWillNotDraw(false);
            setBackground(bg);
            name = ui.text(title, 28, pal.text, 600);
            value = ui.text(v, 25, pal.sec, 500);
            value.setGravity(Gravity.END);
            value.setMaxWidth(ui.px(320));
            addView(name, new LayoutParams(0, -2, 1f));
            addView(value, new LayoutParams(-2, -2));
        }

        /** A new value and text, while it is on screen. */
        void say(String v, String t) {
            value.setText(v);
            text = t;
            if (isFocused()) bigText.setText(t);
        }

        void ends(boolean first, boolean last) { this.first = first; this.last = last; paint(); }

        void paint() {
            boolean f = isFocused();
            float in = ui.px(12), out = ui.px(36), all = ui.px(44), top = f ? all : first ? out : in, bottom = f ? all : last ? out : in;
            bg.setCornerRadii(new float[]{top, top, top, top, bottom, bottom, bottom, bottom});
            bg.setColor(f ? pal.focus : pal.surface);
            name.setTextColor(f ? pal.onFocus : pal.text);
            value.setTextColor(f ? pal.onFocus : pal.sec);
            invalidate();
        }

        @Override protected void onFocusChanged(boolean gained, int direction, android.graphics.Rect previous) {
            super.onFocusChanged(gained, direction, previous);
            paint();
            if (gained) {
                bigTitle.setText(title);
                ui.fit(bigTitle, 92, 60, 770);
                bigText.setText(text);
                colors.setVisibility(this == colorRow || colorRow == null ? VISIBLE : GONE);
            }
        }

        @Override protected void onDraw(Canvas c) {
            super.onDraw(c);
            float u = ui.s * 30 / 24;
            IconButton.icon(c, paint, r, icon, ui.px(34), getHeight() / 2f - 12 * u, u, isFocused() ? pal.onFocus : pal.text);
        }
    }

    /** One of the five colours, half accent and half container. Moving onto it is choosing it. */
    private final class Seed extends View {
        private final String color;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();
        private final android.graphics.Path path = new android.graphics.Path();

        Seed(String color) {
            super(SettingsActivity.this);
            this.color = color;
            setFocusable(true);
            setFocusableInTouchMode(true);
            setContentDescription(colorLabel(color));
        }

        @Override protected void onFocusChanged(boolean gained, int direction, android.graphics.Rect previous) {
            super.onFocusChanged(gained, direction, previous);
            invalidate();
            if (!gained || Store.color(SettingsActivity.this).equals(color)) return;
            Store.setColor(SettingsActivity.this, color);
            pal.set(Store.pal(SettingsActivity.this));
            colorRow.value.setText(colorLabel(color));
            tint();
        }

        @Override protected void onDraw(Canvas c) {
            Palette p = Palette.of(Store.shade(SettingsActivity.this, color));
            boolean chosen = Store.color(SettingsActivity.this).equals(color);
            float side = ui.s * 108, x = (getWidth() - side) / 2, y = ui.s * 12, rad = chosen ? ui.s * 34 : side / 2;
            paint.setStyle(Paint.Style.FILL);
            r.set(x, y, x + side, y + side);
            path.rewind();
            path.addRoundRect(r, rad, rad, android.graphics.Path.Direction.CW);
            c.save();
            c.clipPath(path);
            paint.setColor(p.focus);
            c.drawRect(x, y, x + side, y + side / 2, paint);
            paint.setColor(p.accent);
            c.drawRect(x, y + side / 2, x + side, y + side, paint);
            c.restore();
            if (isFocused()) {
                float out = ui.s * 7.5f;
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(ui.s * 5);
                paint.setColor(pal.focus);
                r.set(x - out, y - out, x + side + out, y + side + out);
                c.drawRoundRect(r, rad + out, rad + out, paint);
            }
            paint.setStyle(Paint.Style.FILL);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTypeface(ui.face(chosen ? 700 : 500));
            paint.setTextSize(ui.px(24));
            paint.setColor(pal.text);
            c.drawText(colorLabel(color), getWidth() / 2f, y + side + ui.s * 44, paint);
        }
    }

    /** "Follow the app", with a switch. */
    private final class Follow extends LinearLayout {
        private final TextView name, sub;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final GradientDrawable bg = new GradientDrawable();

        Follow() {
            super(SettingsActivity.this);
            setOrientation(VERTICAL);
            setGravity(Gravity.CENTER_VERTICAL);
            setPadding(ui.px(36), 0, ui.px(160), 0);
            setFocusable(true);
            setFocusableInTouchMode(true);
            setWillNotDraw(false);
            bg.setCornerRadius(ui.px(52));
            setBackground(bg);
            name = ui.text(getString(R.string.follow), 28, pal.text, 600);
            sub = ui.text(getString(R.string.follow_text), 24, pal.sec, 500);
            addView(name, Sheet.wrap());
            LayoutParams p = Sheet.wrap();
            p.topMargin = ui.px(6);
            addView(sub, p);
            setOnClickListener(v -> { Store.setFollow(SettingsActivity.this, !Store.follow(SettingsActivity.this)); paint(); });
        }

        void paint() {
            boolean f = isFocused();
            bg.setColor(f ? pal.focus : pal.surface);
            name.setTextColor(f ? pal.onFocus : pal.text);
            sub.setTextColor(f ? pal.onFocus : pal.sec);
            invalidate();
        }

        @Override protected void onFocusChanged(boolean gained, int direction, android.graphics.Rect previous) {
            super.onFocusChanged(gained, direction, previous);
            paint();
        }

        @Override protected void onDraw(Canvas c) {
            super.onDraw(c);
            boolean on = Store.follow(SettingsActivity.this), f = isFocused();
            float w = ui.s * 104, h = ui.s * 60, x = getWidth() - ui.s * 34 - w, y = (getHeight() - h) / 2;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(on ? f ? pal.onFocus : pal.focus : f ? Palette.blend(pal.focus, pal.onFocus, .25f) : pal.tile);
            c.drawRoundRect(x, y, x + w, y + h, h / 2, h / 2, paint);
            paint.setColor(on ? f ? pal.focus : pal.onFocus : f ? pal.onFocus : pal.sec);
            c.drawCircle(on ? x + w - h / 2 : x + h / 2, y + h / 2, ui.s * 22, paint);
        }
    }

    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        KeyService.ownFocus(this, focused);
    }

    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        if (KeyActivity.handle(this, e)) return true;
        View f = getCurrentFocus();
        if (f instanceof Seed || f == follow) {
            int code = e.getKeyCode();
            boolean ok = code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_ENTER;
            boolean right = code == KeyEvent.KEYCODE_DPAD_RIGHT && (f == follow || f == seeds.getChildAt(seeds.getChildCount() - 1));
            // From the colours, Back, OK on one and Right past the last go to the row they belong to.
            if (code == KeyEvent.KEYCODE_BACK || right || ok && f != follow) {
                if (e.getAction() == (right ? KeyEvent.ACTION_DOWN : KeyEvent.ACTION_UP)) colorRow.requestFocus();
                return true;
            }
        } else if (f instanceof Row && f != colorRow && e.getKeyCode() == KeyEvent.KEYCODE_DPAD_LEFT) return true;
        else if (f == colorRow && f != null && e.getKeyCode() == KeyEvent.KEYCODE_DPAD_LEFT) {
            if (e.getAction() == KeyEvent.ACTION_DOWN) current().requestFocus();
            return true;
        }
        return super.dispatchKeyEvent(e);
    }
}
