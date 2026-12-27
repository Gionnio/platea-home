package io.github.gionnio.plateahome;

import android.app.Activity;
import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * All the apps, 6 round icons to a row. A dot marks the ones in the dock, the hidden ones are dimmed. The chips at the
 * top show one kind at a time; with one chosen, the apps inside folders show too.
 */
public final class AppsActivity extends Activity {
    private static final int COLS = 6;
    private Ui ui;
    private Palette pal;
    private GridLayout grid;
    private TextView count;
    private final List<TileView> tiles = new ArrayList<>();
    private boolean longFired;
    private PopupWindow menu;
    private FrameLayout root;
    private View page;
    private FrameLayout folderPanel;
    private String openKey;
    private final List<TileView> folderTiles = new ArrayList<>();
    private View beforeFolder;
    private List<Apps.App> apps = new ArrayList<>();
    private Map<String, List<String>> folders;
    private static final int ALL = 0, STREAMING = 1, TV = 2, TOOLS = 3;
    private int kind = ALL;
    private final List<Chip> chips = new ArrayList<>();

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        ui = new Ui(this);
        pal = Store.pal(this);

        root = new FrameLayout(this);
        root.setBackgroundColor(pal.ground);

        ScrollView scroll = new ScrollView(this);
        scroll.setClipChildren(false);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setFillViewport(true);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setClipChildren(false);
        // La tessera col focus si ingrandisce e sconfina nel margine: senza questo, a destra e a sinistra viene tagliata.
        col.setClipToPadding(false);
        scroll.setClipToPadding(false);
        col.setPadding(ui.px(112), ui.px(50), ui.px(112), ui.px(96));

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setClipChildren(false);
        TextView title = ui.text(getString(R.string.apps_title), 72, pal.text, 600);
        title.setLetterSpacing(-0.03f);
        count = ui.text("", 25, pal.sec, 500);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, -2, 1f);
        cp.leftMargin = ui.px(26);
        cp.topMargin = ui.px(18);
        head.addView(title);
        head.addView(count, cp);
        int[] labels = {R.string.filter_all, R.string.folder_streaming, R.string.folder_tv, R.string.folder_tools};
        for (int i = 0; i < labels.length; i++) {
            Chip chip = new Chip(i, getString(labels[i]));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, ui.px(64));
            lp.leftMargin = ui.px(i == 0 ? 20 : 12);
            head.addView(chip, lp);
            chips.add(chip);
        }
        col.addView(head, new LinearLayout.LayoutParams(-1, -2));

        grid = new GridLayout(this);
        grid.setColumnCount(COLS);
        grid.setClipChildren(false);
        grid.setClipToPadding(false);
        grid.setUseDefaultMargins(false);
        LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(-1, -2);
        gp.topMargin = ui.px(56);
        col.addView(grid, gp);

        scroll.addView(col);
        page = scroll;
        root.addView(scroll, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);
    }

    @Override protected void onResume() {
        super.onResume();
        if (folderPanel == null) fill();
    }

    @Override protected void onPause() {
        super.onPause();
        if (menu != null) menu.dismiss();
    }

    private void fill() {
        View f = getCurrentFocus();
        int focus = Math.max(0, tiles.indexOf(f));
        grid.removeAllViews();
        tiles.clear();
        apps = Apps.load(this);
        folders = Folders.load(this);
        List<String> dock = Store.dock(this);
        Set<String> hidden = Store.hidden(this);
        int inDock = 0;
        for (String p : dock) if (Apps.find(apps, p) != null) inDock++;
        int nFolders = 0;
        // Prima le cartelle, nell'ordine della lista dei nomi; poi le app che non stanno in una cartella.
        for (Map.Entry<String, List<String>> fo : folders.entrySet()) {
            List<Apps.App> in = Folders.apps(apps, fo.getValue());
            if (in.isEmpty()) continue;
            nFolders++;
            if (kind != ALL) continue;
            TileView t = new TileView(this, ui, pal, TileView.ROUND);
            t.bindFolder(fo.getKey(), in);
            Folders.cell(this, ui, pal, grid, t, Folders.label(this, fo.getKey()), false);
            tiles.add(t);
        }
        count.setText(nFolders == 0 ? getString(R.string.apps_count, apps.size(), inDock)
                : nFolders == 1 ? getString(R.string.apps_count_folder, apps.size(), inDock)
                : getString(R.string.apps_count_folders, apps.size(), inDock, nFolders));
        for (Apps.App a : apps) {
            if (kind == ALL ? Folders.of(folders, a.pkg) != null : kindOf(a) != kind) continue;
            TileView t = new TileView(this, ui, pal, TileView.ROUND);
            t.bind(a, false);
            boolean isHidden = hidden.contains(a.pkg) && !dock.contains(a.pkg);
            t.setAlpha(isHidden ? 0.45f : 1f);
            Folders.cell(this, ui, pal, grid, t, a.label, dock.contains(a.pkg));
            tiles.add(t);
        }
        if (!tiles.isEmpty() && !(f instanceof Chip)) tiles.get(Math.min(focus, tiles.size() - 1)).requestFocus();
    }

    /** What an app is, from the kind the config or the built-in list gives it; unknown ones are tools. */
    private int kindOf(Apps.App a) {
        String[] l = Config.get(this).lines.get(a.pkg);
        String k = l == null ? "" : l[0].toUpperCase(java.util.Locale.ROOT);
        if (a.pkg.equals(Config.get(this).liveTv) || k.contains("TV")) return TV;
        for (String s : new String[]{"STREAMING", "VIDEO", "MEDIA CENTER", "SPORT", "MUSIC", "PLAYER", "LETTORE"}) if (k.contains(s)) return STREAMING;
        return TOOLS;
    }

    /** A filter: full when chosen, with a ring in focus. OK chooses it. */
    private final class Chip extends TextView {
        private final int which;

        Chip(int which, String label) {
            super(AppsActivity.this);
            this.which = which;
            setText(label);
            setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, 25 * ui.s);
            setTypeface(ui.face(600));
            setIncludeFontPadding(false);
            setGravity(Gravity.CENTER);
            setPadding(ui.px(28), 0, ui.px(28), 0);
            setFocusable(true);
            setFocusableInTouchMode(true);
            setOnClickListener(v -> {
                kind = which;
                for (Chip c : chips) c.paint();
                fill();
            });
            paint();
        }

        void paint() {
            boolean on = kind == which, f = isFocused();
            GradientDrawable d = Sheet.box(f ? pal.focus : on ? pal.accent : pal.surface, ui.px(on || f ? 32 : 18));
            setBackground(d);
            setTextColor(f ? pal.onFocus : on ? pal.onAccent : pal.text);
        }

        @Override protected void onFocusChanged(boolean gained, int direction, android.graphics.Rect previous) {
            super.onFocusChanged(gained, direction, previous);
            paint();
        }
    }

    // ---- cartelle ----------------------------------------------------------------------------

    private void openFolder(String key) {
        List<String> pk = folders.get(key);
        List<Apps.App> in = pk == null ? new ArrayList<>() : Folders.apps(apps, pk);
        if (in.isEmpty()) return;
        if (folderPanel != null) root.removeView(folderPanel);
        else beforeFolder = getCurrentFocus();
        folderTiles.clear();
        openKey = key;
        folderPanel = Folders.panel(this, ui, pal, key, in, folderTiles);
        root.addView(folderPanel, new FrameLayout.LayoutParams(-1, -1));
        page.setAlpha(0.15f);
        ((android.view.ViewGroup) page).setDescendantFocusability(android.view.ViewGroup.FOCUS_BLOCK_DESCENDANTS);
    }

    private void closeFolder() {
        if (folderPanel == null) return;
        int at = tiles.indexOf(beforeFolder);
        Folders.close(root, folderPanel, null, page);
        folderPanel = null;
        openKey = null;
        folderTiles.clear();
        fill();
        if (!tiles.isEmpty()) tiles.get(Math.max(0, Math.min(at, tiles.size() - 1))).requestFocus();
        beforeFolder = null;
    }

    private void refreshFolder() {
        String key = openKey;
        folders = Folders.load(this);
        if (key != null && folders.containsKey(key) && !Folders.apps(apps, folders.get(key)).isEmpty()) {
            View back = beforeFolder;
            openFolder(key);
            beforeFolder = back;
        } else closeFolder();
    }

    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        KeyService.ownFocus(this, focused);
    }

    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        if (KeyActivity.handle(this, e)) return true;
        int code = e.getKeyCode();
        boolean ok = code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_ENTER
                || code == KeyEvent.KEYCODE_NUMPAD_ENTER || code == KeyEvent.KEYCODE_BUTTON_A;
        View f = getCurrentFocus();
        if (folderPanel != null && code == KeyEvent.KEYCODE_BACK) {
            if (e.getAction() == KeyEvent.ACTION_UP) closeFolder();
            return true;
        }
        // A capo: Destra sull'ultima colonna va alla prima della riga sotto, Sinistra sulla prima all'ultima di sopra.
        if (f instanceof TileView && e.getAction() == KeyEvent.ACTION_DOWN
                && (code == KeyEvent.KEYCODE_DPAD_RIGHT || code == KeyEvent.KEYCODE_DPAD_LEFT)) {
            int i = tiles.indexOf(f);
            List<TileView> list = i >= 0 ? tiles : folderTiles;
            if (i < 0) i = folderTiles.indexOf(f);
            if (code == KeyEvent.KEYCODE_DPAD_RIGHT && i % COLS == COLS - 1 && i + 1 < list.size()) { list.get(i + 1).requestFocus(); return true; }
            if (code == KeyEvent.KEYCODE_DPAD_LEFT && i % COLS == 0 && i > 0) { list.get(i - 1).requestFocus(); return true; }
        }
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
                if (!longFired && t.folder != null) openFolder(t.folder);
                else if (!longFired && t.app != null) Apps.open(this, t.app.pkg);
                longFired = false;
                return true;
            }
        }
        return super.dispatchKeyEvent(e);
    }

    /** Alla Home, con l'app in modalità Sposta (o Sostituisci, se il dock è pieno) per scegliere dove metterla. */
    private void place(String pkg) {
        startActivity(new Intent(this, MainActivity.class).putExtra(MainActivity.EXTRA_PLACE, pkg)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP));
        finish();
    }

    private void showMenu(TileView t) {
        if (t.folder != null) {
            final String key = t.folder;
            menu = TileMenu.show(this, ui, pal, t,
                    new TileMenu.Item(getString(R.string.folder_rename), () ->
                            menu = TileMenu.show(this, ui, pal, t, Folders.renamer(this, key, this::fill))),
                    new TileMenu.Item(getString(R.string.folder_delete), () -> { Folders.delete(this, key); fill(); }));
            return;
        }
        if (t.app == null) return;
        final String pkg = t.app.pkg;
        if (folderTiles.contains(t)) {
            menu = TileMenu.show(this, ui, pal, t,
                    new TileMenu.Item(getString(R.string.folder_take_out), () -> { Folders.remove(this, pkg); refreshFolder(); }),
                    new TileMenu.Item(getString(R.string.move_to_other_folder), () ->
                            menu = TileMenu.show(this, ui, pal, t, Folders.chooser(this, pkg, openKey, this::refreshFolder))),
                    new TileMenu.Item(getString(Store.dock(this).size() < 6 ? R.string.add_to_dock : R.string.replace_in_dock), () -> place(pkg)),
                    new TileMenu.Item(getString(R.string.app_info), () -> Apps.info(this, pkg)));
            return;
        }
        final List<String> dock = Store.dock(this);
        final Set<String> hidden = Store.hidden(this);
        List<TileMenu.Item> items = new ArrayList<>();
        if (dock.contains(pkg)) items.add(new TileMenu.Item(getString(R.string.remove_from_dock), () -> { dock.remove(pkg); Store.setDock(this, dock); fill(); }));
        else items.add(new TileMenu.Item(getString(dock.size() < 6 ? R.string.add_to_dock : R.string.replace_in_dock), () -> place(pkg)));
        if (hidden.contains(pkg)) items.add(new TileMenu.Item(getString(R.string.show_on_home), () -> { hidden.remove(pkg); Store.setHidden(this, hidden); fill(); }));
        else items.add(new TileMenu.Item(getString(R.string.hide_from_home), () -> { hidden.add(pkg); Store.setHidden(this, hidden); fill(); }));
        if (Folders.on(this))
            items.add(new TileMenu.Item(getString(R.string.move_to_folder), () ->
                    menu = TileMenu.show(this, ui, pal, t, Folders.chooser(this, pkg, null, this::fill))));
        items.add(new TileMenu.Item(getString(R.string.app_info), () -> Apps.info(this, pkg)));
        menu = TileMenu.show(this, ui, pal, t, items.toArray(new TileMenu.Item[0]));
    }
}
