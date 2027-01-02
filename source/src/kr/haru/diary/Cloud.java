package kr.haru.diary;
import java.io.*;
import java.net.*;
import java.util.*;
import org.json.*;

/** 앱을 안 열었을 때, 본인 Firebase에 있는 기록에서 AI한테 보여줄 일정만 뽑는다. 화면 코드의 aiList와 같은 규칙이다. */
class Cloud {
  static String TOK = "https://securetoken.googleapis.com", FS = "https://firestore.googleapis.com";
  static final String CFG = "2000-01-01";

  static String http(String m, String url, String tok, String type, String body) throws Exception {
    HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
    try {
      c.setConnectTimeout(15000); c.setReadTimeout(25000); c.setRequestMethod(m); if (tok != null) c.setRequestProperty("Authorization", "Bearer " + tok);
      if (body != null) { c.setRequestProperty("Content-Type", type); c.setDoOutput(true); OutputStream o = c.getOutputStream(); o.write(body.getBytes("UTF-8")); o.close(); }
      int st = c.getResponseCode(); if (st == 404 && m.equals("GET")) return null; if (st >= 300) throw new IOException("cloud " + st);
      InputStream in = c.getInputStream(); ByteArrayOutputStream b = new ByteArrayOutputStream(); byte[] q = new byte[8192]; for (int k; (k = in.read(q)) > 0; ) b.write(q, 0, k); in.close(); return b.toString("UTF-8");
    } finally { c.disconnect(); }
  }
  static JSONObject body(JSONObject doc) { try { return new JSONObject(doc.getJSONObject("fields").getJSONObject("j").getString("stringValue")); } catch (JSONException e) { return null; } }

  final JSONObject cf; final String root; String tok; Map<String, JSONObject> days = new TreeMap<String, JSONObject>();
  Cloud(JSONObject cf) throws JSONException { this.cf = cf; root = "projects/" + cf.getString("pid") + "/databases/(default)/documents"; }
  String mine(String id) throws JSONException { return root + "/users/" + cf.getString("uid") + "/days/" + id; }

  void load(String today) throws Exception {
    JSONObject j = new JSONObject(http("POST", TOK + "/v1/token?key=" + URLEncoder.encode(cf.getString("key"), "UTF-8"), null, "application/x-www-form-urlencoded", "grant_type=refresh_token&refresh_token=" + URLEncoder.encode(cf.getString("rt"), "UTF-8")));
    tok = j.has("id_token") ? j.getString("id_token") : j.getString("access_token");
    String t = http("GET", FS + "/v1/" + mine(CFG).replace("(", "%28").replace(")", "%29"), tok, null, null); JSONObject v = t == null ? null : body(new JSONObject(t)); if (v != null) days.put(CFG, v);
    JSONObject q = new JSONObject().put("from", new JSONArray().put(new JSONObject().put("collectionId", "days")))
      .put("where", new JSONObject().put("fieldFilter", new JSONObject().put("field", new JSONObject().put("fieldPath", "__name__")).put("op", "GREATER_THAN_OR_EQUAL").put("value", new JSONObject().put("referenceValue", mine(shift(today, -7))))))
      .put("orderBy", new JSONArray().put(new JSONObject().put("field", new JSONObject().put("fieldPath", "__name__")).put("direction", "ASCENDING"))).put("limit", 1000);
    JSONArray r = new JSONArray(http("POST", FS + "/v1/" + root + "/users/" + cf.getString("uid") + ":runQuery", tok, "application/json", new JSONObject().put("structuredQuery", q).toString()));
    for (int i = 0; i < r.length(); i++) { JSONObject d = r.getJSONObject(i).optJSONObject("document"); if (d == null) continue; String n = d.getString("name"); v = body(d); if (v != null) days.put(n.substring(n.lastIndexOf('/') + 1), v); }
  }

  /** 컴퓨터에도 부탁 카드가 뜨게 적어 둔다. */
  void share(JSONArray req) throws Exception {
    JSONObject had = days.get("ai-req"); if ((had == null ? "[]" : String.valueOf(had.optJSONArray("req"))).equals(req.toString())) return;
    JSONObject w = new JSONObject().put("update", new JSONObject().put("name", mine("ai-req")).put("fields", new JSONObject().put("j", new JSONObject().put("stringValue", new JSONObject().put("req", req).toString()))))
      .put("updateTransforms", new JSONArray().put(new JSONObject().put("fieldPath", "u").put("setToServerValue", "REQUEST_TIME")));
    http("POST", FS + "/v1/" + root + ":commit", tok, "application/json", new JSONObject().put("writes", new JSONArray().put(w)).toString());
  }

  // ---- 보낼 목록
  static String two(int n) { return n < 10 ? "0" + n : "" + n; }
  static Calendar cal(String d) { Calendar c = new GregorianCalendar(TimeZone.getTimeZone("UTC")); c.clear(); c.set(Integer.parseInt(d.substring(0, 4)), Integer.parseInt(d.substring(5, 7)) - 1, Integer.parseInt(d.substring(8))); return c; }
  static String fmt(Calendar c) { return String.format(Locale.US, "%04d", c.get(Calendar.YEAR)) + "-" + two(c.get(Calendar.MONTH) + 1) + "-" + two(c.get(Calendar.DAY_OF_MONTH)); }
  static String shift(String d, int n) { Calendar c = cal(d); c.add(Calendar.DAY_OF_MONTH, n); return fmt(c); }
  static boolean ok(String d) { return d.matches("\\d{4}-\\d\\d-\\d\\d") && fmt(cal(d)).equals(d); }
  static String s(JSONObject o, String k) { Object x = o == null ? null : o.opt(k); return x instanceof String ? (String) x : ""; }
  static JSONArray l(JSONObject o, String k) { JSONArray a = o == null ? null : o.optJSONArray(k); return a == null ? new JSONArray() : a; }
  static String trim(String t) { int a = 0, b = t.length(); while (a < b && sp(t.charAt(a))) a++; while (b > a && sp(t.charAt(b - 1))) b--; return t.substring(a, b); }
  static boolean sp(char c) { return c >= 9 && c <= 13 || c == 32 || c == 160 || c == 0xFEFF || c == 0x2028 || c == 0x2029 || Character.getType(c) == Character.SPACE_SEPARATOR; }
  static String cut(String t, int n) { return t.length() > n ? t.substring(0, n) : t; }

