package com.mytvlauncher.home;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;

import org.json.JSONArray;
import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class Prefs {
    private static final String PREF_NAME = "tvos_launcher_prefs";

    private static final String KEY_DOCK_INIT = "dock_initialized";
    private static final String KEY_HIDDEN_INIT = "hidden_defaults_v2_applied";
    private static final String KEY_PINNED = "pinned_packages";
    private static final String KEY_ORDER = "app_order";
    private static final String KEY_HIDDEN = "hidden_packages";
    private static final String KEY_HIDDEN_INPUTS = "hidden_inputs";
    private static final String KEY_CUSTOM_APP_NAMES = "custom_app_names_json";
    private static final String KEY_CUSTOM_INPUT_NAMES = "custom_input_names_json";

    private static final String KEY_THEME = "theme_id";
    private static final String KEY_COLUMNS = "grid_columns";
    private static final String KEY_LABEL_MODE = "label_mode";
    private static final String KEY_CARD_STYLE = "card_style";
    private static final String KEY_BRAND_GLOW = "brand_glow_aura";
    private static final String KEY_PARALLAX = "parallax_tilt";
    private static final String KEY_SLIDESHOW_MIN = "slideshow_minutes";
    private static final String KEY_IDLE_MIN = "idle_screensaver_minutes";

    private static final String KEY_SHOW_INPUTS = "show_inputs";
    private static final String KEY_SHOW_MOBILE = "show_mobile_apps";
    private static final String KEY_SHOW_CLOCK = "show_clock";
    private static final String KEY_SHOW_DATE = "show_date";
    private static final String KEY_WALLPAPER_DIM = "wallpaper_dim";

    private static final String KEY_WEATHER_ENABLED = "weather_enabled";
    private static final String KEY_WEATHER_CITY = "weather_city";
    private static final String KEY_WEATHER_LAT = "weather_lat";
    private static final String KEY_WEATHER_LON = "weather_lon";
    private static final String KEY_WEATHER_TEXT = "weather_cached_text";
    private static final String KEY_WEATHER_TS = "weather_cached_ts";

    private static final String KEY_PIN_HASH = "control_pin_hash";
    private static final String KEY_GITHUB_REPO = "github_repo_slug";

    public static final int THEME_DYNAMIC = 0;
    public static final int THEME_OBSIDIAN = 1;
    public static final int THEME_MIDNIGHT = 2;
    public static final int THEME_AURORA = 3;
    public static final int THEME_SUNSET = 4;
    public static final int THEME_PURE_BLACK = 5;
    public static final int THEME_CUSTOM_PHOTO = 6;
    public static final int THEME_SLIDESHOW = 7;

    public static final int LABEL_FOCUSED = 0;
    public static final int LABEL_ALWAYS = 1;
    public static final int LABEL_NEVER = 2;

    public static final int CARD_ORIGINAL = 0;
    public static final int CARD_DARK_GLASS = 1;

    public static final int DIM_LIGHT = 0;
    public static final int DIM_MEDIUM = 1;
    public static final int DIM_DARK = 2;

    public static final int MAX_DOCK = 6;

    public static final String[] THEME_NAMES = {
            "Dynamic App Tint",
            "Obsidian Dark",
            "Midnight Blue",
            "Deep Aurora",
            "Warm Ember",
            "Pure OLED Black",
            "Custom Photo / Google Photos",
            "Wallpaper Slideshow"
    };

    public static final String[] LABEL_MODE_NAMES = {
            "Focused Only (tvOS)",
            "Always Show",
            "Minimal (Hide All)"
    };

    public static final String[] CARD_STYLE_NAMES = {
            "Original Banners",
            "Dark Glass"
    };

    public static final String[] DIM_NAMES = {
            "Light (25%)",
            "Medium (45%)",
            "Dark (68%)"
    };

    public static final int[] SLIDESHOW_OPTIONS = {0, 1, 5, 15};
    public static final int[] IDLE_OPTIONS = {0, 2, 5, 10};

    private static final String[] DEFAULT_DOCK_CANDIDATES = {
            "com.netflix.ninja",
            "com.amazon.amazonvideo.livingroom",
            "com.google.android.youtube.tv",
            "in.startv.hotstar",
            "org.videolan.vlc"
    };

    private static final String[] DEFAULT_HIDDEN_PACKAGES = {
            "com.airoha.ble.ota"
    };

    private final SharedPreferences sp;

    public Prefs(Context context) {
        sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public boolean isDockInitialized() { return sp.getBoolean(KEY_DOCK_INIT, false); }
    public boolean isHiddenDefaultsApplied() { return sp.getBoolean(KEY_HIDDEN_INIT, false); }
    public void markHiddenDefaultsApplied() { sp.edit().putBoolean(KEY_HIDDEN_INIT, true).apply(); }
    public List<String> getDefaultDockCandidates() { return Arrays.asList(DEFAULT_DOCK_CANDIDATES); }
    public List<String> getDefaultHiddenPackages() { return Arrays.asList(DEFAULT_HIDDEN_PACKAGES); }

    public List<String> getPinned() { return split(sp.getString(KEY_PINNED, "")); }
    public void setPinned(List<String> pkgs) {
        sp.edit().putBoolean(KEY_DOCK_INIT, true).putString(KEY_PINNED, join(pkgs)).apply();
    }

    public List<String> getOrder() { return split(sp.getString(KEY_ORDER, "")); }
    public void setOrder(List<String> pkgs) { sp.edit().putString(KEY_ORDER, join(pkgs)).apply(); }

    public Set<String> getHidden() { return new LinkedHashSet<>(split(sp.getString(KEY_HIDDEN, ""))); }
    public void setHidden(Set<String> pkgs) { sp.edit().putString(KEY_HIDDEN, join(new ArrayList<>(pkgs))).apply(); }

    public Set<String> getHiddenInputs() { return new LinkedHashSet<>(split(sp.getString(KEY_HIDDEN_INPUTS, ""))); }
    public void setHiddenInputs(Set<String> ids) { sp.edit().putString(KEY_HIDDEN_INPUTS, join(new ArrayList<>(ids))).apply(); }

    public Map<String, String> getCustomAppNames() { return readMap(KEY_CUSTOM_APP_NAMES); }
    public void setCustomAppName(String pkg, String name) { writeMapEntry(KEY_CUSTOM_APP_NAMES, pkg, name); }

    public Map<String, String> getCustomInputNames() { return readMap(KEY_CUSTOM_INPUT_NAMES); }
    public void setCustomInputName(String inputKey, String name) { writeMapEntry(KEY_CUSTOM_INPUT_NAMES, inputKey, name); }

    public int getThemeId() {
        int id = sp.getInt(KEY_THEME, THEME_DYNAMIC);
        return (id < 0 || id >= THEME_NAMES.length) ? THEME_DYNAMIC : id;
    }
    public void setThemeId(int id) { sp.edit().putInt(KEY_THEME, id).apply(); }

    public int getGridColumns() {
        int c = sp.getInt(KEY_COLUMNS, 5);
        return (c < 4 || c > 6) ? 5 : c;
    }
    public void setGridColumns(int cols) { sp.edit().putInt(KEY_COLUMNS, cols).apply(); }

    public int getLabelMode() { return sp.getInt(KEY_LABEL_MODE, LABEL_FOCUSED); }
    public void setLabelMode(int mode) { sp.edit().putInt(KEY_LABEL_MODE, mode).apply(); }

    public int getCardStyle() { return sp.getInt(KEY_CARD_STYLE, CARD_ORIGINAL); }
    public void setCardStyle(int style) { sp.edit().putInt(KEY_CARD_STYLE, style).apply(); }

    public boolean isBrandGlowEnabled() { return sp.getBoolean(KEY_BRAND_GLOW, true); }
    public void setBrandGlowEnabled(boolean on) { sp.edit().putBoolean(KEY_BRAND_GLOW, on).apply(); }

    public boolean isParallaxEnabled() { return sp.getBoolean(KEY_PARALLAX, true); }
    public void setParallaxEnabled(boolean on) { sp.edit().putBoolean(KEY_PARALLAX, on).apply(); }

    public int getSlideshowMinutes() { return sp.getInt(KEY_SLIDESHOW_MIN, 5); }
    public void setSlideshowMinutes(int min) { sp.edit().putInt(KEY_SLIDESHOW_MIN, min).apply(); }

    public int getIdleMinutes() { return sp.getInt(KEY_IDLE_MIN, 5); }
    public void setIdleMinutes(int min) { sp.edit().putInt(KEY_IDLE_MIN, min).apply(); }

    public boolean isShowInputs() { return sp.getBoolean(KEY_SHOW_INPUTS, true); }
    public void setShowInputs(boolean show) { sp.edit().putBoolean(KEY_SHOW_INPUTS, show).apply(); }

    public boolean isShowMobileApps() { return sp.getBoolean(KEY_SHOW_MOBILE, false); }
    public void setShowMobileApps(boolean show) { sp.edit().putBoolean(KEY_SHOW_MOBILE, show).apply(); }

    public boolean isShowClock() { return sp.getBoolean(KEY_SHOW_CLOCK, true); }
    public void setShowClock(boolean show) { sp.edit().putBoolean(KEY_SHOW_CLOCK, show).apply(); }

    public boolean isShowDate() { return sp.getBoolean(KEY_SHOW_DATE, true); }
    public void setShowDate(boolean show) { sp.edit().putBoolean(KEY_SHOW_DATE, show).apply(); }

    public int getWallpaperDim() {
        int d = sp.getInt(KEY_WALLPAPER_DIM, DIM_MEDIUM);
        return (d < 0 || d >= DIM_NAMES.length) ? DIM_MEDIUM : d;
    }
    public void setWallpaperDim(int dim) { sp.edit().putInt(KEY_WALLPAPER_DIM, dim).apply(); }

    public boolean isWeatherEnabled() { return sp.getBoolean(KEY_WEATHER_ENABLED, false); }
    public void setWeatherEnabled(boolean on) { sp.edit().putBoolean(KEY_WEATHER_ENABLED, on).apply(); }
    public String getWeatherCity() { return sp.getString(KEY_WEATHER_CITY, ""); }
    public double getWeatherLat() { return Double.longBitsToDouble(sp.getLong(KEY_WEATHER_LAT, Double.doubleToRawLongBits(0.0))); }
    public double getWeatherLon() { return Double.longBitsToDouble(sp.getLong(KEY_WEATHER_LON, Double.doubleToRawLongBits(0.0))); }
    public void setWeatherLocation(String city, double lat, double lon) {
        sp.edit()
                .putString(KEY_WEATHER_CITY, city)
                .putLong(KEY_WEATHER_LAT, Double.doubleToRawLongBits(lat))
                .putLong(KEY_WEATHER_LON, Double.doubleToRawLongBits(lon))
                .apply();
    }
    public String getWeatherText() { return sp.getString(KEY_WEATHER_TEXT, ""); }
    public long getWeatherTimestamp() { return sp.getLong(KEY_WEATHER_TS, 0L); }
    public void setWeatherCache(String text, long ts) {
        sp.edit().putString(KEY_WEATHER_TEXT, text).putLong(KEY_WEATHER_TS, ts).apply();
    }

    public boolean hasPin() {
        String h = sp.getString(KEY_PIN_HASH, "");
        return h != null && !h.isEmpty();
    }
    public void setPin(String pin) {
        if (pin == null || pin.isEmpty()) {
            sp.edit().remove(KEY_PIN_HASH).apply();
        } else {
            sp.edit().putString(KEY_PIN_HASH, hashPin(pin)).apply();
        }
    }
    public boolean verifyPin(String pin) {
        if (!hasPin()) return true;
        return hashPin(pin).equals(sp.getString(KEY_PIN_HASH, ""));
    }

    public String getGithubRepo() { return sp.getString(KEY_GITHUB_REPO, ""); }
    public void setGithubRepo(String repo) { sp.edit().putString(KEY_GITHUB_REPO, repo == null ? "" : repo.trim()).apply(); }

    public void resetLayout() {
        sp.edit()
                .remove(KEY_DOCK_INIT)
                .remove(KEY_HIDDEN_INIT)
                .remove(KEY_PINNED)
                .remove(KEY_ORDER)
                .remove(KEY_HIDDEN)
                .remove(KEY_HIDDEN_INPUTS)
                .remove(KEY_CUSTOM_APP_NAMES)
                .remove(KEY_CUSTOM_INPUT_NAMES)
                .apply();
    }

    public String exportJson() throws Exception {
        JSONObject obj = new JSONObject();
        obj.put("version", "1.2.0");
        obj.put("pinned", new JSONArray(getPinned()));
        obj.put("order", new JSONArray(getOrder()));
        obj.put("hidden", new JSONArray(new ArrayList<>(getHidden())));
        obj.put("hiddenInputs", new JSONArray(new ArrayList<>(getHiddenInputs())));
        obj.put("customAppNames", new JSONObject(getCustomAppNames()));
        obj.put("customInputNames", new JSONObject(getCustomInputNames()));
        obj.put("themeId", getThemeId());
        obj.put("columns", getGridColumns());
        obj.put("labelMode", getLabelMode());
        obj.put("cardStyle", getCardStyle());
        obj.put("brandGlow", isBrandGlowEnabled());
        obj.put("parallax", isParallaxEnabled());
        obj.put("slideshowMin", getSlideshowMinutes());
        obj.put("idleMin", getIdleMinutes());
        obj.put("showInputs", isShowInputs());
        obj.put("showMobile", isShowMobileApps());
        obj.put("showClock", isShowClock());
        obj.put("showDate", isShowDate());
        obj.put("wallpaperDim", getWallpaperDim());
        obj.put("weatherEnabled", isWeatherEnabled());
        obj.put("weatherCity", getWeatherCity());
        obj.put("weatherLat", getWeatherLat());
        obj.put("weatherLon", getWeatherLon());
        obj.put("githubRepo", getGithubRepo());
        return obj.toString(2);
    }

    public void importJson(String raw) throws Exception {
        JSONObject obj = new JSONObject(raw);
        SharedPreferences.Editor ed = sp.edit();
        if (obj.has("pinned")) {
            ed.putBoolean(KEY_DOCK_INIT, true);
            ed.putString(KEY_PINNED, join(toList(obj.getJSONArray("pinned"))));
        }
        if (obj.has("order")) ed.putString(KEY_ORDER, join(toList(obj.getJSONArray("order"))));
        if (obj.has("hidden")) {
            ed.putBoolean(KEY_HIDDEN_INIT, true);
            ed.putString(KEY_HIDDEN, join(toList(obj.getJSONArray("hidden"))));
        }
        if (obj.has("hiddenInputs")) ed.putString(KEY_HIDDEN_INPUTS, join(toList(obj.getJSONArray("hiddenInputs"))));
        if (obj.has("customAppNames")) ed.putString(KEY_CUSTOM_APP_NAMES, obj.getJSONObject("customAppNames").toString());
        if (obj.has("customInputNames")) ed.putString(KEY_CUSTOM_INPUT_NAMES, obj.getJSONObject("customInputNames").toString());
        if (obj.has("themeId")) ed.putInt(KEY_THEME, obj.getInt("themeId"));
        if (obj.has("columns")) ed.putInt(KEY_COLUMNS, obj.getInt("columns"));
        if (obj.has("labelMode")) ed.putInt(KEY_LABEL_MODE, obj.getInt("labelMode"));
        if (obj.has("cardStyle")) ed.putInt(KEY_CARD_STYLE, obj.getInt("cardStyle"));
        if (obj.has("brandGlow")) ed.putBoolean(KEY_BRAND_GLOW, obj.getBoolean("brandGlow"));
        if (obj.has("parallax")) ed.putBoolean(KEY_PARALLAX, obj.getBoolean("parallax"));
        if (obj.has("slideshowMin")) ed.putInt(KEY_SLIDESHOW_MIN, obj.getInt("slideshowMin"));
        if (obj.has("idleMin")) ed.putInt(KEY_IDLE_MIN, obj.getInt("idleMin"));
        if (obj.has("showInputs")) ed.putBoolean(KEY_SHOW_INPUTS, obj.getBoolean("showInputs"));
        if (obj.has("showMobile")) ed.putBoolean(KEY_SHOW_MOBILE, obj.getBoolean("showMobile"));
        if (obj.has("showClock")) ed.putBoolean(KEY_SHOW_CLOCK, obj.getBoolean("showClock"));
        if (obj.has("showDate")) ed.putBoolean(KEY_SHOW_DATE, obj.getBoolean("showDate"));
        if (obj.has("wallpaperDim")) ed.putInt(KEY_WALLPAPER_DIM, obj.getInt("wallpaperDim"));
        if (obj.has("weatherEnabled")) ed.putBoolean(KEY_WEATHER_ENABLED, obj.getBoolean("weatherEnabled"));
        if (obj.has("weatherCity")) ed.putString(KEY_WEATHER_CITY, obj.getString("weatherCity"));
        if (obj.has("weatherLat")) ed.putLong(KEY_WEATHER_LAT, Double.doubleToRawLongBits(obj.getDouble("weatherLat")));
        if (obj.has("weatherLon")) ed.putLong(KEY_WEATHER_LON, Double.doubleToRawLongBits(obj.getDouble("weatherLon")));
        if (obj.has("githubRepo")) ed.putString(KEY_GITHUB_REPO, obj.getString("githubRepo"));
        ed.apply();
    }

    private Map<String, String> readMap(String key) {
        Map<String, String> out = new LinkedHashMap<>();
        try {
            String raw = sp.getString(key, "{}");
            JSONObject obj = new JSONObject(raw);
            Iterator<String> it = obj.keys();
            while (it.hasNext()) {
                String k = it.next();
                String v = obj.optString(k, "");
                if (!v.isEmpty()) out.put(k, v);
            }
        } catch (Throwable ignored) {}
        return out;
    }

    private void writeMapEntry(String key, String entryKey, String value) {
        Map<String, String> m = readMap(key);
        if (value == null || value.trim().isEmpty()) {
            m.remove(entryKey);
        } else {
            m.put(entryKey, value.trim());
        }
        sp.edit().putString(key, new JSONObject(m).toString()).apply();
    }

    private static List<String> toList(JSONArray arr) {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < arr.length(); i++) {
            String s = arr.optString(i, "").trim();
            if (!s.isEmpty() && !out.contains(s)) out.add(s);
        }
        return out;
    }

    private static String hashPin(String pin) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] bytes = md.digest(("mytvlauncher_v1:" + pin).getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : bytes) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Throwable t) {
            return pin;
        }
    }

    private static List<String> split(String raw) {
        List<String> out = new ArrayList<>();
        if (raw == null || raw.trim().isEmpty()) return out;
        for (String s : raw.split(",")) {
            String t = s.trim();
            if (!t.isEmpty() && !out.contains(t)) {
                out.add(t);
            }
        }
        return out;
    }

    private static String join(List<String> list) {
        return TextUtils.join(",", list);
    }
}
