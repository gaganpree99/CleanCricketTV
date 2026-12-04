package com.gathin.tvhome;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Lightweight, zero-dependency weather fetcher using ipwho.is + Open-Meteo.
 * Caches location for 24h and weather for 30m in SharedPreferences.
 */
public final class WeatherClient {

    public static final class Data {
        public final String icon;
        public final String tempCond;
        public final String hiLo;
        public final String forecast;

        Data(String icon, String tempCond, String hiLo, String forecast) {
            this.icon = icon;
            this.tempCond = tempCond;
            this.hiLo = hiLo;
            this.forecast = forecast;
        }
    }

    public interface Callback {
        void onWeather(Data data);
    }

    private static final String PREFS = "neo_weather";
    private static final long LOC_TTL_MS = 24L * 60 * 60 * 1000;
    private static final long WEATHER_TTL_MS = 30L * 60 * 1000;
    private static final ExecutorService EXEC = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private WeatherClient() {}

    public static void fetch(Context context, Callback cb) {
        final Context app = context.getApplicationContext();
        EXEC.execute(() -> {
            SharedPreferences sp = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            long now = System.currentTimeMillis();
            long lastWeather = sp.getLong("weather_ts", 0);
            String cachedJson = sp.getString("weather_json", null);
            String city = sp.getString("city", "");

            if (cachedJson != null && (now - lastWeather) < WEATHER_TTL_MS) {
                Data d = parseWeather(cachedJson, city);
                if (d != null) {
                    MAIN.post(() -> cb.onWeather(d));
                    return;
                }
            }

            try {
                double lat = Double.longBitsToDouble(sp.getLong("lat", 0));
                double lon = Double.longBitsToDouble(sp.getLong("lon", 0));
                long lastLoc = sp.getLong("loc_ts", 0);

                if (lastLoc == 0 || (now - lastLoc) > LOC_TTL_MS || (lat == 0 && lon == 0)) {
                    String locRaw = httpGet("https://ipwho.is/");
                    if (locRaw != null) {
                        JSONObject loc = new JSONObject(locRaw);
                        if (loc.optBoolean("success", true) && loc.has("latitude") && loc.has("longitude")) {
                            lat = loc.getDouble("latitude");
                            lon = loc.getDouble("longitude");
                            city = loc.optString("city", "");
                            sp.edit()
                                    .putLong("lat", Double.doubleToRawLongBits(lat))
                                    .putLong("lon", Double.doubleToRawLongBits(lon))
                                    .putString("city", city)
                                    .putLong("loc_ts", now)
                                    .apply();
                        }
                    }
                }

                if (lat == 0 && lon == 0) return;

                String url = String.format(Locale.US,
                        "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f"
                                + "&current=temperature_2m,weather_code"
                                + "&hourly=temperature_2m,weather_code"
                                + "&daily=temperature_2m_max,temperature_2m_min"
                                + "&timezone=auto&forecast_days=2",
                        lat, lon);

                String raw = httpGet(url);
                if (raw == null) return;
                Data parsed = parseWeather(raw, city);
                if (parsed != null) {
                    sp.edit().putString("weather_json", raw).putLong("weather_ts", now).apply();
                    MAIN.post(() -> cb.onWeather(parsed));
                }
            } catch (Exception ignored) {
                if (cachedJson != null) {
                    Data d = parseWeather(cachedJson, city);
                    if (d != null) MAIN.post(() -> cb.onWeather(d));
                }
            }
        });
    }

    private static Data parseWeather(String raw, String city) {
        try {
            JSONObject root = new JSONObject(raw);
            JSONObject cur = root.getJSONObject("current");
            int temp = (int) Math.round(cur.getDouble("temperature_2m"));
            int code = cur.getInt("weather_code");

            JSONObject daily = root.getJSONObject("daily");
            int hi = (int) Math.round(daily.getJSONArray("temperature_2m_max").getDouble(0));
            int lo = (int) Math.round(daily.getJSONArray("temperature_2m_min").getDouble(0));

            String icon = wmoIcon(code);
            String cond = wmoLabel(code);
            String tempCond = temp + "°C " + cond;
            String sub = lo + "° / " + hi + "°";
            return new Data(icon, tempCond, sub, "");
        } catch (Exception e) {
            return null;
        }
    }

    private static String wmoIcon(int code) {
        if (code == 0) return "☀";
        if (code <= 3) return "⛅";
        if (code <= 48) return "🌫";
        if (code <= 67) return "🌧";
        if (code <= 77) return "❄";
        if (code <= 82) return "🌦";
        return "⛈";
    }

    private static String wmoLabel(int code) {
        if (code == 0) return "Clear";
        if (code == 1) return "Mainly Clear";
        if (code == 2) return "Partly Cloudy";
        if (code == 3) return "Overcast";
        if (code <= 48) return "Fog";
        if (code <= 55) return "Drizzle";
        if (code <= 67) return "Rain";
        if (code <= 77) return "Snow";
        if (code <= 82) return "Showers";
        return "Storm";
    }

    private static String httpGet(String urlStr) {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(urlStr).openConnection();
            conn.setConnectTimeout(5000);
            conn.setReadTimeout(5000);
            conn.setRequestProperty("User-Agent", "CleanYourTV/1.0");
            if (conn.getResponseCode() != 200) return null;
            BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream()));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) sb.append(line);
            br.close();
            return sb.toString();
        } catch (Exception e) {
            return null;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }
}
