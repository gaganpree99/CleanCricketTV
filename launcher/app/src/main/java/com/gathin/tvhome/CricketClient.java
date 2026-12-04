package com.gathin.tvhome;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Fetches all cricket matches directly from Cricbuzz in exact Cricbuzz page order
 * and formats them in Cricbuzz's 2-row card style.
 */
public final class CricketClient {

    public static final class Match {
        public final int matchId;
        public final String series;
        public final String badge;
        public final String formatTag;
        public final String team1;
        public final String score1;
        public final String team2;
        public final String score2;
        public final String status;
        public final int activeTeam; // 1, 2, or 0
        public final boolean isLive;

        Match(int matchId, String series, String badge, String formatTag, String team1, String score1, String team2, String score2,
              String status, int activeTeam, boolean isLive) {
            this.matchId = matchId;
            this.series = series;
            this.badge = badge;
            this.formatTag = formatTag;
            this.team1 = team1;
            this.score1 = score1;
            this.team2 = team2;
            this.score2 = score2;
            this.status = status;
            this.activeTeam = activeTeam;
            this.isLive = isLive;
        }
    }

    public static final class Batter {
        public final String name;
        public final String outDesc;
        public final int runs;
        public final int balls;
        public final int fours;
        public final int sixes;
        public final String sr;
        public final boolean isNotOut;

        Batter(String name, String outDesc, int runs, int balls, int fours, int sixes, String sr, boolean isNotOut) {
            this.name = name;
            this.outDesc = outDesc;
            this.runs = runs;
            this.balls = balls;
            this.fours = fours;
            this.sixes = sixes;
            this.sr = sr;
            this.isNotOut = isNotOut;
        }
    }

    public static final class Bowler {
        public final String name;
        public final String overs;
        public final int maidens;
        public final int runs;
        public final int wickets;
        public final String econ;

        Bowler(String name, String overs, int maidens, int runs, int wickets, String econ) {
            this.name = name;
            this.overs = overs;
            this.maidens = maidens;
            this.runs = runs;
            this.wickets = wickets;
            this.econ = econ;
        }
    }

    public static final class Innings {
        public final int id;
        public final String teamShort;
        public final String teamFull;
        public final int runs;
        public final int wickets;
        public final String overs;
        public final String runRate;
        public final String extrasText;
        public final List<Batter> batters;
        public final List<Bowler> bowlers;

        Innings(int id, String teamShort, String teamFull, int runs, int wickets, String overs,
                String runRate, String extrasText, List<Batter> batters, List<Bowler> bowlers) {
            this.id = id;
            this.teamShort = teamShort;
            this.teamFull = teamFull;
            this.runs = runs;
            this.wickets = wickets;
            this.overs = overs;
            this.runRate = runRate;
            this.extrasText = extrasText;
            this.batters = batters;
            this.bowlers = bowlers;
        }

        public String headlineScore() {
            String base = wickets >= 10 ? String.valueOf(runs) : (runs + "-" + wickets);
            return overs.isEmpty() ? base : (base + " (" + overs + ")");
        }
    }

    public static final class Scorecard {
        public final String status;
        public final String venue;
        public final List<Innings> innings;

        Scorecard(String status, String venue, List<Innings> innings) {
            this.status = status;
            this.venue = venue;
            this.innings = innings;
        }
    }

    public interface ScorecardCallback {
        void onScorecard(Scorecard scorecard);
    }

    public static final class Feed {
        public final List<Match> matches;
        public final List<Match> indiaNext;

        Feed(List<Match> matches, List<Match> indiaNext) {
            this.matches = matches;
            this.indiaNext = indiaNext;
        }
    }

    public interface Callback {
        void onScores(Feed feed);
    }

    private static final String CRICBUZZ_URL = "https://www.cricbuzz.com/cricket-match/live-scores";
    private static final String CRICBUZZ_IND_URL = "https://www.cricbuzz.com/cricket-team/india/2/schedule";
    private static final long TTL_MS = 20L * 1000;
    private static final int MAX_MAIN_MATCHES = 10; // 5 pages x 2 tiles
    private static final ExecutorService EXEC = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private static final Map<String, String> FLAGS = new HashMap<>();
    private static final Map<String, String> IPL_BADGES = new HashMap<>();