  JSONArray items(String t0) throws JSONException {
    JSONObject cfg = days.get(CFG); JSONArray hide = l(cf, "hide"), out = new JSONArray(); Set<String> H = new HashSet<String>(); for (int i = 0; i < hide.length(); i++) H.add(hide.optString(i));
    List<String[]> cats = new ArrayList<String[]>(); JSONArray cs = l(cfg, "cats"); for (int i = 0; i < cs.length() && cats.size() < 20; i++) { JSONObject c = cs.optJSONObject(i); if (s(c, "id").length() > 0 && s(c, "c").matches("(?i)#[0-9a-f]{6}")) cats.add(new String[]{s(c, "id"), s(c, "n")}); }
    if (cats.isEmpty()) cats.add(new String[]{"base", "할 일"});
    String lo = shift(t0, -7); TreeSet<String> D = new TreeSet<String>(); for (String d : days.keySet()) if (ok(d) && d.compareTo(lo) >= 0) D.add(d); for (int i = 0; i < 15; i++) D.add(shift(t0, i));
    for (String d : D) {
      JSONObject v = days.get(d); JSONArray ts = l(v, "tasks"), off = l(v, "off"), rep = l(cfg, "rep"); List<Object[]> T = new ArrayList<Object[]>(); Set<String> have = new HashSet<String>();
      for (int i = 0; i < off.length(); i++) have.add(off.optString(i));
      for (int i = 0; i < ts.length(); i++) { JSONObject t = ts.optJSONObject(i); T.add(new Object[]{s(t, "t"), s(t, "k"), t != null && t.optBoolean("d")}); if (s(t, "r").length() > 0) have.add(s(t, "r")); }
      int dow = cal(d).get(Calendar.DAY_OF_WEEK) - 1;
      for (int i = 0; i < rep.length(); i++) { JSONObject x = rep.optJSONObject(i); String from = s(x, "from"), to = s(x, "to"); if (s(x, "id").length() == 0 || !ok(from) || d.compareTo(from) < 0 || ok(to) && d.compareTo(to) > 0 || have.contains(s(x, "id"))) continue; JSONArray w = l(x, "w"); boolean on = false; for (int k = 0; k < w.length(); k++) on |= w.optInt(k, -1) == dow; if (on) T.add(new Object[]{s(x, "t"), s(x, "k"), false}); }
      Map<String, Integer> n = new HashMap<String, Integer>();
      for (Object[] t : T) { String x = trim((String) t[0]); if (x.length() == 0) continue; String[] c = cats.get(0); for (String[] y : cats) if (y[0].equals(t[1])) { c = y; break; } int k = n.containsKey(x) ? n.get(x) + 1 : 1; n.put(x, k); if (!H.contains(c[0])) out.put(new JSONObject().put("k", cut(d + "|" + x + "|" + k, 300)).put("n", x).put("d", d).put("t", "할 일").put("c", c[1]).put("x", ((Boolean) t[2]).booleanValue())); }
    }
    if (!H.contains("*")) {
      JSONArray ev = l(cfg, "ev"), dd = l(cfg, "dday");
      for (int i = 0; i < ev.length(); i++) { JSONObject x = ev.optJSONObject(i); String a = s(x, "from"), b = s(x, "to"), n = cut(s(x, "n"), 30); if (s(x, "id").length() > 0 && ok(a) && ok(b) && a.compareTo(b) <= 0 && b.compareTo(lo) >= 0) out.put(new JSONObject().put("k", "e|" + s(x, "id")).put("n", n.length() == 0 ? "이름 없음" : n).put("d", a).put("e", b).put("t", "긴 일정").put("c", "").put("x", false)); }
      for (int i = 0; i < dd.length() && i < 30; i++) { JSONObject x = dd.optJSONObject(i); String a = s(x, "d"); if (s(x, "id").length() > 0 && ok(a) && a.compareTo(lo) >= 0) out.put(new JSONObject().put("k", "d|" + s(x, "id")).put("n", s(x, "n").length() == 0 ? "이름 없음" : s(x, "n")).put("d", a).put("t", "D-day").put("c", "").put("x", false)); }
    }
    if (out.length() <= 400) return out; JSONArray c = new JSONArray(); for (int i = 0; i < 400; i++) c.put(out.get(i)); return c;
  }

  /** 기록을 읽어 보낼 목록을 새로 만들고, 컴퓨터에서 누른 답을 챙긴다. */
  static Cloud before(Ai.Store st, String cfg, String today) throws Exception {
    Cloud c = new Cloud(new JSONObject(cfg)); c.load(today); if (c.days.get(CFG) == null && c.days.size() == 0) return c;
    JSONArray a = l(c.days.get("ai-ans"), "ans"); for (int i = 0; i < a.length(); i++) { JSONObject x = a.optJSONObject(i); if (s(x, "p").length() > 0) Ai.answer(st, s(x, "p"), x.optBoolean("ok"), s(x, "k")); }
    st.set("items", c.items(today).toString()); return c;
  }
}
