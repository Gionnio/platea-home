package io.github.gionnio.plateahome;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.KeyEvent;
import android.widget.Toast;

/**
 * Remote buttons handed over by the app in front, for where KeyService filters nothing. An app that gets a button it
 * has no use for starts this activity with the key code in EXTRA_KEY; what it does is only what "keys" in the TV's
 * config says for that code, so a caller can't choose the target. It shows nothing and is gone at once.
 */
public final class KeyActivity extends Activity {
    static final String EXTRA_KEY = "key";

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        String target = Config.get(this).keys.get(getIntent().getIntExtra(EXTRA_KEY, 0));
        if (target != null) run(this, target);
        finish();
    }

    /** For Platea Home's own screens: true if the key is one of "keys" (acts once, on the first down). */
    static boolean handle(Context c, KeyEvent e) {
        String target = Config.get(c).keys.get(e.getKeyCode());
        if (target == null) return false;
        if (e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0) run(c, target);
        return true;
    }

    /** Does what "keys" says for a button. */
    static void run(Context c, String target) {
        if ("settings".equals(target)) {
            Apps.action(c, Settings.ACTION_SETTINGS);
        } else if ("quick".equals(target)) {
            // Over the app in front, which stays where it was.
            Intent i = new Intent(c, QuickActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            try { c.startActivity(i); } catch (ActivityNotFoundException ignored) { }
        } else if ("home".equals(target)) {
            Intent i = new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            try { c.startActivity(i); } catch (ActivityNotFoundException ignored) { }
        } else if ("apps".equals(target)) {
            Intent i = new Intent(c, AppsActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            try { c.startActivity(i); } catch (ActivityNotFoundException ignored) { }
        } else if ("scenes".equals(target)) {
            c.startActivity(new Intent(c, ScenesActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } else if ("sipario".equals(target)) {
            c.startActivity(new Intent(c, SiparioActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } else if (target.matches("hdmi:[1-9]")) {
            Panels.Input in = Panels.hdmi(c, target.charAt(5) - '0');
            if (in != null) Panels.switchTo(c, in, Config.get(c).liveTv);
            else Toast.makeText(c, c.getString(R.string.no_inputs), Toast.LENGTH_SHORT).show();
        } else if (target.contains("://")) {
            // A link to one screen of an app, e.g. the live TV app's programme guide.
            Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(target)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            try { c.startActivity(i); } catch (ActivityNotFoundException | SecurityException ignored) { }
        } else {
            Apps.open(c, target);
        }
    }
}