    static {
        FLAGS.put("IND", "🇮🇳");
        FLAGS.put("AUS", "🇦🇺");
        FLAGS.put("ENG", "🏴󠁧󠁢󠁥󠁮󠁧󠁿");
        FLAGS.put("NZ", "🇳🇿");
        FLAGS.put("RSA", "🇿🇦");
        FLAGS.put("SA", "🇿🇦");
        FLAGS.put("PAK", "🇵🇰");
        FLAGS.put("SL", "🇱🇰");
        FLAGS.put("BAN", "🇧🇩");
        FLAGS.put("WI", "🌴");
        FLAGS.put("AFG", "🇦🇫");
        FLAGS.put("ZIM", "🇿🇼");
        FLAGS.put("IRE", "🇮🇪");
        FLAGS.put("SCO", "🏴󠁧󠁢󠁳󠁣󠁴󠁿");
        FLAGS.put("NED", "🇳🇱");
        FLAGS.put("NAM", "🇳🇦");
        FLAGS.put("NEP", "🇳🇵");
        FLAGS.put("UAE", "🇦🇪");
        FLAGS.put("USA", "🇺🇸");
        FLAGS.put("OMA", "🇴🇲");

        IPL_BADGES.put("CSK", "🟡");
        IPL_BADGES.put("MI", "🔵");
        IPL_BADGES.put("RCB", "🔴");
        IPL_BADGES.put("KKR", "🟣");
        IPL_BADGES.put("RR", "🩷");
        IPL_BADGES.put("SRH", "🟠");
        IPL_BADGES.put("DC", "🔵");
        IPL_BADGES.put("PBKS", "🔴");
        IPL_BADGES.put("GT", "🩵");
        IPL_BADGES.put("LSG", "🔷");
    }

    private static final String PREFS = "cricket_cache";
    private static final long INDIA_TTL_MS = 6L * 60L * 60L * 1000L;
    private static long lastFetchMs = 0;
    private static long lastIndiaFetchMs = 0;
    private static Feed cachedFeed = null;
    private static List<Match> cachedIndia = null;

    private CricketClient() {}

