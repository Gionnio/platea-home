package io.github.gionnio.plateahome;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Home: the date and three buttons, the app in focus written large, the dock with 6 apps and a row of round icons with
 * the other apps, the TV's settings and "All apps". On the right a flower with the time or, on Platea, what there is to
 * go on watching. No network, no background pictures.
 */
public final class MainActivity extends Activity implements TileView.Listener, Panels.Host {
    static final String EXTRA_PLACE = "io.github.gionnio.plateahome.PLACE";
    private static final int DOCK = 6, ROW = 6;
    private static final float LEFT = 112, ICON = 118, CELL = 212;

    private Ui ui;
    private Palette pal;
    private List<Apps.App> apps = new ArrayList<>();
    private final List<String> dock = new ArrayList<>();

    private TextView clock, date, eyebrow, name, line;
    private LinearLayout dockRow, moreRow, cards;
    private FlowerClock flower;
    private IconButton quick;
    private final ResumeCard[] resume = new ResumeCard[2];
    private final GradientDrawable dockBox = new GradientDrawable(), chipBox = new GradientDrawable();
    /** The names under the round icons, in the order of rowTiles. */
    private final List<TextView> names = new ArrayList<>();
    /** The dock tile the right side of the screen is about: the cards belong to Platea's. */
    private boolean onPlatea;
    private ValueAnimator tinting;
    private android.database.ContentObserver watcher;
    private final List<TileView> dockTiles = new ArrayList<>(), rowTiles = new ArrayList<>();

    private int moving = -1;
    /** App appena aggiunta al dock e in modalità Sposta: confermata, esce dalle nascoste. */
    private String adding;
    /** App da mettere nel dock pieno (modalità Sostituisci) e la posizione scelta. */
    private String placing;
    private int placeSlot = -1;
    /** App arrivata dalla pagina App con "Aggiungi al dock" / "Sostituisci nel dock", da piazzare dopo il reload. */
    private String pendingPlace;
    private List<String> movingBackup;
    private boolean longFired;
    private PopupWindow menu;
    private boolean receiversOn;
    private FrameLayout screen, home;
    private View sheet;
    private View beforeSheet;
    private String paletteName;
    private boolean following;
    private Map<String, List<String>> folders = new LinkedHashMap<>();
    /** La cartella aperta sopra la Home, le sue tessere e la tessera da cui la si è aperta. */
    private FrameLayout folderPanel;
    private String openKey;
    private final List<TileView> folderTiles = new ArrayList<>();
    private View beforeFolder;

