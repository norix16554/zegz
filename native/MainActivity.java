package com.norix.seance;

import android.Manifest;
import android.content.Context;
import android.os.Build;
import android.os.Bundle;
import android.view.KeyEvent;
import android.webkit.JavascriptInterface;
import com.getcapacitor.BridgeActivity;

public class MainActivity extends BridgeActivity {
  @Override
  public void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    final Context ctx = getApplicationContext();
    if (Build.VERSION.SDK_INT >= 33) {
      requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
    }
    getBridge().getWebView().addJavascriptInterface(new Object() {
      @JavascriptInterface public void sync(String csv) { RestService.sync(ctx, csv); }
      @JavascriptInterface public void startRest(int sec) { RestService.startRest(ctx, sec); }
      @JavascriptInterface public void cancelRest() { RestService.cancelRest(); }
      @JavascriptInterface public void stop() { RestService.stopAll(ctx); }
      @JavascriptInterface public int pull() { return RestService.pull(); }
      @JavascriptInterface public int restLeftMs() { return (int) RestService.restLeftMs(); }
      @JavascriptInterface public void vibrate(String pattern) {
        try {
          String[] parts = pattern.split(",");
          long[] p = new long[parts.length];
          for (int i = 0; i < parts.length; i++) p[i] = Long.parseLong(parts[i].trim());
          android.os.Vibrator v = (android.os.Vibrator) ctx.getSystemService(Context.VIBRATOR_SERVICE);
          if (v == null) return;
          if (Build.VERSION.SDK_INT >= 26) v.vibrate(android.os.VibrationEffect.createWaveform(p, -1)); else v.vibrate(p, -1);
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