    public static void fetch(Context context, Callback cb) {
        final Context app = context.getApplicationContext();
        long now = System.currentTimeMillis();
        if (cachedFeed != null && (now - lastFetchMs) < TTL_MS) {
            Feed snap = new Feed(new ArrayList<>(cachedFeed.matches), new ArrayList<>(cachedFeed.indiaNext));
            MAIN.post(() -> cb.onScores(snap));
            return;
        }
        EXEC.execute(() -> {
            // Emit disk-cached feed immediately on cold boot before Wi-Fi is ready
            if (cachedFeed == null) {
                Feed disk = loadFromPrefs(app);
                if (disk != null && !disk.matches.isEmpty()) {
                    cachedFeed = disk;
                    if (!disk.indiaNext.isEmpty()) {
                        cachedIndia = new ArrayList<>(disk.indiaNext);
                    }
                    Feed snap = new Feed(new ArrayList<>(disk.matches), new ArrayList<>(disk.indiaNext));
                    MAIN.post(() -> cb.onScores(snap));
                }
            }
            try {
                String html = httpGet(CRICBUZZ_URL);
                if (html == null) return;
                String unescaped = html.replace("\\\"", "\"");

                List<Match> result = new ArrayList<>();
                Set<Integer> seen = new HashSet<>();

                int idx = 0;
                while ((idx = unescaped.indexOf("{\"matchInfo\":{", idx)) != -1) {
                    String jsonStr = extractBalancedJson(unescaped, idx);
                    idx += 13;
                    if (jsonStr == null) continue;
                    try {
                        JSONObject obj = new JSONObject(jsonStr);
                        JSONObject mi = obj.optJSONObject("matchInfo");
                        if (mi == null) continue;
                        int matchId = mi.optInt("matchId", -1);
                        if (matchId == -1 || !seen.add(matchId)) continue;

                        String series = mi.optString("seriesName", "");
                        String fmt = mi.optString("matchFormat", "").toUpperCase(Locale.US);
                        String state = mi.optString("state", "");
                        String status = mi.optString("status", "");
                        int currBatId = mi.optInt("currBatTeamId", -1);

                        JSONObject t1Obj = mi.optJSONObject("team1");
                        JSONObject t2Obj = mi.optJSONObject("team2");
                        if (t1Obj == null || t2Obj == null) continue;
                        String t1 = t1Obj.optString("teamSName", "").toUpperCase(Locale.US);
                        String t2 = t2Obj.optString("teamSName", "").toUpperCase(Locale.US);
                        int id1 = t1Obj.optInt("teamId", -2);
                        int id2 = t2Obj.optInt("teamId", -3);

                        boolean isIpl = series.toLowerCase(Locale.US).contains("indian premier league")
                                || (IPL_BADGES.containsKey(t1) && IPL_BADGES.containsKey(t2));

                        JSONObject ms = obj.optJSONObject("matchScore");
                        String s1 = formatScore(ms != null ? ms.optJSONObject("team1Score") : null, "TEST".equals(fmt));
                        String s2 = formatScore(ms != null ? ms.optJSONObject("team2Score") : null, "TEST".equals(fmt));

                        String label1 = badgeFor(t1, isIpl) + "  " + t1;
                        String label2 = badgeFor(t2, isIpl) + "  " + t2;

                        int activeTeam = 0;
                        if (currBatId == id1) activeTeam = 1;
                        else if (currBatId == id2) activeTeam = 2;

                        String fmtIcon = formatIcon(fmt, isIpl);
                        String fmtName = isIpl ? "IPL" : (fmt.equals("T20") ? "T20" : (fmt.equals("TEST") ? "Test" : fmt));
                        boolean isComplete = isCompleteState(state);
                        boolean hasScore = !s1.isEmpty() || !s2.isEmpty();
                        boolean isUpcoming = isUpcomingState(state) && !hasScore;
                        boolean isLive = !isComplete && !isUpcoming;
                        String tag;
                        if (isComplete) {
                            tag = "Result";
                        } else if (isUpcoming) {
                            tag = "Next";
                        } else if ("Innings Break".equalsIgnoreCase(state)) {
                            tag = "Break";
                        } else if ("Stumps".equalsIgnoreCase(state)
                                || "Lunch".equalsIgnoreCase(state)
                                || "Tea".equalsIgnoreCase(state)
                                || "Dinner".equalsIgnoreCase(state)) {
                            tag = state;
                        } else {
                            tag = "Live";
                        }

                        if (isUpcoming) {
                            long startMs = mi.optLong("startDate", 0L);
                            if (startMs > 0L) {
                                java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("MMM d, h:mm a", Locale.getDefault());
                                status = "Starts " + sdf.format(new java.util.Date(startMs));
                            }
                            s1 = "—";
                            s2 = "—";
                        }

                        result.add(new Match(matchId, series, fmtIcon + " " + fmtName + " · " + tag, fmtIcon + " " + fmtName, label1, s1, label2, s2, status, activeTeam, isLive));
                        if (result.size() >= MAX_MAIN_MATCHES) break;
                    } catch (Exception ignored) {
                    }
                }

                // Separate upcoming India matches section (up to 3), cached for 6 hours
                List<Match> indiaList = cachedIndia;
                long nowInd = System.currentTimeMillis();
                if (indiaList == null || indiaList.isEmpty() || (nowInd - lastIndiaFetchMs) >= INDIA_TTL_MS) {
                    String indHtml = httpGet(CRICBUZZ_IND_URL);
                    if (indHtml != null) {
                        List<Match> fetchedInd = fetchUpcomingIndia(indHtml.replace("\\\"", "\""), 3);
                        if (!fetchedInd.isEmpty()) {
                            indiaList = fetchedInd;
                            cachedIndia = fetchedInd;
                            lastIndiaFetchMs = nowInd;
                        }
                    }
                    if (indiaList == null || indiaList.isEmpty()) {
                        List<Match> fallback = fetchUpcomingIndia(unescaped, 3);
                        if (!fallback.isEmpty()) {
                            indiaList = fallback;
                            cachedIndia = fallback;
                            lastIndiaFetchMs = nowInd;
                        }
                    }
                }
                if (indiaList == null) indiaList = new ArrayList<>();

                if (!result.isEmpty()) {
                    lastFetchMs = System.currentTimeMillis();
                    cachedFeed = new Feed(result, indiaList);
                    saveToPrefs(app, cachedFeed);
                    Feed snap = new Feed(new ArrayList<>(result), new ArrayList<>(indiaList));
                    MAIN.post(() -> cb.onScores(snap));
                }
            } catch (Exception ignored) {
            }
        });
    }

