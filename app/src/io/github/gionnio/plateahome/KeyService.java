package io.github.gionnio.plateahome;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.accessibility.AccessibilityEvent;

import java.util.Set;

/**
 * Optional remote-button service. Some remotes have buttons that only the stock launcher handles (the gear on Google
 * TV sticks) or that open an app that was disabled (YouTube): with the stock launcher off they do nothing. This
 * service sees the key before the system does, and handles only the keys listed under "keys" in the TV's config:
 * every other key (D-pad, Home, Back, the other app buttons) goes on untouched. It reads no screen content. platea-home.sh turns it on only when the config has "keys".
 *
 * While a key filter is on, Android doesn't repeat a held key. For the arrows this service adds the repeats. Volume is
 * handled before the filter on some TVs (TCL 65C8L), so the service never sees it: with "volume_pauses_keys" it stops
 * filtering for PAUSE_MS after each volume change instead. The first press moves one step, a press or hold right after
 * repeats as usual, and the buttons under "keys" wait for the pause to end. (Idea: CleanYourTV's volume_pauses_filter.)
 *
 * "keys_filter_in" is the cleaner way out: a list of apps in front of which the keys are filtered. In every other app
 * nothing is filtered, so held keys work as from the factory, and an app that gets one of the buttons hands it over
 * through KeyActivity (Platea and Platea Home do). Only then it listens to one event: which app came to the front.
 *
 * "redirects" does without key filtering altogether: the stock launcher stays on and answers its buttons, and when one
 * of its screens comes up (its Home, its quick settings) this service puts ours in its place.
 */
public final class KeyService extends AccessibilityService {

    private static final long HOLD_MS = 400, STEP_MS = 90, MAX_HOLD_MS = 15_000, PAUSE_MS = 3_000, REDIRECT_MS = 700,
            CLOSE_MS = 250, CLOSED_MS = 500, BOOT_MS = 180_000;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private int arrow;
    private long arrowSince, redirected;
    /** The last screen that announced itself, "package/class"; and what opens once the one being swapped has closed. */
    private String screen = "", next;
    private boolean listening;
    /** One of our own windows has the focus. Main thread only, like everything here. */
    private static boolean ownFocus;
    private static KeyService running;
    /** False while an app outside "keys_filter_in" is in front. */
    private boolean wanted = true;

