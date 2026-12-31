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
    bars(); setContentView(w); w.loadUrl("https://" + HOST + "/index.html");
    AlarmReceiver.channel(this); AlarmReceiver.schedule(this);
    if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != 0) requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 3);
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
    @JavascriptInterface public String view() { String v = view; view = ""; return v; }
  }
}
