package com.norix.seance;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;
import android.media.VolumeProvider;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import java.util.ArrayList;

public class RestService extends Service {
  static RestService inst;
  static final ArrayList<Integer> queue = new ArrayList<>();
  static final ArrayList<String> labels = new ArrayList<>();
  static int pending = 0;
  static String next() { synchronized (RestService.class) { return labels.isEmpty() ? "Volume + quand ta série est finie" : labels.get(0); } }
  static long endAt = 0;

  Handler h;
  Vibrator vib;
  MediaSession ms;
  volatile boolean run = true;
  final Runnable tickTask = new Runnable() {
    public void run() {
      if (endAt <= 0) return;
      long left = endAt - System.currentTimeMillis();
      if (left > 2500) tick();
      if (left > 10000) h.postDelayed(this, 10000);
    }
  };
  final Runnable endTask = new Runnable() {
    public void run() {
      endAt = 0;
      vibrate(new long[]{0, 350, 150, 350, 150, 600});
      notif("Repos terminé", "Prochaine : " + next(), 0);
      alertEnd();
      releaseWl();
    }
  };

  static synchronized void ensure(Context c) {
    if (inst != null) return;
    Intent i = new Intent(c, RestService.class);
    if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i); else c.startService(i);
  }

  static synchronized void sync(Context c, String csv, String lab) {
    queue.clear();
    labels.clear();
    if (lab != null && lab.length() > 0) { for (String l : lab.split("\n")) labels.add(l); }
    final RestService cur = inst;
    if (cur != null) cur.h.post(new Runnable() { public void run() { if (endAt <= 0) cur.notif("Séance en cours", "Prochaine : " + next(), 0); } });
    if (csv != null && csv.length() > 0) {
      for (String p : csv.split(",")) {
        try { queue.add(Integer.parseInt(p.trim())); } catch (Exception e) { }
      }
      ensure(c);
    }
  }

  static synchronized void stopAll(Context c) {
    queue.clear();
    if (inst != null) { final RestService s = inst; s.h.post(new Runnable() { public void run() { s.shutdown(); } }); }
  }

  static synchronized void startRest(Context c, final int sec) {
    ensure(c);
    waitInst(new Runnable() { public void run() { inst.beginRest(sec); } });
  }

  static synchronized void cancelRest() {
    if (inst != null) { final RestService s = inst; s.h.post(new Runnable() { public void run() { s.endRest(); } }); }
  }

  static void waitInst(final Runnable r) {
    final Handler m = new Handler(Looper.getMainLooper());
    m.post(new Runnable() {
      int tries = 0;
      public void run() {
        if (inst != null) r.run();
        else if (tries++ < 50) m.postDelayed(this, 100);
      }
    });
  }

  static synchronized int pull() { int n = pending; pending = 0; return n; }
  static long restLeftMs() { return endAt > 0 ? Math.max(0, endAt - System.currentTimeMillis()) : 0; }

  void beginRest(int sec) {
    h.removeCallbacks(endTask);
    releaseWl();
    try {
      wl = ((android.os.PowerManager) getSystemService(POWER_SERVICE)).newWakeLock(android.os.PowerManager.PARTIAL_WAKE_LOCK, "seance:rest");
      wl.acquire(sec * 1000L + 5000L);
    } catch (Exception e) { }
    endAt = System.currentTimeMillis() + sec * 1000L;
    h.postDelayed(endTask, sec * 1000L);
    h.removeCallbacks(tickTask);
    h.postDelayed(tickTask, 10000);
    notif("Repos en cours", "Ensuite : " + next(), endAt);
  }

  void endRest() {
    h.removeCallbacks(endTask);
    h.removeCallbacks(tickTask);
    releaseWl();
    endAt = 0;
    notif("Séance en cours", "Prochaine : " + next(), 0);
  }

  void vibrate(long[] p) {
    try {
      if (vib == null) return;
      if (Build.VERSION.SDK_INT >= 26) {
        AudioAttributes aa = new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build();
        vib.vibrate(VibrationEffect.createWaveform(p, -1), aa);
      } else vib.vibrate(p, -1);
    } catch (Exception e) { }
  }

  void tick() {
    try {
      if (vib == null) return;
      if (Build.VERSION.SDK_INT >= 26) {
        AudioAttributes aa = new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build();
        vib.vibrate(VibrationEffect.createOneShot(20, 70), aa);
      } else vib.vibrate(20);
    } catch (Exception e) { }
  }

  android.os.PowerManager.WakeLock wl;
  void releaseWl() { try { if (wl != null && wl.isHeld()) wl.release(); } catch (Exception e) { } wl = null; }

  void alertEnd() {
    try {
      NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
      if (Build.VERSION.SDK_INT >= 26) {
        NotificationChannel c = new NotificationChannel("fin", "Fin de repos", NotificationManager.IMPORTANCE_HIGH);
        c.enableVibration(true);
        c.setVibrationPattern(new long[]{0, 350, 150, 350, 150, 600});
        c.setSound(null, null);
        c.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        nm.createNotificationChannel(c);
      }
      Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(this, "fin") : new Notification.Builder(this);
      b.setSmallIcon(android.R.drawable.ic_lock_idle_alarm).setContentTitle("Repos terminé").setContentText("Prochaine : " + next()).setAutoCancel(true).setCategory(Notification.CATEGORY_ALARM).setTimeoutAfter(15000);
      Intent open = new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
      b.setContentIntent(android.app.PendingIntent.getActivity(this, 1, open, android.app.PendingIntent.FLAG_IMMUTABLE));
      nm.notify(2, b.build());
    } catch (Exception e) { }
  }

  Notification build(String title, String text, long countdownEnd) {
    Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(this, "seance2") : new Notification.Builder(this);
    b.setSmallIcon(android.R.drawable.ic_lock_idle_alarm).setContentTitle(title).setContentText(text).setOngoing(true).setOnlyAlertOnce(true).setVisibility(Notification.VISIBILITY_PUBLIC);
    if (countdownEnd > 0 && Build.VERSION.SDK_INT >= 24) {
      b.setUsesChronometer(true).setChronometerCountDown(true).setWhen(countdownEnd).setShowWhen(true);
    }
    Intent open = new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
    int fl = Build.VERSION.SDK_INT >= 23 ? android.app.PendingIntent.FLAG_IMMUTABLE : 0;
    b.setContentIntent(android.app.PendingIntent.getActivity(this, 0, open, fl));
    return b.build();
  }

  void notif(String title, String text, long countdownEnd) {
    NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
    try { nm.notify(1, build(title, text, countdownEnd)); } catch (Exception e) { }
  }

  @Override
  public void onCreate() {
    super.onCreate();
    inst = this;
    h = new Handler(Looper.getMainLooper());
    vib = (Vibrator) getSystemService(VIBRATOR_SERVICE);
    if (Build.VERSION.SDK_INT >= 26) {
      NotificationChannel ch = new NotificationChannel("seance2", "Séance en cours", NotificationManager.IMPORTANCE_DEFAULT);
      ch.setSound(null, null);
      ch.enableVibration(false);
      ch.setShowBadge(false);
      ch.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
      ((NotificationManager) getSystemService(NOTIFICATION_SERVICE)).createNotificationChannel(ch);
    }
    Notification n = build("Séance en cours", "Prochaine : " + next(), 0);
    if (Build.VERSION.SDK_INT >= 29) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
    else startForeground(1, n);

    ms = new MediaSession(this, "seance");
    ms.setPlaybackToRemote(new VolumeProvider(VolumeProvider.VOLUME_CONTROL_RELATIVE, 100, 50) {
      @Override
      public void onAdjustVolume(int direction) {
        if (direction > 0) handleUp();
      }
    });
    ms.setPlaybackState(new PlaybackState.Builder()
      .setActions(PlaybackState.ACTION_PLAY | PlaybackState.ACTION_PAUSE)
      .setState(PlaybackState.STATE_PLAYING, 0, 1f).build());
    ms.setActive(true);

    new Thread(new Runnable() {
      public void run() {
        AudioTrack t = null;
        try {
          int rate = 8000;
          int buf = AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT);
          t = new AudioTrack.Builder()
            .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
            .setAudioFormat(new AudioFormat.Builder().setSampleRate(rate).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).setEncoding(AudioFormat.ENCODING_PCM_16BIT).build())
            .setBufferSizeInBytes(buf).build();
          t.play();
          byte[] zeros = new byte[buf];
          while (run) t.write(zeros, 0, zeros.length);
        } catch (Throwable e) {
        } finally {
          try { if (t != null) { t.stop(); t.release(); } } catch (Throwable e) { }
        }
      }
    }).start();
  }

  void handleUp() {
    Integer r = null;
    synchronized (RestService.class) {
      pending++;
      if (!queue.isEmpty()) r = queue.remove(0);
      if (!labels.isEmpty()) labels.remove(0);
    }
    vibrate(new long[]{0, 60});
    if (r != null && r > 0) beginRest(r); else endRest();
  }

  void shutdown() {
    h.removeCallbacks(endTask);
    endAt = 0;
    stopForeground(true);
    stopSelf();
  }

  @Override
  public void onTaskRemoved(Intent rootIntent) { shutdown(); }

  @Override
  public void onDestroy() {
    run = false;
    try { if (ms != null) { ms.setActive(false); ms.release(); } } catch (Exception e) { }
    inst = null;
    super.onDestroy();
  }

  @Override
  public IBinder onBind(Intent i) { return null; }
}
