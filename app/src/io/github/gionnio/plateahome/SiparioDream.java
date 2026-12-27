package io.github.gionnio.plateahome;

import android.service.dreams.DreamService;

/** Sipario as the TV's screen saver (SiparioView). */
public final class SiparioDream extends DreamService {
    @Override public void onAttachedToWindow() {
        super.onAttachedToWindow();
        setInteractive(false);
        setFullscreen(true);
        setContentView(new SiparioView(this));
    }
}
