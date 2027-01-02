package kr.haru.diary;
import java.io.*;
import java.net.*;
import java.util.*;
import org.json.*;

/** 앱 일정을 노션의 "내 일정" 표에 적고, AI가 부탁한 줄을 읽어 온다. 화면과 상관없는 부분만 담는다. */
class Ai {
  interface Store { String get(String k); void set(String k, String v); String key(); }
  interface Verb { void set(HttpURLConnection c, String m) throws Exception; }
  interface Tick { void go(); }
  static class Err extends Exception { final int code; final String id; Err(int c, String id, String m) { super(m); code = c; this.id = id; } }

  static String BASE = "https://api.notion.com/v1"; static int GAP = 350;
  static Verb verb = new Verb() { public void set(HttpURLConnection c, String m) throws Exception { c.setRequestMethod(m); } };
  static final Object NET = new Object(), DATA = new Object();
  static final String DB = "내 일정", ROOM = "AI 단톡방";

  // ---- 저장해 둔 값
  static JSONObject obj(Store s, String k) { try { return new JSONObject(s.get(k)); } catch (Exception e) { return new JSONObject(); } }
  static JSONArray arr(Store s, String k) { try { return new JSONArray(s.get(k)); } catch (Exception e) { return new JSONArray(); } }
  static void clear(Store s) { synchronized (DATA) { for (String k : new String[]{"items", "rows", "ds", "req", "ans", "last", "err", "seen"}) s.set(k, null); } }

  /** 넣기, 안 넣기를 누른 것. 다음에 맞출 때 노션에 적는다. */
  static void answer(Store s, String pid, boolean ok, String key) throws JSONException {
    synchronized (DATA) {
      JSONArray a = arr(s, "ans"), q = arr(s, "req"), left = new JSONArray(); boolean had = false;
      for (int i = 0; i < q.length(); i++) if (q.getJSONObject(i).getString("p").equals(pid)) had = true; else left.put(q.get(i));
      if (!had) return;
      a.put(new JSONObject().put("p", pid).put("ok", ok).put("k", key)); s.set("ans", a.toString()); s.set("req", left.toString());
    }
  }

  // ---- 노션 부르기
  static JSONObject call(Store s, String m, String path, JSONObject body) throws Exception {
    for (int n = 0; ; n++) {
      HttpURLConnection c = (HttpURLConnection) new URL(BASE + path).openConnection(); int st; String t;
      try {
        c.setConnectTimeout(15000); c.setReadTimeout(25000); c.setInstanceFollowRedirects(false); verb.set(c, m);
        c.setRequestProperty("Authorization", "Bearer " + s.key()); c.setRequestProperty("Notion-Version", "2025-09-03"); c.setRequestProperty("Content-Type", "application/json");
        if (body != null) { c.setDoOutput(true); OutputStream o = c.getOutputStream(); o.write(body.toString().getBytes("UTF-8")); o.close(); }
        st = c.getResponseCode(); InputStream in = st < 400 ? c.getInputStream() : c.getErrorStream(); ByteArrayOutputStream b = new ByteArrayOutputStream(); byte[] q = new byte[8192];
        if (in != null) { for (int k; (k = in.read(q)) > 0; ) b.write(q, 0, k); in.close(); } t = b.toString("UTF-8");
      } catch (IOException e) { throw new Err(0, "offline", "인터넷에 연결되면 다시 맞출게요"); } finally { c.disconnect(); }
      if ((st == 429 || st >= 500) && n < 3) { int w = 1; try { w = Math.min(20, Integer.parseInt(c.getHeaderField("Retry-After"))); } catch (Exception e) { } Thread.sleep(GAP == 0 ? 1 : Math.max(w, n + 1) * 1000L); continue; }
      if (GAP > 0) Thread.sleep(GAP);
      JSONObject j; try { j = new JSONObject(t); } catch (JSONException e) { j = new JSONObject(); }
      if (st < 300) return j;
      String id = j.optString("code"), msg = j.optString("message");
      if (st == 400 && msg.toLowerCase(Locale.US).contains("archived")) id = "gone"; if (st == 404) id = "gone";
      throw new Err(st, id, st == 401 ? "열쇠가 맞지 않아요. 다시 복사해 주세요" : st == 403 ? "노션 연결에 읽기, 쓰기 권한이 없어요" : st == 404 ? "노션 표를 못 찾았어요" : st == 429 || st >= 500 ? "노션이 바빠요. 조금 뒤에 다시 맞출게요" : "노션이 받지 않았어요 (" + st + ")");
    }
  }
  static JSONObject o() { return new JSONObject(); }
  static String plain(JSONArray a) { StringBuilder b = new StringBuilder(); if (a != null) for (int i = 0; i < a.length(); i++) b.append(a.optJSONObject(i).optString("plain_text")); return b.toString().trim(); }
  static JSONObject text(String t) throws JSONException { JSONArray a = new JSONArray(); if (t.length() > 0) a.put(o().put("text", o().put("content", t.length() > 1900 ? t.substring(0, 1900) : t))); return o().put("rich_text", a); }
  static JSONObject pick(String n) throws JSONException { return o().put("select", o().put("name", n)); }