    private static void saveToPrefs(Context app, Feed feed) {
        try {
            JSONObject root = new JSONObject();
            root.put("matches", toJsonArray(feed.matches));
            root.put("india", toJsonArray(feed.indiaNext));
            root.put("india_ts", lastIndiaFetchMs);
            app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                    .edit().putString("feed", root.toString()).apply();
        } catch (Exception ignored) {}
    }

    private static Feed loadFromPrefs(Context app) {
        try {
            String raw = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("feed", null);
            if (raw == null) return null;
            JSONObject root = new JSONObject(raw);
            lastIndiaFetchMs = root.optLong("india_ts", 0L);
            return new Feed(fromJsonArray(root.optJSONArray("matches")), fromJsonArray(root.optJSONArray("india")));
        } catch (Exception e) {
            return null;
        }
    }

    private static JSONArray toJsonArray(List<Match> list) throws Exception {
        JSONArray arr = new JSONArray();
        for (Match m : list) {
            JSONObject o = new JSONObject();
            o.put("id", m.matchId);
            o.put("sr", m.series);
            o.put("b", m.badge);
            o.put("f", m.formatTag);
            o.put("t1", m.team1);
            o.put("s1", m.score1);
            o.put("t2", m.team2);
            o.put("s2", m.score2);
            o.put("st", m.status);
            o.put("a", m.activeTeam);
            o.put("l", m.isLive);
            arr.put(o);
        }
        return arr;
    }

