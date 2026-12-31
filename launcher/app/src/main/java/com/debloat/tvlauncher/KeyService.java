package com.debloat.tvlauncher;

import android.accessibilityservice.AccessibilityService;
import android.content.Intent;
import android.provider.Settings;
import android.view.KeyEvent;
import android.view.accessibility.AccessibilityEvent;

/** Receives remote buttons the system does not deliver to apps and maps them. */
public class KeyService extends AccessibilityService {
    @Override protected boolean onKeyEvent(KeyEvent e) {
        // The remote's Settings button arrives as KEYCODE_NOTIFICATION (scancode 479).
        if (e.getKeyCode() != KeyEvent.KEYCODE_NOTIFICATION) return false;
        if (e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0) {
            try {
                startActivity(new Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            } catch (Exception ignored) { }
        }
        return true;
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent event) { }

    @Override public void onInterrupt() { }
}
