package com.norix.seance;

import android.Manifest;
import android.content.Context;
import android.os.Build;
import android.os.Bundle;
import android.view.KeyEvent;
import android.webkit.JavascriptInterface;
import com.getcapacitor.BridgeActivity;

public class MainActivity extends BridgeActivity {
  static volatile boolean fg = false;
  @Override public void onResume() { super.onResume(); fg = true; }
  @Override public void onPause() { fg = false; super.onPause(); }

  @Override
  public void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    final Context ctx = getApplicationContext();
    if (Build.VERSION.SDK_INT >= 33) {
      requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
    }
    getBridge().getWebView().addJavascriptInterface(new Object() {
      @JavascriptInterface public void sync(String csv, String lab) { RestService.sync(ctx, csv, lab); }
      @JavascriptInterface public void startRest(int sec) { RestService.startRest(ctx, sec); }
      @JavascriptInterface public void cancelRest() { RestService.cancelRest(); }
      @JavascriptInterface public void stop() { RestService.stopAll(ctx); }
      @JavascriptInterface public boolean notifEnabled() {
        return ((android.app.NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE)).areNotificationsEnabled();
      }
      @JavascriptInterface public void openNotif() {
        android.content.Intent i = new android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS);
        i.putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, ctx.getPackageName());
        i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK);
        ctx.startActivity(i);
      }
      @JavascriptInterface public boolean accEnabled() {
        String v = android.provider.Settings.Secure.getString(ctx.getContentResolver(), android.provider.Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        return v != null && v.contains("com.norix.seance/");
      }
      @JavascriptInterface public void openAcc() {
        android.content.Intent i = new android.content.Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS);
        i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK);
        ctx.startActivity(i);
      }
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