  /** 표를 찾는다. 허락받은 페이지 안에 없으면 새로 만든다. */
  static String find(Store s) throws Exception {
    JSONArray r = call(s, "POST", "/search", o().put("query", DB).put("filter", o().put("property", "object").put("value", "data_source")).put("page_size", 50)).getJSONArray("results");
    for (int i = 0; i < r.length(); i++) { JSONObject d = r.getJSONObject(i), p = d.optJSONObject("properties"); if (DB.equals(plain(d.optJSONArray("title"))) && p != null && p.has("번호") && p.has("상태") && !d.optBoolean("in_trash")) return d.getString("id"); }
    r = call(s, "POST", "/search", o().put("query", ROOM).put("filter", o().put("property", "object").put("value", "page")).put("page_size", 50)).getJSONArray("results"); String page = null, any = null;
    for (int i = 0; i < r.length(); i++) {
      JSONObject d = r.getJSONObject(i), p = d.optJSONObject("properties"), par = d.optJSONObject("parent"); if (d.optBoolean("in_trash") || p == null || par != null && par.optString("type").startsWith("d")) continue;
      String t = ""; for (Iterator<?> k = p.keys(); k.hasNext(); ) { JSONObject x = p.optJSONObject((String) k.next()); if (x != null && "title".equals(x.optString("type"))) t = plain(x.optJSONArray("title")); }
      if (any == null) any = d.getString("id"); if (ROOM.equals(t) && page == null) page = d.getString("id");
    }
    if (page == null) page = any;
    if (page == null) throw new Err(0, "nopage", "허락한 페이지가 아직 안 보여요. 2번을 확인하고 1분 뒤에 다시 눌러주세요");
    r = call(s, "GET", "/blocks/" + page + "/children?page_size=100", null).getJSONArray("results");
    for (int i = 0; i < r.length(); i++) { JSONObject b = r.getJSONObject(i), d = b.optJSONObject("child_database"); if (d != null && DB.equals(d.optString("title")) && !b.optBoolean("in_trash")) return call(s, "GET", "/databases/" + b.getString("id"), null).getJSONArray("data_sources").getJSONObject(0).getString("id"); }
    JSONArray st = new JSONArray(), kd = new JSONArray(); for (String x : new String[]{"등록", "완료", "부탁", "넣음", "안 넣음"}) st.put(o().put("name", x)); for (String x : new String[]{"할 일", "긴 일정", "D-day"}) kd.put(o().put("name", x));
    JSONObject p = o().put("이름", o().put("title", o())).put("날짜", o().put("date", o())).put("상태", o().put("select", o().put("options", st))).put("종류", o().put("select", o().put("options", kd)));
    for (String x : new String[]{"카테고리", "부탁한 이", "메모", "번호"}) p.put(x, o().put("rich_text", o()));
    return call(s, "POST", "/databases", o().put("parent", o().put("type", "page_id").put("page_id", page)).put("title", text(DB).getJSONArray("rich_text")).put("initial_data_source", o().put("properties", p))).getJSONArray("data_sources").getJSONObject(0).getString("id");
  }

  static List<JSONObject> rows(Store s, String ds, JSONObject filter) throws Exception {
    List<JSONObject> l = new ArrayList<JSONObject>(); String cur = null;
    do { JSONObject b = o().put("filter", filter).put("page_size", 100); if (cur != null) b.put("start_cursor", cur); JSONObject j = call(s, "POST", "/data_sources/" + ds + "/query", b); JSONArray r = j.getJSONArray("results"); for (int i = 0; i < r.length(); i++) l.add(r.getJSONObject(i)); cur = j.optBoolean("has_more") ? j.getString("next_cursor") : null; } while (cur != null && l.size() < 2000);
    return l;
  }
  static String cell(JSONObject row, String k) { JSONObject p = row.optJSONObject("properties"), x = p == null ? null : p.optJSONObject(k); return x == null ? "" : plain(x.optJSONArray(k.equals("이름") ? "title" : "rich_text")); }
  static String cut(String t, int n) { t = t.replaceAll("\\s+", " ").trim(); return t.length() > n ? t.substring(0, n) : t; }

  static JSONObject props(JSONObject x) throws JSONException {
    JSONObject d = o().put("start", x.getString("d")); if (x.optString("e").length() > 0 && !x.optString("e").equals(x.getString("d"))) d.put("end", x.getString("e"));
    return o().put("이름", o().put("title", text(x.getString("n")).getJSONArray("rich_text"))).put("날짜", o().put("date", d)).put("상태", pick(x.optBoolean("x") ? "완료" : "등록")).put("종류", pick(x.getString("t"))).put("카테고리", text(x.optString("c"))).put("번호", text(x.getString("k")));
  }