    private static List<Match> fromJsonArray(JSONArray arr) throws Exception {
        List<Match> out = new ArrayList<>();
        if (arr == null) return out;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.getJSONObject(i);
            out.add(new Match(o.optInt("id", -1), o.optString("sr", ""), o.optString("b"), o.optString("f"),
                    o.optString("t1"), o.optString("s1"), o.optString("t2"), o.optString("s2"),
                    o.optString("st"), o.optInt("a", 0), o.optBoolean("l", false)));
        }
        return out;
    }

    private static String formatIcon(String fmt, boolean isIpl) {
        if (isIpl) return "🏆";
        if ("TEST".equals(fmt)) return "🔴";
        if ("ODI".equals(fmt)) return "⚪";
        return "⚡";
    }

    private static List<Match> fetchUpcomingIndia(String unescaped, int limit) {
        List<Match> list = new ArrayList<>();
        Set<Integer> seen = new HashSet<>();
        int idx = 0;
        while ((idx = unescaped.indexOf("{\"matchInfo\":{", idx)) != -1) {
            String jsonStr = extractBalancedJson(unescaped, idx);
            idx += 13;
            if (jsonStr == null) continue;
            try {
                JSONObject obj = new JSONObject(jsonStr);
                JSONObject mi = obj.optJSONObject("matchInfo");
                if (mi == null) continue;
                int matchId = mi.optInt("matchId", -1);
                if (matchId == -1 || !seen.add(matchId)) continue;

                JSONObject t1Obj = mi.optJSONObject("team1");
                JSONObject t2Obj = mi.optJSONObject("team2");
                if (t1Obj == null || t2Obj == null) continue;
                String t1 = t1Obj.optString("teamSName", "").toUpperCase(Locale.US);
                String t2 = t2Obj.optString("teamSName", "").toUpperCase(Locale.US);
                if (!"IND".equals(t1) && !"IND".equals(t2)) continue;

                String fmt = mi.optString("matchFormat", "").toUpperCase(Locale.US);
                String matchDesc = mi.optString("matchDesc", "");
                String state = mi.optString("state", "");
                if (isCompleteState(state)) continue;
                JSONObject ms = obj.optJSONObject("matchScore");
                String s1 = formatScore(ms != null ? ms.optJSONObject("team1Score") : null, "TEST".equals(fmt));
                String s2 = formatScore(ms != null ? ms.optJSONObject("team2Score") : null, "TEST".equals(fmt));
                boolean isUpcoming = isUpcomingState(state) && s1.isEmpty() && s2.isEmpty();
                boolean isLive = !isUpcoming;
                String status = mi.optString("status", "");
                long startMs = mi.optLong("startDate", 0L);
                if (isUpcoming && startMs > 0L) {
                    java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("MMM d, h:mm a", Locale.getDefault());
                    status = "Starts " + sdf.format(new java.util.Date(startMs));
                }
                if (s1.isEmpty() && s2.isEmpty()) {
                    s1 = "—";
                    s2 = "—";
                }
                String fmtIcon = formatIcon(fmt, false);
                String fmtName = fmt.equals("T20") ? "T20I" : fmt;
                String descLabel = matchDesc.isEmpty() ? fmtName : matchDesc;
                String series = mi.optString("seriesName", "");
                list.add(new Match(matchId, series, "🇮🇳 " + fmtIcon + " " + fmtName + " · " + (isLive ? "LIVE" : "NEXT"),
                        fmtIcon + " " + descLabel,
                        badgeFor(t1, false) + "  " + t1, s1,
                        badgeFor(t2, false) + "  " + t2, s2,
                        status, "IND".equals(t1) ? 1 : 2, isLive));
                if (list.size() >= limit) break;
            } catch (Exception ignored) {
            }
        }
        return list;
    }

    private static String badgeFor(String code, boolean isIpl) {
        if (isIpl && IPL_BADGES.containsKey(code)) return IPL_BADGES.get(code);
        if (FLAGS.containsKey(code)) return FLAGS.get(code);
        return "🏏";
    }

    private static String formatScore(JSONObject teamScore, boolean isTest) {
        if (teamScore == null) return "";
        JSONObject inn1 = teamScore.optJSONObject("inngs1");
        JSONObject inn2 = teamScore.optJSONObject("inngs2");
        if (inn1 == null || !inn1.has("runs")) return "";
        String s1 = formatInnings(inn1, isTest && inn2 != null && inn2.has("runs"));
        if (inn2 != null && inn2.has("runs")) {
            String s2 = formatInnings(inn2, false);
            return s1 + " & " + s2;
        }
        return s1;
    }

    private static boolean isUpcomingState(String state) {
        return "Preview".equalsIgnoreCase(state) || "Upcoming".equalsIgnoreCase(state);
    }

    private static boolean isCompleteState(String state) {
        return "Complete".equalsIgnoreCase(state)
                || "Abandon".equalsIgnoreCase(state)
                || "No Result".equalsIgnoreCase(state);
    }

    private static String normalizeOvers(String overs) {
        if (overs == null || overs.isEmpty()) return "";
        if (overs.endsWith(".6")) {
            try {
                int whole = Integer.parseInt(overs.substring(0, overs.length() - 2));
                return String.valueOf(whole + 1);
            } catch (NumberFormatException ignored) {
            }
        }
        return overs;
    }

    private static String formatInnings(JSONObject inn, boolean omitOvers) {
        int runs = inn.optInt("runs", 0);
        int wkts = inn.optInt("wickets", 0);
        String overs = normalizeOvers(inn.optString("overs", ""));
        String base = wkts >= 10 ? String.valueOf(runs) : (runs + "-" + wkts);
        if (!omitOvers && !overs.isEmpty() && !"0".equals(overs)) {
            return base + " (" + overs + ")";
        }
        return base;
    }

    public static void fetchScorecard(int matchId, ScorecardCallback cb) {
        if (matchId <= 0) {
            MAIN.post(() -> cb.onScorecard(null));
            return;
        }
        EXEC.execute(() -> {
            Scorecard result = null;
            try {
                String html = httpGet("https://www.cricbuzz.com/live-cricket-scorecard/" + matchId);
                if (html != null) {
                    String u = html.replace("\\\"", "\"");
                    String status = extractJsonStringField(u, "\"status\":\"");
                    String venue = "";
                    int vIdx = u.indexOf("\"venueInfo\":{");
                    if (vIdx != -1) {
                        String vJson = extractBalancedJson(u, vIdx + "\"venueInfo\":".length());
                        if (vJson != null) {
                            JSONObject vo = new JSONObject(vJson);
                            String ground = vo.optString("ground", "");
                            String city = vo.optString("city", "");
                            if (!ground.isEmpty() && !city.isEmpty()) venue = ground + ", " + city;
                            else if (!ground.isEmpty()) venue = ground;
                            else venue = city;
                        }
                    }

                    List<Innings> inningsList = new ArrayList<>();
                    int scIdx = u.indexOf("\"scoreCard\":[");
                    if (scIdx != -1) {
                        String arrStr = extractBalancedArray(u, scIdx + "\"scoreCard\":".length());
                        if (arrStr != null) {
                            JSONArray arr = new JSONArray(arrStr);
                            for (int i = 0; i < arr.length(); i++) {
                                JSONObject inn = arr.getJSONObject(i);
                                int innId = inn.optInt("inningsId", i + 1);
                                JSONObject sd = inn.optJSONObject("scoreDetails");
                                JSONObject bt = inn.optJSONObject("batTeamDetails");
                                JSONObject bwt = inn.optJSONObject("bowlTeamDetails");
                                JSONObject ex = inn.optJSONObject("extrasData");

                                int runs = sd != null ? sd.optInt("runs", 0) : 0;
                                int wkts = sd != null ? sd.optInt("wickets", 0) : 0;
                                String overs = sd != null ? normalizeOvers(sd.optString("overs", "")) : "";
                                String rr = sd != null ? formatDecimal(sd.optDouble("runRate", 0.0)) : "";
                                String teamShort = bt != null ? bt.optString("batTeamShortName", "").toUpperCase(Locale.US) : "";
                                String teamFull = bt != null ? bt.optString("batTeamName", teamShort) : teamShort;

                                String extrasText = "";
                                if (ex != null) {
                                    int tot = ex.optInt("total", 0);
                                    List<String> parts = new ArrayList<>();
                                    if (ex.optInt("byes", 0) > 0) parts.add("b " + ex.optInt("byes"));
                                    if (ex.optInt("legByes", 0) > 0) parts.add("lb " + ex.optInt("legByes"));
                                    if (ex.optInt("wides", 0) > 0) parts.add("w " + ex.optInt("wides"));
                                    if (ex.optInt("noBalls", 0) > 0) parts.add("nb " + ex.optInt("noBalls"));
                                    if (ex.optInt("penalty", 0) > 0) parts.add("p " + ex.optInt("penalty"));
                                    extrasText = parts.isEmpty() ? ("Extras " + tot) : ("Extras " + tot + " (" + joinParts(parts) + ")");
                                }

                                List<Batter> batters = new ArrayList<>();
                                JSONObject batMap = bt != null ? bt.optJSONObject("batsmenData") : null;
                                if (batMap != null) {
                                    for (String key : sortedNumericKeys(batMap)) {
                                        JSONObject b = batMap.optJSONObject(key);
                                        if (b == null) continue;
                                        int bRuns = b.optInt("runs", 0);
                                        int bBalls = b.optInt("balls", 0);
                                        String outDesc = b.optString("outDesc", "").trim();
                                        if (bBalls == 0 && bRuns == 0 && outDesc.isEmpty()) continue;
                                        String name = b.optString("batShortName", b.optString("batName", ""));
                                        if (b.optBoolean("isCaptain", false) && !name.contains("(c)")) name += " (c)";
                                        if (b.optBoolean("isKeeper", false) && !name.contains("(wk)")) name += " (wk)";
                                        boolean notOut = "batting".equalsIgnoreCase(outDesc) || "not out".equalsIgnoreCase(outDesc);
                                        String displayOut = "batting".equalsIgnoreCase(outDesc) ? "not out" : outDesc;
                                        String sr = formatDecimal(b.optDouble("strikeRate", 0.0));
                                        batters.add(new Batter(name, displayOut, bRuns, bBalls,
                                                b.optInt("fours", 0), b.optInt("sixes", 0), sr, notOut));
                                    }
                                }

                                List<Bowler> bowlers = new ArrayList<>();
                                JSONObject bowlMap = bwt != null ? bwt.optJSONObject("bowlersData") : null;
                                if (bowlMap != null) {
                                    for (String key : sortedNumericKeys(bowlMap)) {
                                        JSONObject bw = bowlMap.optJSONObject(key);
                                        if (bw == null) continue;
                                        String bwOv = normalizeOvers(bw.optString("overs", ""));
                                        if (bwOv.isEmpty() || "0".equals(bwOv)) continue;
                                        String name = bw.optString("bowlShortName", bw.optString("bowlName", ""));
                                        String econ = formatDecimal(bw.optDouble("economy", 0.0));
                                        bowlers.add(new Bowler(name, bwOv, bw.optInt("maidens", 0),
                                                bw.optInt("runs", 0), bw.optInt("wickets", 0), econ));
                                    }
                                }

                                inningsList.add(new Innings(innId, teamShort, teamFull, runs, wkts, overs, rr, extrasText, batters, bowlers));
                            }
                        }
                    }
                    result = new Scorecard(status, venue, inningsList);
                }
            } catch (Exception ignored) {
            }
            final Scorecard finalResult = result;
            MAIN.post(() -> cb.onScorecard(finalResult));
        });
    }

    private static List<String> sortedNumericKeys(JSONObject map) {
        List<String> keys = new ArrayList<>();
        java.util.Iterator<String> it = map.keys();
        while (it.hasNext()) keys.add(it.next());
        java.util.Collections.sort(keys, (a, b) -> Integer.compare(trailingNumber(a), trailingNumber(b)));
        return keys;
    }

    private static int trailingNumber(String key) {
        int i = key.length() - 1;
        while (i >= 0 && Character.isDigit(key.charAt(i))) i--;
        try {
            return Integer.parseInt(key.substring(i + 1));
        } catch (Exception e) {
            return 0;
        }
    }

    private static String joinParts(List<String> parts) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.size(); i++) {
            if (i > 0) sb.append(", ");
            sb.append(parts.get(i));
        }
        return sb.toString();
    }

    private static String formatDecimal(double v) {
        if (Double.isNaN(v) || Double.isInfinite(v)) return "0.0";
        return String.format(Locale.US, "%.1f", v);
    }

    private static String extractJsonStringField(String s, String marker) {
        int i = s.indexOf(marker);
        if (i == -1) return "";
        int start = i + marker.length();
        int end = s.indexOf('"', start);
        return end > start ? s.substring(start, end) : "";
    }

    private static String extractBalancedArray(String s, int start) {
        int depth = 0;
        boolean inStr = false;
        boolean esc = false;
        int limit = Math.min(s.length(), start + 200000);
        for (int i = start; i < limit; i++) {
            char c = s.charAt(i);
            if (esc) {
                esc = false;
                continue;
            }
            if (c == '\\' && inStr) {
                esc = true;
                continue;
            }
            if (c == '"') {
                inStr = !inStr;
                continue;
            }
            if (!inStr) {
                if (c == '[') depth++;
                else if (c == ']') {
                    depth--;
                    if (depth == 0) return s.substring(start, i + 1);
                }
            }
        }
        return null;
    }

    private static String extractBalancedJson(String s, int start) {
        int depth = 0;
        boolean inStr = false;
        boolean esc = false;
        int limit = Math.min(s.length(), start + 8000);
        for (int i = start; i < limit; i++) {
            char c = s.charAt(i);
            if (esc) {
                esc = false;
                continue;
            }
            if (c == '\\' && inStr) {
                esc = true;
                continue;
            }
            if (c == '"') {
                inStr = !inStr;
                continue;
            }
            if (!inStr) {
                if (c == '{') depth++;
                else if (c == '}') {
                    depth--;
                    if (depth == 0) return s.substring(start, i + 1);
                }
            }
        }
        return null;
    }

    private static String httpGet(String urlStr) {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(urlStr).openConnection();
            conn.setConnectTimeout(6000);
            conn.setReadTimeout(6000);
            conn.setUseCaches(false);
            conn.setRequestProperty("Cache-Control", "no-cache");
            conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36");
            if (conn.getResponseCode() != 200) return null;
            InputStream is = conn.getInputStream();
            byte[] buf = new byte[8192];
            StringBuilder sb = new StringBuilder();
            int n;
            while ((n = is.read(buf)) != -1) {
                sb.append(new String(buf, 0, n, "UTF-8"));
            }
            is.close();
            return sb.toString();
        } catch (Exception e) {
            return null;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }
}
