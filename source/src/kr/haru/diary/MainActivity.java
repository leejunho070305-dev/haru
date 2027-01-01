package kr.haru.diary;
import android.app.Activity;
import android.content.*;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.webkit.*;
import java.io.*;
import java.util.*;

public class MainActivity extends Activity {
  static final String HOST = "appassets.androidplatform.net";
  static java.lang.ref.WeakReference<MainActivity> live;
  WebView w; ValueCallback<Uri[]> pick; String saveText; volatile String view = "";

  @Override protected void onCreate(Bundle b) {
    setTheme(AlarmReceiver.pref(this).getBoolean("dark", false) ? android.R.style.Theme_DeviceDefault : android.R.style.Theme_DeviceDefault_Light);
    requestWindowFeature(Window.FEATURE_NO_TITLE);
    super.onCreate(b);
    if (getIntent() != null && getIntent().hasExtra("view")) view = "diary";
    w = new WebView(this);
    WebSettings s = w.getSettings();
    s.setJavaScriptEnabled(true); s.setDomStorageEnabled(true); s.setDatabaseEnabled(true); s.setAllowFileAccess(false); s.setAllowContentAccess(false); s.setTextZoom(100);
    w.addJavascriptInterface(new Bridge(), "Haru");
    w.setWebViewClient(new WebViewClient() {
      @Override public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
        Uri u = r.getUrl();
        if (!HOST.equals(u.getHost())) return null;
        String p = u.getPath(); p = p == null || p.equals("/") ? "index.html" : p.substring(1);
        try { return new WebResourceResponse(p.endsWith(".html") ? "text/html" : p.endsWith(".woff2") ? "font/woff2" : "application/octet-stream", p.endsWith(".html") ? "utf-8" : null, getAssets().open(p)); }
        catch (IOException e) { return new WebResourceResponse("text/plain", "utf-8", 404, "Not Found", new HashMap<String, String>(), new ByteArrayInputStream(new byte[0])); }
      }
      /* API 24+ */ public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
        if (HOST.equals(r.getUrl().getHost())) return false;
        try { startActivity(new Intent(Intent.ACTION_VIEW, r.getUrl())); } catch (ActivityNotFoundException e) { }
        return true;
      }
    });
    w.setWebChromeClient(new WebChromeClient() {
      @Override public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams f) {
        if (pick != null) pick.onReceiveValue(null);
        pick = cb; boolean img = f.getAcceptTypes().length > 0 && f.getAcceptTypes()[0].startsWith("image");
        try { startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT).addCategory(Intent.CATEGORY_OPENABLE).setType(img ? "image/*" : "*/*"), 1); }
        catch (ActivityNotFoundException e) { pick = null; return false; }
        return true;
      }
    });
    live = new java.lang.ref.WeakReference<MainActivity>(this);
    bars(); setContentView(w); w.loadUrl("https://" + HOST + "/index.html");
    AlarmReceiver.channel(this); AlarmReceiver.schedule(this);
    if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != 0) requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 3);
  }

  /** 앱이 켜져 있을 때 결제 알림이 오면 화면에 바로 알린다. */
  static void payArrived() {
    final MainActivity a = live == null ? null : live.get();
    if (a != null) a.runOnUiThread(new Runnable() { public void run() { if (!a.isDestroyed()) a.w.evaluateJavascript("self.payNew&&payNew()", null); } });
  }
  static final java.util.regex.Pattern BANK = java.util.regex.Pattern.compile("은행|뱅크|뱅킹|카드|페이|머니|토스|bank|card|toss|신협|새마을금고|농협|수협|우체국|저축|증권|월렛|wallet|메시지|메세지|messages", java.util.regex.Pattern.CASE_INSENSITIVE);
  org.json.JSONObject app(String pkg) throws Exception {
    android.content.pm.PackageManager m = getPackageManager(); org.json.JSONObject o = new org.json.JSONObject().put("p", pkg);
    try {
      android.content.pm.ApplicationInfo i = m.getApplicationInfo(pkg, 0); o.put("n", m.getApplicationLabel(i).toString());
      android.graphics.Bitmap b = android.graphics.Bitmap.createBitmap(84, 84, android.graphics.Bitmap.Config.ARGB_8888); android.graphics.drawable.Drawable d = m.getApplicationIcon(i);
      d.setBounds(0, 0, 84, 84); d.draw(new android.graphics.Canvas(b)); ByteArrayOutputStream z = new ByteArrayOutputStream(); b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, z);
      o.put("i", android.util.Base64.encodeToString(z.toByteArray(), android.util.Base64.NO_WRAP));
    } catch (android.content.pm.PackageManager.NameNotFoundException e) { o.put("n", pkg); }
    return o;
  }

  /** 폰의 다크 모드와 상관없이 앱에서 고른 배경색을 쓴다. */
  void bars() {
    SharedPreferences p = AlarmReceiver.pref(this);
    boolean dark = p.getBoolean("dark", false); int bg = p.getInt("bg", 0xFFF4F4F4); Window win = getWindow();
    win.setStatusBarColor(bg); win.setNavigationBarColor(p.getInt("nav", 0xFFFFFFFF)); w.setBackgroundColor(bg);
    win.getDecorView().setSystemUiVisibility(dark ? 0 : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | 0x10);
  }
  @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); if (i.hasExtra("view")) w.evaluateJavascript("self.openDiary&&openDiary()", null); }
  @Override protected void onPause() { super.onPause(); w.onPause(); }
  @Override protected void onResume() { super.onResume(); w.onResume(); }

  @Override public void onBackPressed() {
    w.evaluateJavascript("!!(self.appBack&&appBack())", new ValueCallback<String>() { public void onReceiveValue(String r) { if (!"true".equals(r)) moveTaskToBack(true); } });
  }

  @Override protected void onActivityResult(int q, int r, Intent d) {
    Uri u = r == RESULT_OK && d != null ? d.getData() : null;
    if (q == 1 && pick != null) { pick.onReceiveValue(u == null ? null : new Uri[]{u}); pick = null; }
    if (q == 2) {
      boolean ok = false;
      if (u != null && saveText != null) try (OutputStream o = getContentResolver().openOutputStream(u)) { o.write(saveText.getBytes("UTF-8")); ok = true; } catch (Exception e) { android.util.Log.e("haru", "save", e); }
      saveText = null; if (ok) android.widget.Toast.makeText(this, "저장했어요", android.widget.Toast.LENGTH_SHORT).show();
    }
  }

  class Bridge {
    @JavascriptInterface public void bars(String bg, String nav, boolean dark) {
      final int b, n;
      try { b = android.graphics.Color.parseColor(bg); n = android.graphics.Color.parseColor(nav); } catch (RuntimeException e) { return; }
      AlarmReceiver.pref(MainActivity.this).edit().putInt("bg", b).putInt("nav", n).putBoolean("dark", dark).apply();
      runOnUiThread(new Runnable() { public void run() { MainActivity.this.bars(); } });
    }
    @JavascriptInterface public void save(final String name, final String text) {
      runOnUiThread(new Runnable() { public void run() {
        saveText = text;
        try { startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(name.endsWith(".csv") ? "text/csv" : "application/json").putExtra(Intent.EXTRA_TITLE, name), 2); } catch (ActivityNotFoundException e) { saveText = null; }
      } });
    }
    @JavascriptInterface public void setAlarm(boolean on, int h, int m) { AlarmReceiver.pref(MainActivity.this).edit().putBoolean("on", on).putInt("h", h).putInt("m", m).apply(); AlarmReceiver.schedule(MainActivity.this); }
    @JavascriptInterface public void setWritten(String d) { AlarmReceiver.pref(MainActivity.this).edit().putString("written", d).apply(); }
    @JavascriptInterface public String alarm() { SharedPreferences p = AlarmReceiver.pref(MainActivity.this); return "{\"on\":" + p.getBoolean("on", true) + ",\"h\":" + p.getInt("h", 21) + ",\"m\":" + p.getInt("m", 0) + "}"; }
    @JavascriptInterface public String payState() {
      try {
        org.json.JSONArray a = new org.json.JSONArray(); for (String x : PayListener.apps(MainActivity.this)) a.put(app(x));
        return new org.json.JSONObject().put("access", PayListener.access(MainActivity.this)).put("on", AlarmReceiver.pref(MainActivity.this).getBoolean("payOn", false)).put("apps", a).toString();
      } catch (Exception e) { return "{\"access\":false,\"on\":false,\"apps\":[]}"; }
    }
    @JavascriptInterface public void paySet(boolean on, String apps) {
      try { org.json.JSONArray a = new org.json.JSONArray(apps); Set<String> s = new LinkedHashSet<String>(); for (int i = 0; i < a.length() && i < 30; i++) s.add(a.getString(i)); AlarmReceiver.pref(MainActivity.this).edit().putBoolean("payOn", on).putStringSet("payApps", s).apply(); } catch (org.json.JSONException e) { }
    }
    /** 찾는 말이 없으면 돈 관련 앱과 문자 앱만, 있으면 이름에 그 말이 든 앱을 돌려준다. */
    @JavascriptInterface public String payApps(String q) {
      org.json.JSONArray a = new org.json.JSONArray();
      try {
        String k = q.trim().toLowerCase(Locale.ROOT); android.content.pm.PackageManager m = getPackageManager(); TreeMap<String, String> f = new TreeMap<String, String>();
        for (android.content.pm.ResolveInfo r : m.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)) {
          String n = r.loadLabel(m).toString(), p = r.activityInfo.packageName; if (p.equals(getPackageName())) continue;
          if (k.isEmpty() ? BANK.matcher(n).find() : n.toLowerCase(Locale.ROOT).contains(k)) f.put(n + "|" + p, p);
        }
        int c = 0; for (String p : new LinkedHashSet<String>(f.values())) { if (c++ >= 30) break; a.put(app(p)); }
      } catch (Exception e) { android.util.Log.e("haru", "apps", e); }
      return a.toString();
    }
    @JavascriptInterface public void payOpen() { open(new Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS")); }
    @JavascriptInterface public void payInfo() { open(new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()))); }
    void open(final Intent i) { runOnUiThread(new Runnable() { public void run() { try { startActivity(i); } catch (ActivityNotFoundException e) { } } }); }
    @JavascriptInterface public String payTake() { synchronized (PayListener.LOCK) { return AlarmReceiver.pref(MainActivity.this).getString("payQ", "[]"); } }
    @JavascriptInterface public void payDone(int n) {
      synchronized (PayListener.LOCK) { try { SharedPreferences p = AlarmReceiver.pref(MainActivity.this); org.json.JSONArray q = new org.json.JSONArray(p.getString("payQ", "[]")), k = new org.json.JSONArray(); for (int i = n; i < q.length(); i++) k.put(q.get(i)); p.edit().putString("payQ", k.toString()).commit(); } catch (org.json.JSONException e) { } }
    }
    @JavascriptInterface public String view() { String v = view; view = ""; return v; }
  }
}
