package io.github.gionnio.plateahome;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.KeyEvent;
import android.view.accessibility.AccessibilityEvent;

/**
 * Optional remote-button service. Some remotes have buttons that only the stock launcher handles (the gear on Google
 * TV sticks) or that open an app that was disabled (YouTube): with the stock launcher off they do nothing. This
 * service sees the key before the system does, and handles only the keys listed under "keys" in the TV's config:
 * every other key (D-pad, Home, Back, the other app buttons) goes on untouched. It reads no screen content and
 * listens to no accessibility events. platea-home.sh turns it on only when the config has "keys".
 *
 * While a key filter is on, Android doesn't repeat a held key. For the arrows this service adds the repeats. Volume is
 * handled before the filter on some TVs (TCL 65C8L), so the service never sees it: with "volume_pauses_keys" it stops
 * filtering for PAUSE_MS after each volume change instead. The first press moves one step, a press or hold right after
 * repeats as usual, and the buttons under "keys" wait for the pause to end. (Idea: CleanYourTV's volume_pauses_filter.)
 */
public final class KeyService extends AccessibilityService {

    private static final long HOLD_MS = 400, STEP_MS = 90, MAX_HOLD_MS = 15_000, PAUSE_MS = 3_000;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private int arrow;
    private long arrowSince;
    private boolean listening;

    private final Runnable arrowStep = new Runnable() {
        @Override public void run() {
            // The cap is for a release that never arrives, e.g. a remote that drops off Bluetooth.
            if (arrow == 0 || SystemClock.uptimeMillis() - arrowSince > MAX_HOLD_MS) return;
            if (performGlobalAction(arrow)) handler.postDelayed(this, STEP_MS);
        }
    };
    private final Runnable resume = () -> filter(true);
    private final BroadcastReceiver volume = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            handler.removeCallbacks(resume);
            handler.postDelayed(resume, PAUSE_MS);
            filter(false);
        }
    };

    @Override protected void onServiceConnected() {
        if (listening || !Config.get(this).volumePausesKeys) return;
        // A protected system broadcast: Android 14 needs no exported flag.
        registerReceiver(volume, new IntentFilter("android.media.VOLUME_CHANGED_ACTION"));
        listening = true;
    }

    @Override public void onDestroy() {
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
        if (e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0) run(target);
        return true;
    }

    private void run(String target) {
        if ("settings".equals(target)) {
            Apps.action(this, Settings.ACTION_SETTINGS);
        } else if ("quick".equals(target)) {
            // Over the app in front, which stays where it was.
            Intent i = new Intent(this, QuickActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            try { startActivity(i); } catch (ActivityNotFoundException ignored) { }
        } else if ("home".equals(target)) {
            Intent i = new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            try { startActivity(i); } catch (ActivityNotFoundException ignored) { }
        } else if ("apps".equals(target)) {
            Intent i = new Intent(this, AppsActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            try { startActivity(i); } catch (ActivityNotFoundException ignored) { }
        } else if (target.contains("://")) {
            // A link to one screen of an app, e.g. the live TV app's programme guide.
            Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(target)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            try { startActivity(i); } catch (ActivityNotFoundException | SecurityException ignored) { }
        } else {
            Apps.open(this, target);
        }
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent event) { }

    @Override public void onInterrupt() { }
}
