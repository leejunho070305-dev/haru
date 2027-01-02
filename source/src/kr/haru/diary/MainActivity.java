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
  WebView w; ValueCallback<Uri[]> pick; String saveText; volatile String view = ""; static volatile boolean front = false;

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
    bars(); setContentView(w); w.loadUrl("https://" + HOST + "/index.html");
    AlarmReceiver.channel(this); AlarmReceiver.schedule(this); AiJob.schedule(this);
    if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != 0) requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 3);
  }

  /** 폰의 다크 모드와 상관없이 앱에서 고른 배경색을 쓴다. */
  void bars() {
    SharedPreferences p = AlarmReceiver.pref(this);
    boolean dark = p.getBoolean("dark", false); int bg = p.getInt("bg", 0xFFF4F4F4); Window win = getWindow();
    win.setStatusBarColor(bg); win.setNavigationBarColor(p.getInt("nav", 0xFFFFFFFF)); w.setBackgroundColor(bg);
    win.getDecorView().setSystemUiVisibility(dark ? 0 : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | 0x10);
  }
  @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); if (i.hasExtra("ai")) w.evaluateJavascript("self.openAi&&openAi()", null); if (i.hasExtra("view")) w.evaluateJavascript("self.openDiary&&openDiary()", null); }
  @Override protected void onPause() { super.onPause(); front = false; w.onPause(); }
  @Override protected void onResume() { super.onResume(); front = true; w.onResume(); }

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
    // ---- AI랑 일정 나누기. 열쇠는 받기만 하고 화면으로 다시 내보내지 않는다.
    AiJob.St st = new AiJob.St(MainActivity.this); volatile boolean more = false;
    void tell() { runOnUiThread(new Runnable() { public void run() { w.evaluateJavascript("self.aiGot&&aiGot()", null); } }); }
    void run(final boolean first) {
      synchronized (Ai.DATA) { if (AiJob.busy) { more = true; return; } AiJob.busy = true; }
      tell();
      new Thread(new Runnable() { public void run() {
        for (boolean go = true; go; ) {
          synchronized (Ai.DATA) { more = false; }
          try { Ai.sync(st, new Ai.Tick() { public void go() { AiJob.fresh(st); tell(); } }); }
          catch (Ai.Err e) { if (first && st.get("ds") == null) { st.p.edit().remove("key").commit(); st.k = null; } }
          catch (Throwable e) { android.util.Log.e("haru", "ai " + e.getClass().getName()); st.set("err", "맞추지 못했어요. 조금 뒤에 다시 해볼게요"); }
          synchronized (Ai.DATA) { go = more && st.get("key") != null; if (!go) AiJob.busy = false; }
        }
        AiJob.schedule(MainActivity.this); tell();
      } }).start();
    }
    @JavascriptInterface public String aiOn(String key) {
      key = key.trim(); if (!key.matches("[A-Za-z0-9_-]{20,300}")) return "열쇠를 통째로 복사해서 붙여넣어 주세요";
      if (AiJob.busy) return "조금만 있다가 다시 눌러주세요";
      try { String k = AiJob.shut(key); Ai.clear(st); st.k = null; st.set("key", k); } catch (Exception e) { android.util.Log.e("haru", "ai lock " + e.getClass().getName()); return "이 폰에 열쇠를 저장하지 못했어요"; }
      run(true); return "";
    }
    @JavascriptInterface public String aiState() {
      try { return new org.json.JSONObject().put("on", st.get("key") != null).put("ok", st.get("ds") != null).put("busy", AiJob.busy).put("auto", AiJob.auto(MainActivity.this)).put("last", st.get("last") == null ? 0 : Long.parseLong(st.get("last"))).put("err", st.get("err") == null ? "" : st.get("err")).put("req", Ai.arr(st, "req")).toString(); } catch (org.json.JSONException e) { return "{}"; }
    }
    @JavascriptInterface public void aiItems(String json) { if (st.get("key") == null || json.equals(st.get("items"))) return; st.set("items", json); run(false); }
    @JavascriptInterface public void aiSync() { if (st.get("key") != null) run(false); }
    @JavascriptInterface public void aiAuto(boolean on) { st.p.edit().putBoolean("auto", on).commit(); AiJob.schedule(MainActivity.this); }
    @JavascriptInterface public void aiAnswer(String p, boolean ok, String k) { try { Ai.answer(st, p, ok, k); } catch (org.json.JSONException e) { android.util.Log.e("haru", "ai answer"); } }
    String cloud = null;
    /** 앱을 안 열어도 컴퓨터에서 쓴 일정을 읽을 수 있게 동기화 정보를 잠가서 둔다. */
    @JavascriptInterface public void aiCloud(String json) {
      if (json.length() == 0 || st.get("key") == null) { cloud = null; st.set("cloud", null); return; }
      if (json.equals(cloud)) return; try { st.set("cloud", AiJob.shut(json)); cloud = json; } catch (Exception e) { android.util.Log.e("haru", "ai cloud lock"); }
    }
    @JavascriptInterface public void aiOff() { cloud = null; st.p.edit().remove("key").remove("cloud").commit(); st.k = null; Ai.clear(st); AiJob.schedule(MainActivity.this); }
    @JavascriptInterface public String view() { String v = view; view = ""; return v; }
  }
}
