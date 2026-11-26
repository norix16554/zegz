package com.norix.seance;

import android.accessibilityservice.AccessibilityService;
import android.view.KeyEvent;
import android.view.accessibility.AccessibilityEvent;

public class VolumeKeyService extends AccessibilityService {
  @Override
  protected boolean onKeyEvent(KeyEvent event) {
    if (event.getKeyCode() != KeyEvent.KEYCODE_VOLUME_UP) return false;
    RestService s = RestService.inst;
    if (s == null || MainActivity.fg) return false; // pas de séance, ou appli au premier plan: comportement normal
    if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) s.handleUp();
    return true;
  }

  @Override public void onAccessibilityEvent(AccessibilityEvent e) { }
  @Override public void onInterrupt() { }
}
