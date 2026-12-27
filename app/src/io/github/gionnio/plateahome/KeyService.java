package io.github.gionnio.plateahome;

import android.accessibilityservice.AccessibilityService;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.media.AudioManager;
import android.net.Uri;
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
 * every other key (D-pad, Home, Back, the other app buttons) goes on untouched. Volume goes on too, but Android stops
 * repeating a held key while a key filter is on, so while Volume is held this service adds the repeats itself. It
 * reads no screen content
 * and listens to no accessibility events. platea-home.sh turns it on only when the config has "keys".
 */
public final class KeyService extends AccessibilityService {

    private static final long HOLD_MS = 400, STEP_MS = 70, MAX_HOLD_MS = 10_000;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private int volumeKey;
    private long volumeSince;
    private final Runnable volumeStep = new Runnable() {
        @Override public void run() {
            AudioManager audio = getSystemService(AudioManager.class);
            // The cap is for a release that never arrives, e.g. a remote that drops off Bluetooth.
            if (audio == null || volumeKey == 0 || SystemClock.uptimeMillis() - volumeSince > MAX_HOLD_MS) return;
            audio.adjustSuggestedStreamVolume(
                    volumeKey == KeyEvent.KEYCODE_VOLUME_UP ? AudioManager.ADJUST_RAISE : AudioManager.ADJUST_LOWER,
                    AudioManager.USE_DEFAULT_STREAM_TYPE, AudioManager.FLAG_SHOW_UI);
            handler.postDelayed(this, STEP_MS);
        }
    };

    /** The system handles the press itself; only the repeats of a held key are added here. */
    private void holdVolume(KeyEvent e) {
        handler.removeCallbacks(volumeStep);
        volumeKey = 0;
        // repeatCount > 0: this TV repeats by itself, leave it alone.
        if (e.getAction() != KeyEvent.ACTION_DOWN || e.getRepeatCount() > 0) return;
        volumeKey = e.getKeyCode();
        volumeSince = SystemClock.uptimeMillis();
        handler.postDelayed(volumeStep, HOLD_MS);
    }

    @Override public void onDestroy() {
        handler.removeCallbacks(volumeStep);
        super.onDestroy();
    }

    @Override protected boolean onKeyEvent(KeyEvent e) {
        String target = Config.get(this).keys.get(e.getKeyCode());
        if (target == null) {
            int code = e.getKeyCode();
            if (code == KeyEvent.KEYCODE_VOLUME_UP || code == KeyEvent.KEYCODE_VOLUME_DOWN) holdVolume(e);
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
