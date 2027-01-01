package kr.haru.diary;
import android.app.Notification;
import android.content.*;
import android.os.Bundle;
import android.provider.Settings;
import android.service.notification.*;
import java.util.*;
import java.util.regex.Pattern;
import org.json.*;

/** 사용자가 고른 앱의 알림 가운데 금액과 결제 말이 같이 있는 것만 모아 둔다. 나머지는 저장하지 않고, 폰 밖으로 보내지 않는다. */
public class PayListener extends NotificationListenerService {
  static final Pattern MONEY = Pattern.compile("[\\d,]\\s*원|\\d\\s*(달러|유로|엔|파운드|코루나|포린트|프랑|위안|바트|동|USD|EUR|JPY|GBP|CZK|HUF|CHF|CNY|THB|VND)");
  static final Pattern WORD = Pattern.compile("승인|이용금액|일시불|할부|결제|사용|출금|이체|송금|보냈|보냄|입금|받았|받음|들어왔|취소|환불");
  static final Object LOCK = new Object();
  static final ArrayDeque<String> recent = new ArrayDeque<String>();

  static Set<String> apps(Context c) { return new LinkedHashSet<String>(AlarmReceiver.pref(c).getStringSet("payApps", Collections.<String>emptySet())); }
  static boolean access(Context c) {
    String s = Settings.Secure.getString(c.getContentResolver(), "enabled_notification_listeners");
    if (s != null) for (String x : s.split(":")) { ComponentName n = ComponentName.unflattenFromString(x); if (n != null && n.getPackageName().equals(c.getPackageName())) return true; }
    return false;
  }
  static String str(CharSequence s) { return s == null ? "" : s.toString(); }

  @Override public void onNotificationPosted(StatusBarNotification sb) {
    try {
      SharedPreferences p = AlarmReceiver.pref(this);
      if (!p.getBoolean("payOn", false) || !apps(this).contains(sb.getPackageName())) return;
      Notification n = sb.getNotification();
      if (n == null || n.extras == null || (n.flags & Notification.FLAG_GROUP_SUMMARY) != 0) return;
      Bundle e = n.extras;
      String title = str(e.getCharSequence(Notification.EXTRA_TITLE)), text = str(e.getCharSequence(Notification.EXTRA_TEXT)), big = str(e.getCharSequence(Notification.EXTRA_BIG_TEXT));
      if (big.length() > text.length()) text = big;
      String all = title + "\n" + text;
      if (all.length() > 1500 || !MONEY.matcher(all).find() || !WORD.matcher(all).find()) return;
      String id = sb.getKey() + "|" + all;
      synchronized (LOCK) {
        if (recent.contains(id)) return; // 같은 알림이 다시 그려진 것
        recent.add(id); if (recent.size() > 60) recent.poll();
        JSONArray q = new JSONArray(p.getString("payQ", "[]"));
        JSONArray keep = new JSONArray(); for (int i = Math.max(0, q.length() - 199); i < q.length(); i++) keep.put(q.get(i));
        keep.put(new JSONObject().put("p", sb.getPackageName()).put("t", title).put("b", text).put("at", sb.getPostTime()));
        p.edit().putString("payQ", keep.toString()).commit();
      }
      MainActivity.payArrived();
    } catch (Exception x) { android.util.Log.e("haru", "pay", x); }
  }
}
