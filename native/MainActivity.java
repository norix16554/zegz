package com.norix.seance;

import android.os.Build;
import android.os.Bundle;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.view.KeyEvent;
import android.webkit.JavascriptInterface;
import com.getcapacitor.BridgeActivity;

public class MainActivity extends BridgeActivity {
  @Override
  public void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    final Vibrator vib = (Vibrator) getSystemService(VIBRATOR_SERVICE);
    getBridge().getWebView().addJavascriptInterface(new Object() {
      @JavascriptInterface
      public void vibrate(String pattern) {
        try {
          String[] parts = pattern.split(",");
          long[] p = new long[parts.length];
          for (int i = 0; i < parts.length; i++) p[i] = Long.parseLong(parts[i].trim());
          if (vib == null) return;
          if (Build.VERSION.SDK_INT >= 26) vib.vibrate(VibrationEffect.createWaveform(p, -1));
          else vib.vibrate(p, -1);
        } catch (Exception e) { }
      }
    }, "NativeApp");
  }

  @Override
  public boolean dispatchKeyEvent(KeyEvent event) {
    if (event.getKeyCode() == KeyEvent.KEYCODE_VOLUME_UP) {
      if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
        getBridge().getWebView().evaluateJavascript("window.onVolumeUp&&window.onVolumeUp()", null);
      }
      return true;
    }
    return super.dispatchKeyEvent(event);
  }
}