    private final BroadcastReceiver tick = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            updateClock();
            // Palette automatica: cambia all'alba e al tramonto, ma solo se nessuno sta usando la Home da un minuto.
            if (!Store.effective(MainActivity.this).equals(paletteName) && idle()) recreate();
        }
    };
    private final BroadcastReceiver packages = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { reload(); }
    };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        ui = new Ui(this);
        paletteName = Store.effective(this);
        shown = paletteName;
        pal = Palette.of(paletteName);
        following = Store.follow(this);
        build();
    }

    private void build() {
        screen = new FrameLayout(this);
        FrameLayout root = new FrameLayout(this);
        home = root;
        root.setClipChildren(false);
        root.setClipToPadding(false);

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        // La data poggia sulla stessa linea di base delle cifre dell'ora (non centrata, non in fondo al riquadro).
        head.setBaselineAligned(true);
        clock = ui.text("", 40, pal.text, 600);
        clock.setPadding(0, 0, ui.px(18), 0);
        date = ui.text("", 26, pal.sec, 500);
        head.addView(clock);
        head.addView(date);

        // Ora e pulsanti nella stessa riga, centrati sulla stessa linea orizzontale.
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setBaselineAligned(false);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.addView(head, new LinearLayout.LayoutParams(-2, -2));
        bar.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
        boolean scenes = !Scenes.of(this).isEmpty();
        IconButton first = new IconButton(this, ui, pal, scenes ? IconButton.SCENES : IconButton.INPUTS,
                getString(scenes ? R.string.scenes : R.string.inputs), IconButton.FIRST);
        IconButton net = new IconButton(this, ui, pal, IconButton.NETWORK, getString(R.string.network), IconButton.MIDDLE);
        quick = new IconButton(this, ui, pal, IconButton.TUNE, getString(R.string.quick_settings), IconButton.LAST);
        first.setOnClickListener(v -> { if (scenes) startActivity(new Intent(this, ScenesActivity.class)); else openInputs(); });
        net.setOnClickListener(v -> openNetwork());
        quick.setOnClickListener(v -> openSheet(Panels.quick(this, ui, pal, this)));
        for (IconButton btn : new IconButton[]{first, net, quick}) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ui.px(84), ui.px(64));
            if (btn != first) lp.leftMargin = ui.px(4);
            bar.addView(btn, lp);
        }
        FrameLayout.LayoutParams barp = new FrameLayout.LayoutParams(-1, ui.px(64), Gravity.TOP | Gravity.START);
        barp.leftMargin = barp.rightMargin = ui.px(LEFT);
        barp.topMargin = ui.px(48);
        root.addView(bar, barp);

        LinearLayout shelf = new LinearLayout(this);
        shelf.setOrientation(LinearLayout.VERTICAL);
        eyebrow = ui.text("", 24, pal.onChip, 600);
        eyebrow.setPadding(ui.px(20), ui.px(10), ui.px(20), ui.px(10));
        chipBox.setCornerRadius(ui.px(14));
        eyebrow.setBackground(chipBox);
        name = ui.text("", TITLE, pal.text, 600);
        name.setLetterSpacing(-0.03f);
        name.setGravity(Gravity.CENTER_VERTICAL);
        line = ui.text("", 31, pal.sec, 400);
        shelf.addView(eyebrow, new LinearLayout.LayoutParams(-2, -2));
        LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(-1, ui.px(114));
        np.topMargin = ui.px(12);
        shelf.addView(name, np);
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(-1, -2);
        lp2.topMargin = ui.px(8);
        shelf.addView(line, lp2);
        root.addView(shelf, ui.at(LEFT, 208, ui.px(WIDE_SHELF), -2));

        flower = new FlowerClock(this, ui, pal, false);
        FrameLayout.LayoutParams fp = new FrameLayout.LayoutParams(ui.px(292), ui.px(292), Gravity.TOP | Gravity.END);
        fp.topMargin = ui.px(172);
        fp.rightMargin = ui.px(LEFT);
        root.addView(flower, fp);
        cards = new LinearLayout(this);
        cards.setOrientation(LinearLayout.HORIZONTAL);
        cards.setClipChildren(false);
        for (int i = 0; i < resume.length; i++) {
            final ResumeCard card = resume[i] = new ResumeCard(this, ui, pal, i == 0);
            card.setOnClickListener(v -> card.item.open(this));
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(ui.px(i == 0 ? 500 : 340), ui.px(292));
            if (i > 0) cp.leftMargin = ui.px(24);
            cards.addView(card, cp);
        }
        cards.setVisibility(View.GONE);
        FrameLayout.LayoutParams cp = new FrameLayout.LayoutParams(-2, ui.px(292), Gravity.TOP | Gravity.END);
        cp.topMargin = ui.px(172);
        cp.rightMargin = ui.px(LEFT);
        root.addView(cards, cp);

        dockRow = row();
        dockRow.setPadding(ui.px(26), ui.px(26), ui.px(26), ui.px(26));
        dockBox.setCornerRadius(ui.px(56));
        dockRow.setBackground(dockBox);
        FrameLayout.LayoutParams dp = new FrameLayout.LayoutParams(-1, ui.px(200), Gravity.TOP);
        dp.leftMargin = dp.rightMargin = ui.px(LEFT);
        dp.topMargin = ui.px(528);
        root.addView(dockRow, dp);
        // Six tiles fill the dock: 1696 less the padding, in 6 widths of 250 and 5 gaps.
        for (int i = 0; i < DOCK; i++) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ui.px(250), ui.px(148));
            if (i > 0) lp.leftMargin = ui.px(28.8f);
            TileView t = tile(TileView.WIDE);
            dockRow.addView(t, lp);
            dockTiles.add(t);
        }

        moreRow = row();
        FrameLayout.LayoutParams mp = new FrameLayout.LayoutParams(-1, -2, Gravity.TOP);
        // Eight cells are as wide as the dock.
        mp.leftMargin = mp.rightMargin = ui.px(LEFT);
        mp.topMargin = ui.px(806);
        root.addView(moreRow, mp);
        for (int i = 0; i < ROW + 2; i++) {
            LinearLayout cell = new LinearLayout(this);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER_HORIZONTAL);
            cell.setClipChildren(false);
            TileView t = tile(TileView.ROUND);
            cell.addView(t, new LinearLayout.LayoutParams(ui.px(ICON), ui.px(ICON)));
            TextView l = ui.text("", 25, pal.text, 500);
            l.setGravity(Gravity.CENTER_HORIZONTAL);
            l.setPadding(ui.px(8), 0, ui.px(8), 0);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.topMargin = ui.px(18);
            cell.addView(l, lp);
            moreRow.addView(cell, new LinearLayout.LayoutParams(ui.px(CELL), -2));
            rowTiles.add(t);
            names.add(l);
        }

        screen.setClipChildren(false);
        screen.addView(root, new FrameLayout.LayoutParams(-1, -1));
        tint();
        setContentView(screen);
    }

    /** With the cards on the right the name has less room than beside the flower. */
    /** 45 sp, "display medium" in Material 3: at the usual TV density one sp is two of our pixels. */
    private static final float TITLE = 90;
    private static final float WIDE_SHELF = 1340, NARROW_SHELF = 780;

    // ---- colore ------------------------------------------------------------------------------

    /** Gives the views that hold a colour of their own the palette's, and redraws the ones that read it while drawing. */
    private void tint() {
        screen.setBackgroundColor(pal.ground);
        dockBox.setColor(pal.surface);
        chipBox.setColor(pal.chip);
        eyebrow.setTextColor(pal.onChip);
        for (TextView t : new TextView[]{clock, name}) t.setTextColor(pal.text);
        for (TextView t : new TextView[]{date, line}) t.setTextColor(pal.sec);
        for (int i = 0; i < names.size(); i++) names.get(i).setTextColor(rowTiles.get(i).isFocused() ? pal.focus : pal.text);
        redraw(home);
    }

    private static void redraw(View v) {
        v.invalidate();
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) redraw(((ViewGroup) v).getChildAt(i));
    }

    /** "Follow the app": Home takes on the colour of the app in focus. */
    private void follow(TileView t) {
        if (!Store.follow(this)) return;
        String color = Store.shade(this, t.app == null ? Store.color(this) : t.app.color());
        if (color.equals(shown)) return;
        shown = color;
        if (tinting != null) tinting.cancel();
        Palette to = Palette.of(color);
        if (Store.reducedMotion(this)) { pal.set(to); tint(); return; }
        Palette from = Palette.of(color);
        from.set(pal);
        tinting = ValueAnimator.ofFloat(0, 1);
        tinting.setDuration(320);
        tinting.addUpdateListener(v -> { pal.mix(from, to, (float) v.getAnimatedValue()); tint(); });
        tinting.start();
    }

    /** The palette on screen, by name: the chosen one, or the focused app's with "Follow the app". */
    private String shown;

    // ---- pannelli laterali -------------------------------------------------------------------

    private void openSheet(Sheet s) {
        if (sheet != null) screen.removeView(sheet);
        else beforeSheet = getCurrentFocus();
        sheet = s.box;
        final View opened = sheet;
        screen.addView(sheet, s.params());
        home.setAlpha(0.28f);
        home.setDescendantFocusability(android.view.ViewGroup.FOCUS_BLOCK_DESCENDANTS);
        sheet.post(() -> { if (sheet == opened) s.focusFirst(); });
    }

    @Override public void close() {
        if (sheet == null) return;
        screen.removeView(sheet);
        sheet = null;
        home.setAlpha(1f);
        home.setDescendantFocusability(android.view.ViewGroup.FOCUS_AFTER_DESCENDANTS);
        if (beforeSheet != null) beforeSheet.requestFocus();
    }

    @Override public void openNetwork() { openSheet(Panels.network(this, ui, pal)); }

    @Override public void openInputs() { openSheet(Panels.inputs(this, ui, pal, Config.get(this).liveTv, this)); }

    @Override public void openScene(String target) { close(); KeyActivity.run(this, target); }

    private LinearLayout row() {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setClipChildren(false);
        r.setClipToPadding(false);
        return r;
    }

    private TileView tile(int form) {
        TileView t = new TileView(this, ui, pal, form);
        t.setId(View.generateViewId());
        t.setListener(this);
        return t;
    }

    @Override protected void onResume() {
        super.onResume();
        if (!receiversOn) {
            registerReceiver(tick, new IntentFilter(Intent.ACTION_TIME_TICK));
            IntentFilter f = new IntentFilter();
            f.addAction(Intent.ACTION_PACKAGE_ADDED);
            f.addAction(Intent.ACTION_PACKAGE_REMOVED);
            f.addAction(Intent.ACTION_PACKAGE_CHANGED);
            f.addDataScheme("package");
            registerReceiver(packages, f);
            receiversOn = true;
        }
        if (!Store.effective(this).equals(paletteName) || Store.follow(this) != following) { recreate(); return; }
        updateClock();
        if (sheet == null) reload();
        quick.news(Update.waiting(this) != null);
        Update.daily(this, () -> quick.news(true));
        loadResume();
        if (watcher == null) watcher = Resume.watch(this, this::loadResume);
        if (pendingPlace != null) { String p = pendingPlace; pendingPlace = null; startPlace(p); }
    }

    private void loadResume() { Resume.load(this, items -> { if (!isDestroyed()) showSide(onPlatea); }); }

    @Override protected void onPause() {
        super.onPause();
        if (watcher != null) { getContentResolver().unregisterContentObserver(watcher); watcher = null; }
        if (menu != null) menu.dismiss();
        if (moving >= 0) endMove(false);
        if (placing != null) endPlace(false);
    }

    @Override protected void onDestroy() {
        if (receiversOn) { unregisterReceiver(tick); unregisterReceiver(packages); receiversOn = false; }
        super.onDestroy();
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (menu != null) menu.dismiss();
        close();
        closeFolder();
        if (moving >= 0) endMove(false);
        if (placing != null) endPlace(false);
        pendingPlace = intent.getStringExtra(EXTRA_PLACE);
        if (pendingPlace == null && !dockTiles.isEmpty() && dockTiles.get(0).getVisibility() == View.VISIBLE) dockTiles.get(0).requestFocus();
    }

    private void updateClock() {
        clock.setText(Ui.clock());
        date.setText(Ui.today(this));
        flower.update();
    }

    /** The right side: on Platea what there is to go on watching, and the time moves to the corner; else the flower. */
    private void showSide(boolean platea) {
        onPlatea = platea;
        List<Resume.Item> items = Resume.last;
        boolean show = platea && !items.isEmpty() && moving < 0 && placing == null;
        View f = getCurrentFocus();
        for (int i = 0; i < resume.length; i++) {
            if (i < items.size()) resume[i].bind(items.get(i));
            resume[i].setVisibility(i < items.size() ? View.VISIBLE : View.GONE);
        }
        // Up from Platea goes to the cards, and Down from them back to Platea and not to the tile below.
        for (TileView t : dockTiles) t.setNextFocusUpId(View.NO_ID);
        int at = dock.indexOf(Resume.PLATEA);
        if (show && at >= 0) {
            if (resume[0].getId() == View.NO_ID) for (ResumeCard c : resume) c.setId(View.generateViewId());
            dockTiles.get(at).setNextFocusUpId(resume[0].getId());
            for (ResumeCard c : resume) c.setNextFocusDownId(dockTiles.get(at).getId());
        }
        if (!show && f instanceof ResumeCard && at >= 0) dockTiles.get(at).requestFocus();
        clock.setVisibility(show ? View.VISIBLE : View.GONE);
        if (show == (cards.getVisibility() == View.VISIBLE)) return;
        swap(show ? cards : flower, show ? flower : cards);
        View shelf = (View) name.getParent();
        shelf.getLayoutParams().width = ui.px(show ? NARROW_SHELF : WIDE_SHELF);
        shelf.requestLayout();
        fit();
    }

    private void swap(View in, View out) {
        out.setVisibility(View.GONE);
        in.setVisibility(View.VISIBLE);
        in.setAlpha(0);
        in.animate().alpha(1).setDuration(Store.reducedMotion(this) ? 0 : 200).start();
    }

    /** A long name gets smaller before it gets cut. */
    private void fit() { ui.fit(name, TITLE, 64, cards.getVisibility() == View.VISIBLE ? NARROW_SHELF : WIDE_SHELF); }

    /** Ricarica app, dock e riga, tenendo il focus dov'era. */
    private void reload() {
        View f = getCurrentFocus();
        int focusDock = dockTiles.indexOf(f), focusRow = rowTiles.indexOf(f);
        List<Apps.App> before = apps;
        apps = Apps.load(this);
        Apps.keep(before, apps);
        folders = Folders.load(this);
        Set<String> hidden = Store.hidden(this);
        dock.clear();
        for (String p : Store.dock(this)) if (Apps.find(apps, p) != null && dock.size() < DOCK) dock.add(p);
        bindDock();
        bindRow(hidden);

        View target = focusDock >= 0 && focusDock < dock.size() ? dockTiles.get(focusDock)
                : focusRow >= 0 && rowTiles.get(focusRow).getVisibility() == View.VISIBLE ? rowTiles.get(focusRow)
                : f != null && !(f instanceof TileView) ? f
                : dock.isEmpty() ? rowTiles.get(ROW + 1) : dockTiles.get(0);
        target.requestFocus();
        if (target instanceof TileView) onTileFocus((TileView) target, true);
    }

    /** La riga sotto il dock: prima le cartelle, poi le app né nel dock, né nascoste, né in una cartella; poi "Tutte le app". */
    private void bindRow(Set<String> hidden) {
        List<Object> rest = new ArrayList<>();
        for (Map.Entry<String, List<String>> f : folders.entrySet())
            if (!Folders.apps(apps, f.getValue()).isEmpty()) rest.add(f.getKey());
        // Apps the person installed come before the TV's own, which would otherwise fill the few places. The TV's settings
        // already have theirs at the end of the row.
        String settings = Apps.settings(this);
        for (boolean own : new boolean[]{true, false})
            for (Apps.App a : apps)
                if (a.installed() == own && !a.pkg.equals(settings) && !dock.contains(a.pkg) && !hidden.contains(a.pkg)
                        && Folders.of(folders, a.pkg) == null) rest.add(a);
        for (int i = 0; i < ROW; i++) {
            TileView t = rowTiles.get(i);
            if (i >= rest.size()) { t.setVisibility(View.GONE); cell(i).setVisibility(View.GONE); continue; }
            Object o = rest.get(i);
            if (o instanceof String) t.bindFolder((String) o, Folders.apps(apps, folders.get(o)));
            else t.bind((Apps.App) o, false);
            t.setVisibility(View.VISIBLE);
            cell(i).setVisibility(View.VISIBLE);
        }
        rowTiles.get(ROW).bindSettings();
        rowTiles.get(ROW + 1).bind(null, true);
        for (int i = 0; i < names.size(); i++) names.get(i).setText(rowTiles.get(i).label());
    }

    private View cell(int i) { return (View) rowTiles.get(i).getParent(); }

    private void bindDock() {
        for (int i = 0; i < DOCK; i++) {
            TileView t = dockTiles.get(i);
            if (i < dock.size()) { t.bind(Apps.find(apps, dock.get(i)), false); t.setVisibility(View.VISIBLE); }
            else t.setVisibility(View.GONE);
        }
    }

    // ---- top shelf ---------------------------------------------------------------------------

    @Override public void onTileFocus(TileView t, boolean focused) {
        int r = rowTiles.indexOf(t);
        if (r >= 0) {
            names.get(r).setTextColor(focused ? pal.focus : pal.text);
            names.get(r).setTypeface(ui.face(focused ? 700 : 500));
        }
        if (!focused || moving >= 0 || placing != null) return;
        showSide(t.app != null && Resume.PLATEA.equals(t.app.pkg));
        follow(t);
        if (t.allApps) {
            shelf(getString(R.string.all_apps_kind), getString(R.string.apps_title), getString(R.string.apps_installed, apps.size()));
            return;
        }
        if (t.tvSettings) {
            shelf(getString(R.string.tv_settings_kind), getString(R.string.settings), getString(R.string.tv_settings_line));
            return;
        }
        if (t.folder != null) {
            shelf(getString(R.string.folder_kind), t.label(), summary(t.folderApps));
            return;
        }
        if (t.app == null) return;
        String[] l = Config.get(this).lines.get(t.app.pkg);
        shelf(l == null ? getString(R.string.kind_app) : l[0], t.app.label, l == null ? "" : l[1]);
    }

    /** "5 app: DAZN, Infinity, Sky Go e altre 2" */
    private String summary(List<Apps.App> in) {
        if (in == null || in.isEmpty()) return "";
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < Math.min(3, in.size()); i++) { if (i > 0) b.append(", "); b.append(in.get(i).label); }
        return in.size() > 3 ? getString(R.string.folder_summary_more, in.size(), b.toString(), in.size() - 3)
                : getString(R.string.folder_summary, in.size(), b.toString());
    }

    private void shelf(String kind, String title, String text) {
        eyebrow.setVisibility(kind.isEmpty() ? View.INVISIBLE : View.VISIBLE);
        eyebrow.setText(sentence(kind));
        name.setText(title);
        fit();
        line.setText(text);
    }

    /** "MEDIA CENTER" from the lists of kinds becomes "Media center"; TV, HDMI and other short names stay as they are. */
    static String sentence(String kind) {
        if (!kind.equals(kind.toUpperCase(Locale.getDefault()))) return kind;
        StringBuilder b = new StringBuilder();
        for (String w : kind.split(" ")) {
            boolean first = b.length() == 0, acronym = w.equals("TV") || w.equals("HDMI");
            if (!first) b.append(' ');
            String low = w.toLowerCase(Locale.getDefault());
            b.append(acronym ? w : first && !low.isEmpty() ? w.substring(0, 1) + low.substring(1) : low);
        }
        return b.toString();
    }

    // ---- tasti: OK apre, OK tenuto apre il menu, Sposta ------------------------------------

    /** Ultimo tasto premuto: la palette automatica non cambia mentre qualcuno usa la Home. */
    private long lastKey;

    private boolean idle() {
        return sheet == null && folderPanel == null && (menu == null || !menu.isShowing()) && moving < 0 && placing == null
                && android.os.SystemClock.uptimeMillis() - lastKey > 60_000;
    }

    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        KeyService.ownFocus(this, focused);
    }

    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        if (KeyActivity.handle(this, e)) return true;
        lastKey = android.os.SystemClock.uptimeMillis();
        int code = e.getKeyCode();
        boolean ok = code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_ENTER
                || code == KeyEvent.KEYCODE_NUMPAD_ENTER || code == KeyEvent.KEYCODE_BUTTON_A;

        if (sheet != null) {
            if (code == KeyEvent.KEYCODE_BACK) {
                if (e.getAction() == KeyEvent.ACTION_UP) close();
                return true;
            }
            return super.dispatchKeyEvent(e);
        }
        if (folderPanel != null && code == KeyEvent.KEYCODE_BACK) {
            if (e.getAction() == KeyEvent.ACTION_UP) closeFolder();
            return true;
        }

        if (placing != null) {
            if (e.getAction() == KeyEvent.ACTION_DOWN) {
                if (code == KeyEvent.KEYCODE_DPAD_LEFT && placeSlot > 0) { placeSlot--; showPlace(); }
                else if (code == KeyEvent.KEYCODE_DPAD_RIGHT && placeSlot < dock.size() - 1) { placeSlot++; showPlace(); }
            } else if (e.getAction() == KeyEvent.ACTION_UP) {
                if (ok) endPlace(true);
                else if (code == KeyEvent.KEYCODE_BACK) endPlace(false);
            }
            return true;
        }

        if (moving >= 0) {
            if (e.getAction() == KeyEvent.ACTION_DOWN) {
                if (code == KeyEvent.KEYCODE_DPAD_LEFT) moveBy(-1);
                else if (code == KeyEvent.KEYCODE_DPAD_RIGHT) moveBy(1);
            } else if (e.getAction() == KeyEvent.ACTION_UP) {
                if (ok) endMove(true);
                else if (code == KeyEvent.KEYCODE_BACK) endMove(false);
            }
            return true;
        }

        View f = getCurrentFocus();
        if (f instanceof TileView && (ok || code == KeyEvent.KEYCODE_MENU)) {
            TileView t = (TileView) f;
            if (code == KeyEvent.KEYCODE_MENU) {
                if (e.getAction() == KeyEvent.ACTION_UP) showMenu(t);
                return true;
            }
            if (e.getAction() == KeyEvent.ACTION_DOWN) {
                if (e.getRepeatCount() == 0) longFired = false;
                else if (!longFired && (e.isLongPress() || e.getEventTime() - e.getDownTime() >= 550)) {
                    longFired = true;
                    showMenu(t);
                }
                return true;
            }
            if (e.getAction() == KeyEvent.ACTION_UP) {
                if (!longFired) openTile(t);
                longFired = false;
                return true;
            }
        }
        // The ends of a row are ends: without this, Left and Right there jump to another row.
        if (f != null && (code == KeyEvent.KEYCODE_DPAD_LEFT || code == KeyEvent.KEYCODE_DPAD_RIGHT)
                && !sameRow(f, f.focusSearch(code == KeyEvent.KEYCODE_DPAD_LEFT ? View.FOCUS_LEFT : View.FOCUS_RIGHT))) return true;
        if (code == KeyEvent.KEYCODE_BACK) return true;   // la Home non va "indietro"
        return super.dispatchKeyEvent(e);
    }

    private static boolean sameRow(View a, View b) {
        if (b == null) return false;
        int[] p = new int[2], q = new int[2];
        a.getLocationInWindow(p);
        b.getLocationInWindow(q);
        return p[1] < q[1] + b.getHeight() && q[1] < p[1] + a.getHeight();
    }

    private void openTile(TileView t) {
        if (t.folder != null) openFolder(t.folder);
        else if (t.allApps) startActivity(new Intent(this, AppsActivity.class));
        else if (t.tvSettings) Apps.action(this, Settings.ACTION_SETTINGS);
        else if (t.app != null) Apps.open(this, t.app.pkg);
    }

    private void showMenu(TileView t) {
        if (t.folder != null) { folderMenu(t); return; }
        if (t.app == null) return;
        final String pkg = t.app.pkg;
        if (folderTiles.contains(t)) { inFolderMenu(t); return; }
        int index = dockTiles.indexOf(t);
        List<TileMenu.Item> items = new ArrayList<>();
        if (index >= 0) {
            items.add(new TileMenu.Item(getString(R.string.move), () -> startMove(index)));
            items.add(new TileMenu.Item(getString(R.string.remove_from_dock), () -> { dock.remove(pkg); Store.setDock(this, dock); reload(); }));
        } else {
            items.add(new TileMenu.Item(getString(dock.size() < DOCK ? R.string.add_to_dock : R.string.replace_in_dock), () -> startPlace(pkg)));
        }
        items.add(new TileMenu.Item(getString(R.string.hide), () -> {
            Set<String> h = Store.hidden(this); h.add(pkg); Store.setHidden(this, h);
            if (dock.remove(pkg)) Store.setDock(this, dock);
            reload();
        }));
        if (Folders.on(this))
            items.add(new TileMenu.Item(getString(R.string.move_to_folder), () ->
                    menu = TileMenu.show(this, ui, pal, t, Folders.chooser(this, pkg, null, this::reload))));
        items.add(new TileMenu.Item(getString(R.string.app_info), () -> Apps.info(this, pkg)));
        menu = TileMenu.show(this, ui, pal, t, items.toArray(new TileMenu.Item[0]));
    }

    // ---- cartelle ----------------------------------------------------------------------------

    private void openFolder(String key) {
        List<String> pk = folders.get(key);
        List<Apps.App> in = pk == null ? new ArrayList<>() : Folders.apps(apps, pk);
        if (in.isEmpty()) return;
        if (folderPanel != null) screen.removeView(folderPanel);
        else beforeFolder = getCurrentFocus();
        folderTiles.clear();
        openKey = key;
        folderPanel = Folders.panel(this, ui, pal, key, in, folderTiles);
        screen.addView(folderPanel, new FrameLayout.LayoutParams(-1, -1));
        home.setAlpha(0.15f);
        home.setDescendantFocusability(android.view.ViewGroup.FOCUS_BLOCK_DESCENDANTS);
    }

    private void closeFolder() {
        if (folderPanel == null) return;
        Folders.close(screen, folderPanel, null, home);
        folderPanel = null;
        openKey = null;
        folderTiles.clear();
        reload();
        // Torna sulla tessera della cartella, se c'è ancora; altrimenti reload() ha già messo il focus.
        if (beforeFolder instanceof TileView && beforeFolder.getVisibility() == View.VISIBLE) beforeFolder.requestFocus();
        beforeFolder = null;
    }

    /** Dopo una modifica dentro la cartella: la riapre aggiornata, o la chiude se è rimasta vuota. */
    private void refreshFolder() {
        String key = openKey;
        reload();
        if (key != null && folders.containsKey(key) && !Folders.apps(apps, folders.get(key)).isEmpty()) {
            View back = beforeFolder;
            openFolder(key);
            beforeFolder = back;
        } else closeFolder();
    }

    private void folderMenu(TileView t) {
        final String key = t.folder;
        List<TileMenu.Item> items = new ArrayList<>();
        items.add(new TileMenu.Item(getString(R.string.folder_rename), () ->
                menu = TileMenu.show(this, ui, pal, t, Folders.renamer(this, key, this::reload))));
        items.add(new TileMenu.Item(getString(R.string.folder_delete), () -> { Folders.delete(this, key); reload(); }));
        menu = TileMenu.show(this, ui, pal, t, items.toArray(new TileMenu.Item[0]));
    }

    private void inFolderMenu(TileView t) {
        final String pkg = t.app.pkg;
        List<TileMenu.Item> items = new ArrayList<>();
        items.add(new TileMenu.Item(getString(R.string.folder_take_out), () -> { Folders.remove(this, pkg); refreshFolder(); }));
        items.add(new TileMenu.Item(getString(R.string.move_to_other_folder), () ->
                menu = TileMenu.show(this, ui, pal, t, Folders.chooser(this, pkg, openKey, this::refreshFolder))));
        items.add(new TileMenu.Item(getString(dock.size() < DOCK ? R.string.add_to_dock : R.string.replace_in_dock), () -> {
            beforeFolder = null;
            closeFolder();
            startPlace(pkg);
        }));
        items.add(new TileMenu.Item(getString(R.string.app_info), () -> Apps.info(this, pkg)));
        menu = TileMenu.show(this, ui, pal, t, items.toArray(new TileMenu.Item[0]));
    }

    private void startMove(int index) {
        moving = index;
        movingBackup = new ArrayList<>(dock);
        for (int i = 0; i < dock.size(); i++) {
            TileView t = dockTiles.get(i);
            t.setAlpha(i == index ? 1f : 0.55f);
            t.carry(i == index);
        }
        showSide(false);
        dockTiles.get(index).requestFocus();
        shelf(getString(R.string.move_kind), dockTiles.get(index).label(), getString(R.string.move_hint));
    }

    private void moveBy(int delta) {
        int to = moving + delta;
        if (to < 0 || to >= dock.size()) return;
        String p = dock.remove(moving);
        dock.add(to, p);
        TileView from = dockTiles.get(moving), dest = dockTiles.get(to);
        from.setAlpha(0.55f);
        moving = to;
        for (int i = 0; i < dock.size(); i++) dockTiles.get(i).bind(Apps.find(apps, dock.get(i)), false);
        dest.setAlpha(1f);
        dest.requestFocus();
        from.carry(false);
        dest.carry(true);
    }

    private void endMove(boolean keep) {
        int at = moving;
        moving = -1;
        if (keep) { Store.setDock(this, dock); unhide(adding); if (adding != null) Folders.remove(this, adding); }
        else { dock.clear(); dock.addAll(movingBackup); }
        adding = null;
        for (TileView t : dockTiles) { t.setAlpha(1f); t.carry(false); }
        reload();
        if (at >= 0 && at < dock.size()) dockTiles.get(at).requestFocus();
    }

    // ---- Aggiungi al dock / Sostituisci nel dock ------------------------------------------

    /** Mette un'app nel dock scegliendo dove: in fondo e in modalità Sposta, o se il dock è pieno in modalità Sostituisci. */
    private void startPlace(String pkg) {
        if (pkg == null || Apps.find(apps, pkg) == null) return;
        int at = dock.indexOf(pkg);
        if (at >= 0) { dockTiles.get(at).requestFocus(); return; }
        if (dock.size() < DOCK) {
            adding = pkg;
            dock.add(pkg);
            bindDock();
            bindRow(Store.hidden(this));
            startMove(dock.size() - 1);
        } else {
            placing = pkg;
            placeSlot = dock.size() - 1;
            showPlace();
        }
    }

    /** Sostituisci: la tessera scelta mostra l'app nuova, sollevata; le altre sono attenuate. */
    private void showPlace() {
        Apps.App app = Apps.find(apps, placing);
        for (int i = 0; i < dock.size(); i++) {
            TileView t = dockTiles.get(i);
            boolean on = i == placeSlot;
            t.bind(on ? app : Apps.find(apps, dock.get(i)), false);
            t.setAlpha(on ? 1f : 0.55f);
            t.carry(on);
        }
        showSide(false);
        dockTiles.get(placeSlot).requestFocus();
        Apps.App old = Apps.find(apps, dock.get(placeSlot));
        shelf(getString(R.string.replace_kind), app == null ? "" : app.label, getString(R.string.replace_hint, old == null ? "" : old.label));
    }

    private void endPlace(boolean keep) {
        int at = placeSlot;
        if (keep) { dock.set(placeSlot, placing); Store.setDock(this, dock); unhide(placing); Folders.remove(this, placing); }
        placing = null;
        placeSlot = -1;
        for (TileView t : dockTiles) { t.setAlpha(1f); t.carry(false); }
        reload();
        if (at >= 0 && at < dock.size()) dockTiles.get(at).requestFocus();
    }

    private void unhide(String pkg) {
        if (pkg == null) return;
        Set<String> h = Store.hidden(this);
        if (h.remove(pkg)) Store.setHidden(this, h);
    }
}