    private final Runnable arrowStep = new Runnable() {
        @Override public void run() {
            // The cap is for a release that never arrives, e.g. a remote that drops off Bluetooth.
            if (arrow == 0 || SystemClock.uptimeMillis() - arrowSince > MAX_HOLD_MS) return;
            if (performGlobalAction(arrow)) handler.postDelayed(this, STEP_MS);
        }
    };
    private final Runnable resume = () -> filter(wanted);
    private final BroadcastReceiver volume = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            handler.removeCallbacks(resume);
            handler.postDelayed(resume, PAUSE_MS);
            filter(false);
        }
    };

    @Override protected void onServiceConnected() {
        running = this;
        AccessibilityServiceInfo info = getServiceInfo();
        if ((Config.get(this).keysFilterIn != null || !Config.get(this).redirects.isEmpty()) && info != null) {
            info.eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED;   // which app is in front, nothing else
            info.notificationTimeout = 0;   // one second in the XML, for the build that wants no events
            setServiceInfo(info);
            front(ownFocus ? getPackageName() : "");
            // At power-on the stock Home is there before this service, and won't announce itself again.
            if (Config.get(this).redirects.containsValue("home") && SystemClock.elapsedRealtime() < BOOT_MS) KeyActivity.run(this, "home");
        }
        if (listening || !Config.get(this).volumePausesKeys) return;
        // A protected system broadcast: Android 14 needs no exported flag.
        registerReceiver(volume, new IntentFilter("android.media.VOLUME_CHANGED_ACTION"));
        listening = true;
    }

    @Override public void onDestroy() {
        running = null;
        handler.removeCallbacksAndMessages(null);
        if (listening) unregisterReceiver(volume);
        super.onDestroy();
    }

    private void filter(boolean on) {
        AccessibilityServiceInfo info = getServiceInfo();
        if (info == null) return;
        int flag = AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS;
        if (((info.flags & flag) != 0) == on) return;
        if (!on) holdArrow(null);   // its release won't come here
        info.flags ^= flag;
        setServiceInfo(info);
    }

    /** The system handles the press itself; only the repeats of a held arrow are added (Android 13 and later). */
    private void holdArrow(KeyEvent e) {
        handler.removeCallbacks(arrowStep);
        arrow = 0;
        if (e == null || Build.VERSION.SDK_INT < 33 || e.getAction() != KeyEvent.ACTION_DOWN || e.getRepeatCount() > 0) return;
        switch (e.getKeyCode()) {
            case KeyEvent.KEYCODE_DPAD_UP: arrow = GLOBAL_ACTION_DPAD_UP; break;
            case KeyEvent.KEYCODE_DPAD_DOWN: arrow = GLOBAL_ACTION_DPAD_DOWN; break;
            case KeyEvent.KEYCODE_DPAD_LEFT: arrow = GLOBAL_ACTION_DPAD_LEFT; break;
            case KeyEvent.KEYCODE_DPAD_RIGHT: arrow = GLOBAL_ACTION_DPAD_RIGHT; break;
            default: return;
        }
        arrowSince = SystemClock.uptimeMillis();
        handler.postDelayed(arrowStep, HOLD_MS);
    }

    @Override protected boolean onKeyEvent(KeyEvent e) {
        String target = Config.get(this).keys.get(e.getKeyCode());
        if (target == null) {
            holdArrow(e);
            return false;
        }
        // Consume both halves of the press; act once, on the first down.
        if (e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0) KeyActivity.run(this, target);
        return true;
    }

    /** Only with "keys_filter_in": filter while one of those apps is in front, and let go in all the others. */
    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        CharSequence front = event.getPackageName();
        // SystemUI: the volume bar and toasts, over an app that stays in front. A bare layout is part of a screen, not one.
        if (front == null || "com.android.systemui".contentEquals(front)) return;
        if (redirect(front, event.getClassName())) return;
        // A late event from the app just left must not undo what our own window knows (ownFocus).
        if (!ownFocus) front(front.toString());
    }

    /**
     * The stock launcher's Home stays below ours. Its quick settings have to close first, or they would be there again
     * when ours close: a Back once their window takes keys (before that it is lost), and ours only when they are gone
     * (or the Back would close ours). No Back if they are no longer in front: it would reach the film behind.
     */
    private boolean redirect(CharSequence pkg, CharSequence cls) {
        screen = pkg + "/" + cls;
        String target = Config.get(this).redirects.get(screen);
        if (target == null) {
            if (next != null) openNext();
            return false;
        }
        long now = SystemClock.uptimeMillis();
        if (now - redirected < REDIRECT_MS) return true;   // the same screen can announce itself twice
        redirected = now;
        if ("home".equals(target)) { KeyActivity.run(this, target); return true; }
        final String closing = screen;
        handler.postDelayed(() -> {
            if (!closing.equals(screen)) return;
            next = target;
            performGlobalAction(GLOBAL_ACTION_BACK);
            handler.postDelayed(openNext, CLOSED_MS);   // an app behind that doesn't announce itself
        }, CLOSE_MS);
        return true;
    }

    private final Runnable openNext = this::openNext;

    private void openNext() {
        handler.removeCallbacks(openNext);
        String target = next;
        next = null;
        if (target != null) KeyActivity.run(this, target);
    }

    private void front(String pkg) {
        Set<String> in = Config.get(this).keysFilterIn;
        if (in == null) return;
        wanted = in.contains(pkg);
        handler.removeCallbacks(resume);
        filter(wanted);
    }

    /** Platea Home's own screens say it themselves, at once: the events can come a second late, or not at all. */
    static void ownFocus(Context c, boolean focused) {
        ownFocus = focused;
        KeyService s = running;
        if (s != null) s.front(focused ? c.getPackageName() : "");
    }

    @Override public void onInterrupt() { }
}
