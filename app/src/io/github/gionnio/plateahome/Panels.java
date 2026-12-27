package io.github.gionnio.plateahome;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.media.AudioManager;
import android.media.tv.TvContract;
import android.media.tv.TvInputInfo;
import android.media.tv.TvInputManager;
import android.net.ConnectivityManager;
import android.net.LinkAddress;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.provider.Settings;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.net.Inet4Address;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** I contenuti dei pannelli laterali: rapido, Rete, Ingressi. Leggono lo stato vero della TV, senza rete. */
final class Panels {
    interface Host {
        void openNetwork();
        void openInputs();
        void openScene(String target);
        void close();
    }

    private static final String CONNECT_INPUT = "com.google.android.intent.action.CONNECT_INPUT";
    private static final String ETHERNET = "ethernet", WIFI = "wifi", OTHER = "other";

    private Panels() {}

    // ---- pannello rapido ---------------------------------------------------------------------

    static Sheet quick(Context c, Ui ui, Palette pal, Host host) {
        Sheet s = new Sheet(c, ui, pal);
        s.box.addView(quickHeader(c, ui, pal));
        List<Scenes.Scene> scenes = Scenes.of(c);
        if (!scenes.isEmpty()) {
            LinearLayout row = new LinearLayout(c);
            row.setOrientation(LinearLayout.HORIZONTAL);
            for (Scenes.Scene sc : scenes) {
                SceneView v = new SceneView(c, ui, pal, sc, false);
                v.setOnClickListener(x -> host.openScene(sc.open));
                row.addView(v, new LinearLayout.LayoutParams(0, ui.px(132), 1f));
            }
            LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, -2);
            rp.bottomMargin = ui.px(18);
            s.box.addView(row, rp);
        }
        // TCL's own bar at the bottom of the screen: picture and sound modes, output, sleep timer, over the video.
        if (tclBar(c) != null) {
            Sheet.Item bar = new Sheet.Item(c, ui, pal, c.getString(R.string.tcl_bar), c.getString(R.string.tcl_bar_sub), 0, IconButton.TUNE).large(112);
            bar.setOnClickListener(v -> {
                try { c.startService(tclBar(c)); } catch (RuntimeException ignored) { }
                host.close();
            });
            LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, ui.px(112));
            bp.bottomMargin = ui.px(14);
            s.box.addView(bar, bp);
            s.first = bar;
        }
        Net net = Net.read(c);
        // The first device that is on and has a name (CEC), else the first port with something on it.
        String input = null;
        List<Input> inputs = inputs(c);
        for (Input i : inputs) if (i.connected && !i.tuner && !i.name.equals(i.port)) { input = i.name; break; }
        if (input == null) for (Input i : inputs) if (i.connected && !i.tuner) { input = i.port; break; }
        // A second line only where it says something the title doesn't.
        String[][] tiles = {
                {c.getString(R.string.picture), null},
                {c.getString(R.string.sound), null},
                {net.type.isEmpty() ? c.getString(R.string.network) : net.label(c),
                        c.getString(net.type.isEmpty() ? R.string.not_connected : net.internet ? R.string.connected : R.string.no_internet)},
                {c.getString(R.string.inputs), input},
                {c.getString(R.string.bluetooth), null},
                {c.getString(R.string.screensaver), null},
                {c.getString(R.string.accessibility), null},
                {c.getString(R.string.launcher), Update.waiting(c) == null ? null : c.getString(R.string.update_available, Update.waiting(c))}
        };
        int[] icons = {IconButton.PICTURE, IconButton.SOUND, IconButton.NETWORK, IconButton.INPUTS,
                IconButton.BLUETOOTH, IconButton.SCREENSAVER, IconButton.ACCESSIBILITY, IconButton.LAUNCHER};
        Runnable[] actions = {
                () -> {
                    // On some TVs (TCL) this is a small window over the picture, not a screen: the panel has to go,
                    // or it stays in front of the film being adjusted.
                    Apps.action(c, Settings.ACTION_DISPLAY_SETTINGS, Settings.ACTION_SETTINGS);
                    host.close();
                },
                () -> Apps.action(c, Settings.ACTION_SOUND_SETTINGS, Settings.ACTION_SETTINGS),
                host::openNetwork,
                host::openInputs,
                // Google TV has no Bluetooth page of its own: pairing remotes and headphones is CONNECT_INPUT.
                () -> Apps.action(c, Settings.ACTION_BLUETOOTH_SETTINGS, CONNECT_INPUT, Settings.ACTION_SETTINGS),
                () -> host.openScene("sipario"),
                () -> Apps.action(c, Settings.ACTION_ACCESSIBILITY_SETTINGS, Settings.ACTION_SETTINGS),
                () -> c.startActivity(new Intent(c, SettingsActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        };
        for (int r = 0; r < tiles.length / 2; r++) {
            LinearLayout row = new LinearLayout(c);
            row.setOrientation(LinearLayout.HORIZONTAL);
            for (int k = 0; k < 2; k++) {
                int i = r * 2 + k;
                Sheet.Item it = new Sheet.Item(c, ui, pal, tiles[i][0], tiles[i][1], 0, icons[i]);
                if (i == 2) it.active(net.internet);
                if (i == 0 && s.first == null) s.first = it;
                final Runnable run = actions[i];
                it.setOnClickListener(v -> run.run());
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, ui.px(94), 1f);
                if (k == 0) p.rightMargin = ui.px(14);
                row.addView(it, p);
            }
            LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, -2);
            rp.bottomMargin = ui.px(14);
            s.box.addView(row, rp);
        }
        VolumeBar vol = new VolumeBar(c, ui, pal);
        LinearLayout.LayoutParams vp = new LinearLayout.LayoutParams(-1, ui.px(84));
        vp.topMargin = ui.px(4);
        s.box.addView(vol, vp);
        s.wrap = true;
        return s;
    }

    /** The intent for TCL's quick bar, or null where the TV has none. */
    private static Intent tclBar(Context c) {
        Intent i = new Intent("com.tcl.settings.SHOW_WINDOW").putExtra("Type", "quicksettings")
                .setClassName("com.android.tv.settings", "com.tcl.settings.ShowWindowService");
        return c.getPackageManager().resolveService(i, 0) == null ? null : i;
    }

    /** Ora e data a sinistra, a destra l'ingranaggio che apre tutte le impostazioni della TV. */
    private static View quickHeader(Context c, Ui ui, Palette pal) {
        LinearLayout h = new LinearLayout(c);
        h.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout left = new LinearLayout(c);
        left.setOrientation(LinearLayout.VERTICAL);
        TextView clock = ui.text(Ui.clock(), 58, pal.text, 700);
        clock.setLetterSpacing(-0.02f);
        left.addView(clock, Sheet.wrap());
        LinearLayout.LayoutParams dp = Sheet.wrap();
        left.addView(ui.text(Ui.today(c), 24, pal.sec, 500), dp);
        h.addView(left, new LinearLayout.LayoutParams(0, -2, 1f));
        IconButton gear = new IconButton(c, ui, pal, IconButton.SETTINGS, c.getString(R.string.tv_settings));
        gear.setOnClickListener(v -> Apps.action(c, Settings.ACTION_SETTINGS));
        LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(ui.px(80), ui.px(80));
        h.addView(gear, gp);
        // Room for the gear to grow with the focus.
        h.setClipChildren(false);
        h.setPadding(ui.px(8), 0, ui.px(8), ui.px(18));
        h.setClipToPadding(false);
        return h;
    }

    /** Volume: Sinistra e Destra lo cambiano, come i tasti del telecomando. */
    static final class VolumeBar extends View {
        private final Ui ui;
        private final Palette pal;
        private final AudioManager audio;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        VolumeBar(Context c, Ui ui, Palette pal) {
            super(c);
            this.ui = ui; this.pal = pal;
            audio = c.getSystemService(AudioManager.class);
            setFocusable(true);
            setFocusableInTouchMode(true);
            setContentDescription(c.getString(R.string.volume));
        }

        @Override public boolean onKeyDown(int code, KeyEvent e) {
            if (audio != null && (code == KeyEvent.KEYCODE_DPAD_LEFT || code == KeyEvent.KEYCODE_DPAD_RIGHT)) {
                audio.adjustStreamVolume(AudioManager.STREAM_MUSIC,
                        code == KeyEvent.KEYCODE_DPAD_RIGHT ? AudioManager.ADJUST_RAISE : AudioManager.ADJUST_LOWER, 0);
                invalidate();
                return true;
            }
            return super.onKeyDown(code, e);
        }

        @Override protected void onFocusChanged(boolean g, int d, android.graphics.Rect p) {
            super.onFocusChanged(g, d, p);
            invalidate();
        }

        @Override protected void onDraw(Canvas c) {
            int max = audio == null ? 1 : Math.max(1, audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC));
            int now = audio == null ? 0 : audio.getStreamVolume(AudioManager.STREAM_MUSIC);
            float h = getHeight(), w = getWidth(), top = ui.s * 6, end = h - top, big = ui.s * 26, small = ui.s * 8, gap = ui.s * 8;
            // The filled part never gets narrower than its icon.
            float min = ui.s * 84, handle = ui.s * (isFocused() ? 10 : 6), x = min + (w - min - handle - gap - small * 2) * now / max;
            int ink = isFocused() ? pal.focus : pal.accent;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(ink);
            bar(c, 0, top, x - gap, end, big, small);
            c.drawRoundRect(x, 0, x + handle, h, handle / 2, handle / 2, paint);
            float rest = x + handle + gap;
            paint.setColor(pal.tile);
            if (rest < w) bar(c, rest, top, w, end, small, Math.min(big, (w - rest) / 2));
            float u = ui.s * 32 / 24;
            IconButton.icon(c, paint, r, IconButton.SOUND, ui.s * 24, h / 2 - 12 * u, u, isFocused() ? pal.onFocus : pal.onAccent);
            paint.setStyle(Paint.Style.FILL);
            paint.setTextSize(ui.px(28));
            paint.setTypeface(ui.face(600));
            // The number sits in the empty part, or in the full one when that leaves no room.
            boolean room = w - rest > ui.s * 90;
            paint.setTextAlign(Paint.Align.RIGHT);
            paint.setColor(room ? pal.text : isFocused() ? pal.onFocus : pal.onAccent);
            c.drawText(String.valueOf(now), room ? w - ui.s * 28 : x - gap - ui.s * 22, h / 2 + ui.s * 10, paint);
        }

        private final android.graphics.RectF r = new android.graphics.RectF();
        private final android.graphics.Path path = new android.graphics.Path();
        private final float[] radii = new float[8];

        private void bar(Canvas c, float l, float t, float right, float b, float rl, float rr) {
            for (int i = 0; i < 8; i++) radii[i] = i < 2 || i > 5 ? rl : rr;
            r.set(l, t, right, b);
            path.rewind();
            path.addRoundRect(r, radii, android.graphics.Path.Direction.CW);
            c.drawPath(path, paint);
        }
    }

    // ---- Rete ----------------------------------------------------------------------------------

    static final class Net {
        String type = "";
        boolean internet;
        String ip = "", wifiName = "";
        int wifiMbps = -1;

        static Net read(Context c) {
            Net n = new Net();
            try {
                ConnectivityManager cm = c.getSystemService(ConnectivityManager.class);
                Network active = cm == null ? null : cm.getActiveNetwork();
                NetworkCapabilities caps = active == null ? null : cm.getNetworkCapabilities(active);
                LinkProperties lp = active == null ? null : cm.getLinkProperties(active);
                if (caps != null) {
                    if (caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) n.type = ETHERNET;
                    else if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) n.type = WIFI;
                    else n.type = OTHER;
                    n.internet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
                }
                if (lp != null) for (LinkAddress a : lp.getLinkAddresses())
                    if (a.getAddress() instanceof Inet4Address) { n.ip = a.getAddress().getHostAddress(); break; }
                if (WIFI.equals(n.type)) {
                    WifiManager wm = c.getApplicationContext().getSystemService(WifiManager.class);
                    WifiInfo wi = wm == null ? null : wm.getConnectionInfo();
                    if (wi != null) {
                        String ssid = wi.getSSID();
                        if (ssid != null && !ssid.contains("unknown ssid")) n.wifiName = ssid.replace("\"", "");
                        n.wifiMbps = wi.getLinkSpeed();
                    }
                }
            } catch (SecurityException | NullPointerException ignored) { }
            return n;
        }

        String label(Context c) {
            return ETHERNET.equals(type) ? c.getString(R.string.ethernet) : WIFI.equals(type) ? c.getString(R.string.wifi) : c.getString(R.string.network);
        }
    }

    static Sheet network(Context c, Ui ui, Palette pal) {
        Net n = Net.read(c);
        Sheet s = new Sheet(c, ui, pal, c.getString(R.string.network), n.type.isEmpty() ? c.getString(R.string.not_connected) : n.internet ? c.getString(R.string.net_ok) : c.getString(R.string.net_no_internet));

        LinearLayout card = new LinearLayout(c);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(ui.px(24), ui.px(22), ui.px(24), ui.px(22));
        card.setBackground(Sheet.box(pal.tile, ui.px(30)));
        LinearLayout top = new LinearLayout(c);
        top.setOrientation(LinearLayout.HORIZONTAL);
        TextView kind = ui.text(n.type.isEmpty() ? c.getString(R.string.no_network) : n.label(c), 25, pal.text, 600);
        top.addView(kind, new LinearLayout.LayoutParams(0, -2, 1f));
        if (!n.type.isEmpty()) {
            TextView pill = ui.text(n.internet ? c.getString(R.string.active) : c.getString(R.string.no_internet_pill), 21, n.internet ? pal.focus : 0xFFF59E0B, 700);
            top.addView(pill);
        }
        card.addView(top, new LinearLayout.LayoutParams(-1, -2));
        addFact(c, ui, pal, card, c.getString(R.string.address), n.ip.isEmpty() ? "—" : n.ip);
        if (WIFI.equals(n.type)) {
            addFact(c, ui, pal, card, c.getString(R.string.wifi_name), n.wifiName.isEmpty() ? c.getString(R.string.name_unavailable) : n.wifiName);
            if (n.wifiMbps > 0) addFact(c, ui, pal, card, c.getString(R.string.speed), c.getString(R.string.mbits, n.wifiMbps));
        } else if (ETHERNET.equals(n.type)) {
            addFact(c, ui, pal, card, c.getString(R.string.link), c.getString(R.string.cable));
        }
        s.box.addView(card, new LinearLayout.LayoutParams(-1, -2));

        s.section(c.getString(R.string.wifi));
        s.row(c.getString(R.string.wifi_networks), c.getString(R.string.wifi_networks_sub), 0,
                () -> Apps.action(c, Settings.ACTION_WIFI_SETTINGS, Settings.ACTION_WIRELESS_SETTINGS, Settings.ACTION_SETTINGS));
        s.spacer();
        s.row(c.getString(R.string.tv_network_settings), null, 0,
                () -> Apps.action(c, Settings.ACTION_WIRELESS_SETTINGS, Settings.ACTION_SETTINGS));
        return s;
    }

    private static void addFact(Context c, Ui ui, Palette pal, LinearLayout card, String k, String v) {
        LinearLayout r = new LinearLayout(c);
        r.setOrientation(LinearLayout.HORIZONTAL);
        TextView a = ui.text(k, 22, pal.sec, 400);
        r.addView(a, new LinearLayout.LayoutParams(ui.px(170), -2));
        TextView b = ui.text(v, 22, pal.text, 500);
        r.addView(b, new LinearLayout.LayoutParams(0, -2, 1f));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = ui.px(12);
        card.addView(r, p);
    }

    // ---- Ingressi ------------------------------------------------------------------------------

    static final class Input {
        String id, name, port, label = "";
        boolean hdmi, tuner, connected, standby;
    }

    /** Gli ingressi della TV: un'unica voce per i sintonizzatori, gli HDMI col nome del dispositivo CEC. */
    static List<Input> inputs(Context c) {
        List<Input> out = new ArrayList<>();
        TvInputManager tim = c.getSystemService(TvInputManager.class);
        if (tim == null) return out;
        List<TvInputInfo> all;
        try { all = tim.getTvInputList(); } catch (RuntimeException e) { return out; }
        Map<String, TvInputInfo> children = new HashMap<>();
        for (TvInputInfo i : all) if (i.getParentId() != null) children.put(i.getParentId(), i);
        boolean tunerAdded = false;
        for (TvInputInfo i : all) {
            if (i.getParentId() != null || i.isHidden(c)) continue;
            int type = i.getType();
            if (type == TvInputInfo.TYPE_TUNER) {
                if (tunerAdded) continue;
                tunerAdded = true;
                Input in = new Input();
                in.id = i.getId(); in.tuner = true; in.name = c.getString(R.string.live_tv); in.port = c.getString(R.string.antenna); in.connected = true;
                out.add(0, in);
                continue;
            }
            if (type == TvInputInfo.TYPE_OTHER) continue;
            Input in = new Input();
            TvInputInfo child = children.get(i.getId());
            in.id = (child != null ? child : i).getId();
            CharSequence port = i.loadCustomLabel(c);
            if (port == null || port.length() == 0) port = i.loadLabel(c);
            in.port = port == null ? c.getString(R.string.input_generic) : port.toString();
            in.hdmi = type == TvInputInfo.TYPE_HDMI;
            CharSequence own = i.loadLabel(c);
            if (own != null) in.label = own.toString();
            CharSequence dev = child == null ? null : child.loadLabel(c);
            in.name = dev != null && dev.length() > 0 ? dev.toString() : in.port;
            int state;
            try { state = tim.getInputState(in.id); } catch (RuntimeException e) { state = TvInputManager.INPUT_STATE_CONNECTED; }
            in.connected = state == TvInputManager.INPUT_STATE_CONNECTED || child != null;
            in.standby = state == TvInputManager.INPUT_STATE_CONNECTED_STANDBY;
            out.add(in);
        }
        return out;
    }

    static Sheet inputs(Context c, Ui ui, Palette pal, String liveTv, Host host) {
        Sheet s = new Sheet(c, ui, pal, c.getString(R.string.inputs), c.getString(R.string.inputs_sub));
        List<Input> list = inputs(c);
        final List<Sheet.Item> hiddenRows = new ArrayList<>();
        for (Input in : list) {
            String sub = in.tuner ? c.getString(R.string.antenna) : in.name.equals(in.port)
                    ? c.getString(in.connected ? R.string.input_connected : in.standby ? R.string.input_standby : R.string.input_nothing)
                    : in.port + (in.connected ? c.getString(R.string.on_suffix) : in.standby ? c.getString(R.string.standby_suffix) : "");
            int dot = in.connected ? pal.focus : pal.line;
            final Input target = in;
            Sheet.Item row = s.row(in.name, sub, dot, () -> { host.close(); switchTo(c, target, liveTv); });
            if (!in.connected && !in.standby && !in.tuner) { row.setVisibility(View.GONE); hiddenRows.add(row); }
        }
        if (list.isEmpty()) s.row(c.getString(R.string.no_inputs), c.getString(R.string.no_inputs_sub), 0, () -> { });
        if (!hiddenRows.isEmpty()) {
            s.spacer();
            final Sheet.Item more = s.row(c.getString(R.string.other_inputs, hiddenRows.size()), c.getString(R.string.other_inputs_sub), 0, () -> { });
            more.setOnClickListener(v -> {
                for (Sheet.Item r : hiddenRows) r.setVisibility(View.VISIBLE);
                more.setVisibility(View.GONE);
                hiddenRows.get(0).requestFocus();
            });
        }
        return s;
    }

    /** The HDMI input with this number; null where the TV has none. */
    static Input hdmi(Context c, int number) {
        int n = 0;
        Input nth = null;
        for (Input in : inputs(c)) {
            if (!in.hdmi) continue;
            // Its own label says the number, whatever name it was given; else the order counts.
            if (in.label.replace(" ", "").toUpperCase(java.util.Locale.ROOT).contains("HDMI" + number)) return in;
            if (++n == number) nth = in;
        }
        return nth;
    }

    static void switchTo(Context c, Input in, String liveTv) {
        if (in.tuner) {
            if (!liveTv.isEmpty()) { Apps.open(c, liveTv); return; }
            Intent i = new Intent(Intent.ACTION_VIEW, TvContract.buildChannelsUriForInput(in.id)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            try { c.startActivity(i); } catch (ActivityNotFoundException ignored) { }
            return;
        }
        Intent i = new Intent(Intent.ACTION_VIEW, TvContract.buildChannelUriForPassthroughInput(in.id)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try { c.startActivity(i); } catch (ActivityNotFoundException e) {
            if (!liveTv.isEmpty()) Apps.open(c, liveTv);
        }
    }
}
