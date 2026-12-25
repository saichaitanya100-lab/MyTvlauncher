package com.mytvlauncher.home;

import android.os.Handler;
import android.os.Looper;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import javax.net.ssl.HttpsURLConnection;

public final class UpdateChecker {
    public interface Callback {
        void onResult(boolean updateAvailable, String latestTag, String message);
    }

    private static final ExecutorService EXEC = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private UpdateChecker() {}

    public static void check(String repoSlug, String currentVersion, Callback cb) {
        EXEC.execute(() -> {
            try {
                String clean = repoSlug.trim().replaceAll("^https?://github\\.com/", "").replaceAll("/+$", "");
                HttpsURLConnection conn = (HttpsURLConnection) new URL(
                        "https://api.github.com/repos/" + clean + "/releases/latest"
                ).openConnection();
                conn.setConnectTimeout(6000);
                conn.setReadTimeout(6000);
                conn.setRequestProperty("User-Agent", "MyTvlauncher/" + currentVersion);
                int code = conn.getResponseCode();
                if (code == 404) {
                    MAIN.post(() -> cb.onResult(false, "", "No GitHub releases found yet for " + clean));
                    conn.disconnect();
                    return;
                }
                StringBuilder sb = new StringBuilder();
                try (BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = br.readLine()) != null) sb.append(line);
                } finally {
                    conn.disconnect();
                }
                JSONObject obj = new JSONObject(sb.toString());
                String tag = obj.optString("tag_name", "").replaceFirst("^v", "");
                boolean newer = !tag.isEmpty() && compareVersions(tag, currentVersion) > 0;
                String msg = newer
                        ? ("Version " + tag + " is available (you have " + currentVersion + ").")
                        : ("You are up to date (v" + currentVersion + ").");
                MAIN.post(() -> cb.onResult(newer, tag, msg));
            } catch (Throwable t) {
                MAIN.post(() -> cb.onResult(false, "", "Could not reach GitHub right now."));
            }
        });
    }

    private static int compareVersions(String a, String b) {
        String[] pa = a.split("\\.");
        String[] pb = b.split("\\.");
        int len = Math.max(pa.length, pb.length);
        for (int i = 0; i < len; i++) {
            int va = i < pa.length ? parsePart(pa[i]) : 0;
            int vb = i < pb.length ? parsePart(pb[i]) : 0;
            if (va != vb) return Integer.compare(va, vb);
        }
        return 0;
    }

    private static int parsePart(String s) {
        try {
            return Integer.parseInt(s.replaceAll("[^0-9]", ""));
        } catch (Throwable t) {
            return 0;
        }
    }
}
