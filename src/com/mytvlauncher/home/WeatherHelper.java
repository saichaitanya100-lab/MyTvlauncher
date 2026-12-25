package com.mytvlauncher.home;

import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import javax.net.ssl.HttpsURLConnection;
import java.net.URL;

public final class WeatherHelper {
    public interface GeoCallback {
        void onFound(String displayName, double lat, double lon);
        void onError(String message);
    }

    public interface WeatherCallback {
        void onResult(String formatted);
        void onError();
    }

    private static final ExecutorService EXEC = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private WeatherHelper() {}

    public static void lookupCity(String cityQuery, GeoCallback cb) {
        EXEC.execute(() -> {
            try {
                String encoded = URLEncoder.encode(cityQuery.trim(), "UTF-8");
                String raw = httpsGet("https://geocoding-api.open-meteo.com/v1/search?name=" + encoded + "&count=1&format=json");
                JSONObject root = new JSONObject(raw);
                JSONArray results = root.optJSONArray("results");
                if (results == null || results.length() == 0) {
                    MAIN.post(() -> cb.onError("City not found"));
                    return;
                }
                JSONObject first = results.getJSONObject(0);
                String name = first.optString("name", cityQuery);
                String country = first.optString("country_code", "");
                String display = country.isEmpty() ? name : (name + ", " + country);
                double lat = first.getDouble("latitude");
                double lon = first.getDouble("longitude");
                MAIN.post(() -> cb.onFound(display, lat, lon));
            } catch (Throwable t) {
                MAIN.post(() -> cb.onError("Network unavailable"));
            }
        });
    }

    public static void fetchWeather(double lat, double lon, WeatherCallback cb) {
        EXEC.execute(() -> {
            try {
                String url = String.format(Locale.US,
                        "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f&current=temperature_2m,weather_code&temperature_unit=celsius",
                        lat, lon);
                String raw = httpsGet(url);
                JSONObject root = new JSONObject(raw);
                JSONObject current = root.getJSONObject("current");
                long temp = Math.round(current.getDouble("temperature_2m"));
                int code = current.optInt("weather_code", 0);
                String formatted = temp + "\u00B0C " + conditionLabel(code);
                MAIN.post(() -> cb.onResult(formatted));
            } catch (Throwable t) {
                MAIN.post(cb::onError);
            }
        });
    }

    private static String conditionLabel(int code) {
        if (code == 0) return "Clear";
        if (code <= 3) return "Cloudy";
        if (code == 45 || code == 48) return "Fog";
        if (code >= 51 && code <= 67) return "Rain";
        if (code >= 71 && code <= 77) return "Snow";
        if (code >= 80 && code <= 82) return "Showers";
        if (code >= 95) return "Storm";
        return "";
    }

    private static String httpsGet(String urlStr) throws Exception {
        HttpsURLConnection conn = (HttpsURLConnection) new URL(urlStr).openConnection();
        conn.setConnectTimeout(6000);
        conn.setReadTimeout(6000);
        conn.setRequestProperty("User-Agent", "MyTvlauncher/1.2");
        try (BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) sb.append(line);
            return sb.toString();
        } finally {
            conn.disconnect();
        }
    }
}