  /** 한 번 맞추기. tick은 부탁한 일정을 읽은 뒤에 부른다. */
  static void sync(Store s, Tick tick) throws Exception {
    synchronized (NET) {
      try { once(s, tick); s.set("err", null); s.set("last", String.valueOf(System.currentTimeMillis())); }
      catch (Err e) { if (e.id.equals("gone") || e.id.equals("object_not_found")) { s.set("ds", null); s.set("rows", null); } s.set("err", e.getMessage()); throw e; }
    }
  }
  private static void once(Store s, Tick tick) throws Exception {
    String ds = s.get("ds"); if (ds == null) { ds = find(s); s.set("ds", ds); s.set("rows", null); }
    JSONObject rows;
    if (s.get("rows") == null) { // 다시 연결했을 때 전에 적은 줄을 이어서 쓴다
      rows = o(); for (JSONObject r : rows(s, ds, o().put("property", "번호").put("rich_text", o().put("is_not_empty", true)))) { String k = cell(r, "번호"); if (!rows.has(k)) rows.put(k, o().put("p", r.getString("id")).put("h", "")); } s.set("rows", rows.toString());
    } else rows = obj(s, "rows");
    for (JSONArray a; (a = arr(s, "ans")).length() > 0; ) {
      JSONObject x = a.getJSONObject(0); String pid = x.getString("p"); boolean gone = false;
      try { call(s, "PATCH", "/pages/" + pid, o().put("properties", o().put("상태", pick(x.getBoolean("ok") ? "넣음" : "안 넣음")))); } catch (Err e) { if (!e.id.equals("gone")) throw e; gone = true; }
      if (x.getBoolean("ok") && !gone && x.optString("k").length() > 0 && !rows.has(x.getString("k"))) { boolean in = false; JSONArray it = arr(s, "items"); for (int i = 0; i < it.length(); i++) in |= it.getJSONObject(i).getString("k").equals(x.getString("k")); if (in) { rows.put(x.getString("k"), o().put("p", pid).put("h", "")); s.set("rows", rows.toString()); } }
      synchronized (DATA) { JSONArray b = arr(s, "ans"), c = new JSONArray(); for (int i = 1; i < b.length(); i++) c.put(b.get(i)); s.set("ans", c.toString()); }
    }
    List<JSONObject> ask = rows(s, ds, o().put("property", "상태").put("select", o().put("equals", "부탁"))); JSONArray req = new JSONArray();
    for (JSONObject r : ask) {
      if (req.length() > 19) break; String n = cut(cell(r, "이름"), 60); if (n.length() == 0) continue;
      JSONObject d = r.getJSONObject("properties").optJSONObject("날짜"); d = d == null ? null : d.optJSONObject("date"); String a = d == null ? "" : d.optString("start"), e = d == null || d.isNull("end") ? "" : d.optString("end");
      req.put(o().put("p", r.getString("id")).put("n", n).put("d", a.length() > 10 ? a.substring(0, 10) : a).put("h", a.length() > 15 ? a.substring(11, 16) : "").put("e", e.length() > 10 ? e.substring(0, 10) : e).put("c", cut(cell(r, "카테고리"), 20)).put("w", cut(cell(r, "부탁한 이"), 12)).put("m", cut(cell(r, "메모"), 120)).put("at", r.optString("created_time")));
    }
    synchronized (DATA) { JSONArray a = arr(s, "ans"), c = new JSONArray(); for (int i = 0; i < req.length(); i++) { boolean done = false; for (int j = 0; j < a.length(); j++) done |= a.getJSONObject(j).getString("p").equals(req.getJSONObject(i).getString("p")); if (!done) c.put(req.get(i)); } s.set("req", c.toString()); }
    if (tick != null) tick.go();
    String raw = s.get("items"); if (raw == null) return; JSONArray items = new JSONArray(raw); Set<String> keep = new HashSet<String>(); for (int i = 0; i < items.length(); i++) keep.add(items.getJSONObject(i).getString("k"));
    List<String> old = new ArrayList<String>(); for (Iterator<?> k = rows.keys(); k.hasNext(); ) { String x = (String) k.next(); if (!keep.contains(x)) old.add(x); }
    for (String k : old) { try { call(s, "PATCH", "/pages/" + rows.getJSONObject(k).getString("p"), o().put("in_trash", true)); } catch (Err e) { if (!e.id.equals("gone")) throw e; } rows.remove(k); s.set("rows", rows.toString()); }
    for (int i = 0; i < items.length(); i++) {
      JSONObject x = items.getJSONObject(i), row = rows.optJSONObject(x.getString("k")), p = props(x); String h = Integer.toHexString((x.getString("n") + "|" + x.getString("d") + "|" + x.optString("e") + "|" + x.getString("t") + "|" + x.optString("c") + "|" + x.optBoolean("x")).hashCode());
      if (row != null && h.equals(row.getString("h"))) continue;
      if (row != null) try { call(s, "PATCH", "/pages/" + row.getString("p"), o().put("properties", p)); row.put("h", h); s.set("rows", rows.toString()); continue; } catch (Err e) { if (!e.id.equals("gone")) throw e; }
      JSONObject n = call(s, "POST", "/pages", o().put("parent", o().put("type", "data_source_id").put("data_source_id", ds)).put("properties", p)); rows.put(x.getString("k"), o().put("p", n.getString("id")).put("h", h)); s.set("rows", rows.toString());
    }
  }
}
