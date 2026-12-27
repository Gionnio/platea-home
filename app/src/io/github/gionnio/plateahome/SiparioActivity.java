package io.github.gionnio.plateahome;

import android.app.Activity;
import android.os.Bundle;
import android.view.KeyEvent;

/**
 * Sipario started by hand from the quick panel. Some TVs (TCL) ignore Android's own "start the screen saver now", so
 * it is shown as a screen: any button but volume closes it.
 */
public final class SiparioActivity extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(new SiparioView(this));
    }

    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        int code = e.getKeyCode();
        if (code == KeyEvent.KEYCODE_VOLUME_UP || code == KeyEvent.KEYCODE_VOLUME_DOWN || code == KeyEvent.KEYCODE_VOLUME_MUTE)
            return super.dispatchKeyEvent(e);
        // On release, so the same press doesn't reach the app behind.
        if (e.getAction() == KeyEvent.ACTION_UP) finish();
        return true;
    }

    @Override protected void onStop() {
        super.onStop();
        if (!isChangingConfigurations()) finish();
    }
}
