package kr.haru.diary;
import android.app.*;
import android.content.*;
import android.os.Build;
import java.text.SimpleDateFormat;
import java.util.*;

/** 매일 정한 현지 시각에 일기 알림을 띄운다. */
public class AlarmReceiver extends BroadcastReceiver {
  static final String RING = "kr.haru.diary.RING", CH = "diary";
  static final String[] ASK = {"오늘 제일 많이 웃은 순간은?", "오늘 먹은 것 중에 최고는?", "오늘 하루에 제목을 붙인다면?", "오늘 새로 알게 된 건?", "오늘 고마웠던 사람은?", "오늘 가장 편했던 시간은?", "내일 꼭 하고 싶은 한 가지는?"};
  static SharedPreferences pref(Context c) { return c.getSharedPreferences("haru", Context.MODE_PRIVATE); }

  static void schedule(Context c) {
    AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
    PendingIntent pi = PendingIntent.getBroadcast(c, 1, new Intent(c, AlarmReceiver.class).setAction(RING), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    am.cancel(pi);
    SharedPreferences p = pref(c);
    if (!p.getBoolean("on", true)) return;
    Calendar t = Calendar.getInstance();
    t.set(Calendar.HOUR_OF_DAY, p.getInt("h", 21)); t.set(Calendar.MINUTE, p.getInt("m", 0)); t.set(Calendar.SECOND, 0); t.set(Calendar.MILLISECOND, 0);
    if (t.getTimeInMillis() <= System.currentTimeMillis() + 1000) t.add(Calendar.DAY_OF_MONTH, 1);
    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t.getTimeInMillis(), pi);
  }

  static void channel(Context c) { channel(c, CH, "일기 알림"); }
  static void channel(Context c, String id, String name) {
    try {
      Class<?> k = Class.forName("android.app.NotificationChannel");
      Object ch = k.getConstructor(String.class, CharSequence.class, int.class).newInstance(id, name, 3);
      NotificationManager.class.getMethod("createNotificationChannel", k).invoke(c.getSystemService(Context.NOTIFICATION_SERVICE), ch);
    } catch (Exception e) { android.util.Log.e("haru", "channel", e); }
  }

  @Override public void onReceive(Context c, Intent in) {
    if (RING.equals(in.getAction())) {
      String today = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
      if (pref(c).getBoolean("on", true) && !today.equals(pref(c).getString("written", ""))) notifyNow(c);
    }
    schedule(c); AiJob.schedule(c);
  }

  static Notification.Builder builder(Context c, String id) {
    try { return Notification.Builder.class.getConstructor(Context.class, String.class).newInstance(c, id); } catch (Exception e) { android.util.Log.e("haru", "builder", e); return new Notification.Builder(c); }
  }
  static void notifyNow(Context c) {
    channel(c);
    Notification.Builder b = builder(c, CH);
    Intent open = new Intent(c, MainActivity.class).putExtra("view", "diary").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
    String q = ASK[Calendar.getInstance().get(Calendar.DAY_OF_YEAR) % ASK.length];
    b.setSmallIcon(R.mipmap.ic_note).setColor(0xFF17181C).setContentTitle("오늘 일기 쓸 시간이에요").setContentText(q).setAutoCancel(true)
     .setContentIntent(PendingIntent.getActivity(c, 2, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
    try { ((NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE)).notify(7, b.build()); } catch (SecurityException e) { android.util.Log.w("haru", "no permission"); }
  }
}
