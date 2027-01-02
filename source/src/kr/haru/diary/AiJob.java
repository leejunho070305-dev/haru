package kr.haru.diary;
import android.app.*;
import android.app.job.*;
import android.content.*;
import android.security.keystore.*;
import android.util.Base64;
import java.security.KeyStore;
import java.util.*;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;
import org.json.*;

/** 앱을 안 열어도 세 시간마다 노션과 맞춘다. 노션 열쇠는 폰의 보안 저장소로 잠가서 이 폰에만 둔다. */
public class AiJob extends JobService {
  static final int ID = 9; static volatile boolean busy = false;

  static class St implements Ai.Store {
    final SharedPreferences p; String k;
    St(Context c) { p = c.getSharedPreferences("ai", MODE_PRIVATE); }
    public String get(String n) { return p.getString(n, null); }
    public void set(String n, String v) { if (v == null) p.edit().remove(n).commit(); else p.edit().putString(n, v).commit(); }
    public String key() { if (k == null) k = open(p.getString("key", null)); return k == null ? "" : k; }
  }
  static SecretKey lock() throws Exception {
    KeyStore s = KeyStore.getInstance("AndroidKeyStore"); s.load(null); java.security.Key k = s.getKey("haru-ai", null); if (k != null) return (SecretKey) k;
    KeyGenerator g = KeyGenerator.getInstance("AES", "AndroidKeyStore");
    g.init(new KeyGenParameterSpec.Builder("haru-ai", KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build()); return g.generateKey();
  }
  static String shut(String t) throws Exception { Cipher c = Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.ENCRYPT_MODE, lock()); byte[] b = c.doFinal(t.getBytes("UTF-8")); return Base64.encodeToString(c.getIV(), Base64.NO_WRAP) + ":" + Base64.encodeToString(b, Base64.NO_WRAP); }
  static String open(String t) { if (t == null) return null; try { String[] a = t.split(":"); Cipher c = Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.DECRYPT_MODE, lock(), new GCMParameterSpec(128, Base64.decode(a[0], Base64.NO_WRAP))); return new String(c.doFinal(Base64.decode(a[1], Base64.NO_WRAP)), "UTF-8"); } catch (Exception e) { android.util.Log.e("haru", "ai key"); return null; } }

  static boolean on(Context c) { return new St(c).get("key") != null; }
  static boolean auto(Context c) { return new St(c).p.getBoolean("auto", true); }

  static void schedule(Context c) { try { plan(c); } catch (RuntimeException e) { android.util.Log.e("haru", "ai plan", e); } }
  private static void plan(Context c) {
    JobScheduler js = (JobScheduler) c.getSystemService(JOB_SCHEDULER_SERVICE); boolean want = on(c) && auto(c), have = false;
    for (JobInfo j : js.getAllPendingJobs()) have |= j.getId() == ID;
    if (want && !have) js.schedule(new JobInfo.Builder(ID, new ComponentName(c, AiJob.class)).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPeriodic(3 * 3600000L).setPersisted(true).build());
    if (!want && have) js.cancel(ID);
  }

  /** 아직 안 알린 부탁. 읽고 나면 알린 것으로 적는다. */
  static synchronized List<JSONObject> fresh(Ai.Store s) {
    JSONArray q = Ai.arr(s, "req"), ids = new JSONArray(); String seen = String.valueOf(s.get("seen")); List<JSONObject> l = new ArrayList<JSONObject>();
    for (int i = 0; i < q.length(); i++) { JSONObject x = q.optJSONObject(i); ids.put(x.optString("p")); if (!seen.contains(x.optString("p"))) l.add(x); }
    s.set("seen", ids.toString()); return l;
  }

  @Override public boolean onStartJob(final JobParameters a) {
    if (!on(this)) { schedule(this); return false; }
    new Thread(new Runnable() { public void run() {
      boolean again = false; St s = new St(AiJob.this);
      Cloud c = null; String cf = open(s.get("cloud"));
      if (cf != null && !MainActivity.front) try { c = Cloud.before(s, cf, new java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date())); } catch (Throwable e) { android.util.Log.e("haru", "ai cloud " + e.getClass().getName()); }
      try { Ai.sync(s, null); } catch (Ai.Err e) { again = e.code == 0 && e.id.equals("offline"); } catch (Throwable e) { android.util.Log.e("haru", "ai job " + e.getClass().getName()); }
      if (c != null) try { c.share(Ai.arr(s, "req")); } catch (Throwable e) { android.util.Log.e("haru", "ai share " + e.getClass().getName()); }
      try { List<JSONObject> l = fresh(s); if (l.size() > 0) tell(AiJob.this, l); } catch (Throwable e) { android.util.Log.e("haru", "ai tell " + e.getClass().getName()); }
      jobFinished(a, again);
    } }).start();
    return true;
  }
  @Override public boolean onStopJob(JobParameters a) { return true; }

  static void tell(Context c, List<JSONObject> l) {
    AlarmReceiver.channel(c, "ai", "AI가 부탁한 일정"); Notification.Builder b = AlarmReceiver.builder(c, "ai"); JSONObject x = l.get(0); String w = x.optString("w"), d = x.optString("d");
    if (d.length() == 10) try { d = Integer.parseInt(d.substring(5, 7)) + "월 " + Integer.parseInt(d.substring(8)) + "일, "; } catch (NumberFormatException e) { d = ""; }
    Intent open = new Intent(c, MainActivity.class).putExtra("ai", true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
    b.setSmallIcon(R.mipmap.ic_note).setColor(0xFF1D2A4D).setContentTitle((w.length() > 0 ? w : "AI") + " 부탁: 일정 " + l.size() + "개").setContentText(d + x.optString("n")).setAutoCancel(true).setContentIntent(PendingIntent.getActivity(c, 4, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
    try { ((NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE)).notify(8, b.build()); } catch (SecurityException e) { android.util.Log.w("haru", "no permission"); }
  }
}
