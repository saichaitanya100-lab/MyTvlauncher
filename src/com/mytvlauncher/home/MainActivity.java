package com.mytvlauncher.home;

import android.app.Activity;
import android.app.ActivityManager;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.media.tv.TvContract;
import android.media.tv.TvInputInfo;
import android.media.tv.TvInputManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class MainActivity extends Activity implements AppCardView.Listener {
    private static final String APP_VERSION = "1.2.0";
    private static final int REQ_PICK_WALLPAPER = 4001;
    private static final int REQ_PICK_BANNER = 4002;
    private static final int REQ_EXPORT_BACKUP = 4003;
    private static final int REQ_IMPORT_BACKUP = 4004;
    private static final String WALLPAPER_FILE_NAME = "custom_wallpaper.jpg";
    private static final long WEATHER_TTL_MS = 30L * 60L * 1000L;

    private Prefs prefs;
    private AmbientBackgroundView backgroundView;
    private ScrollView verticalScroll;
    private TextView shelfTitle;
    private TextView shelfBadge;
    private TextView shelfSubtitle;
    private TextView clockView;
    private TextView weatherView;
    private ImageView wifiIcon;
    private LinearLayout controlPill;
    private LinearLayout dockContainer;
    private LinearLayout dockOuterWrapper;
    private LinearLayout gridContainer;
    private LinearLayout inputsSection;
    private LinearLayout inputsRow;

    // Idle screensaver overlay
    private FrameLayout idleOverlay;
    private LinearLayout idleClockGroup;
    private TextView idleTimeView;
    private TextView idleDateView;
    private boolean idleActive = false;
    private long lastUserActivityMs = 0L;
    private int driftStep = 0;

    // Sleep timer state
    private long sleepDeadlineMs = 0L;
    private int sleepMinutesSelected = 0;

    private final List<AppEntry> allApps = new ArrayList<>();
    private final List<AppEntry> inputEntries = new ArrayList<>();
    private final List<File> slideshowFiles = new ArrayList<>();
    private int slideshowIndex = 0;
    private String pendingBannerPkg;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final SimpleDateFormat timeFmt = new SimpleDateFormat("h:mm a", Locale.getDefault());
    private final SimpleDateFormat dateOnlyFmt = new SimpleDateFormat("EEEE, MMMM d", Locale.getDefault());
    private final SimpleDateFormat dateTimeFmt = new SimpleDateFormat("EEE, MMM d \u00B7 h:mm a", Locale.getDefault());
    private String lastFocusedKey;
    private int screenWidthPx;

    private final Runnable tickRunnable = new Runnable() {
        @Override
        public void run() {
            updateClockWeatherWifi();
            checkIdleAndSleep();
            handler.postDelayed(this, 10_000L);
        }
    };

    private final Runnable slideshowRunnable = new Runnable() {
        @Override
        public void run() {
            int mins = prefs.getSlideshowMinutes();
            if (prefs.getThemeId() == Prefs.THEME_SLIDESHOW && mins > 0 && slideshowFiles.size() > 1) {
                slideshowIndex = (slideshowIndex + 1) % slideshowFiles.size();
                Bitmap next = decodeSampledFile(slideshowFiles.get(slideshowIndex), 1280, 720);
                if (next != null) {
                    backgroundView.setWallpaperBitmap(next, true);
                }
                handler.postDelayed(this, mins * 60_000L);
            }
        }
    };

    private final BroadcastReceiver packageReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            reloadAll();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = new Prefs(this);
        lastUserActivityMs = SystemClock.elapsedRealtime();

        DisplayMetrics dm = getResources().getDisplayMetrics();
        screenWidthPx = dm.widthPixels;

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);

        backgroundView = new AmbientBackgroundView(this);
        root.addView(backgroundView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
        ));

        verticalScroll = new ScrollView(this);
        verticalScroll.setVerticalScrollBarEnabled(false);
        verticalScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        verticalScroll.setClipChildren(false);
        verticalScroll.setClipToPadding(false);

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setClipChildren(false);
        content.setClipToPadding(false);
        content.setPadding(dp(48), dp(24), dp(48), dp(28));

        // === TOP BAR ===
        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.TOP);
        topBar.setClipChildren(false);
        LinearLayout.LayoutParams topLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        topLp.bottomMargin = dp(20);
        topBar.setLayoutParams(topLp);

        LinearLayout shelfCol = new LinearLayout(this);
        shelfCol.setOrientation(LinearLayout.VERTICAL);
        shelfCol.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        shelfTitle = new TextView(this);
        shelfTitle.setText("MyTvlauncher");
        shelfTitle.setTextColor(Color.WHITE);
        shelfTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 30f);
        shelfTitle.setTypeface(Typeface.create("sans-serif-light", Typeface.BOLD));
        shelfTitle.setSingleLine(true);
        shelfTitle.setEllipsize(TextUtils.TruncateAt.END);
        shelfTitle.setShadowLayer(10f, 0f, 2f, 0x88000000);
        shelfCol.addView(shelfTitle);

        LinearLayout subRow = new LinearLayout(this);
        subRow.setOrientation(LinearLayout.HORIZONTAL);
        subRow.setGravity(Gravity.CENTER_VERTICAL);
        subRow.setPadding(dp(1), dp(4), 0, 0);

        shelfBadge = new TextView(this);
        shelfBadge.setText("DOCK");
        shelfBadge.setTextColor(0xEEFFFFFF);
        shelfBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f);
        shelfBadge.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        shelfBadge.setLetterSpacing(0.08f);
        shelfBadge.setPadding(dp(7), dp(2), dp(7), dp(2));
        GradientDrawable badgeBg = new GradientDrawable();
        badgeBg.setColor(0x2EFFFFFF);
        badgeBg.setCornerRadius(dp(99));
        badgeBg.setStroke(dp(1), 0x33FFFFFF);
        shelfBadge.setBackground(badgeBg);
        LinearLayout.LayoutParams badgeLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        badgeLp.rightMargin = dp(8);
        shelfBadge.setLayoutParams(badgeLp);
        subRow.addView(shelfBadge);

        shelfSubtitle = new TextView(this);
        shelfSubtitle.setText("Hold OK for options");
        shelfSubtitle.setTextColor(0xB3FFFFFF);
        shelfSubtitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        shelfSubtitle.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        shelfSubtitle.setSingleLine(true);
        shelfSubtitle.setEllipsize(TextUtils.TruncateAt.END);
        shelfSubtitle.setShadowLayer(6f, 0f, 1f, 0x77000000);
        subRow.addView(shelfSubtitle);

        shelfCol.addView(subRow);
        topBar.addView(shelfCol);

        // Right: Glass Control Center Pill (Weather + Date & Time + Wi-Fi + Settings)
        controlPill = new LinearLayout(this);
        controlPill.setOrientation(LinearLayout.HORIZONTAL);
        controlPill.setGravity(Gravity.CENTER_VERTICAL);
        controlPill.setFocusable(true);
        controlPill.setClickable(true);
        controlPill.setPadding(dp(16), dp(9), dp(14), dp(9));
        controlPill.setBackground(makeGlassPill(false));

        weatherView = new TextView(this);
        weatherView.setTextColor(0xD8FFFFFF);
        weatherView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        weatherView.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        weatherView.setPadding(0, 0, dp(10), 0);
        weatherView.setVisibility(View.GONE);
        controlPill.addView(weatherView);

        clockView = new TextView(this);
        clockView.setTextColor(0xF5FFFFFF);
        clockView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        clockView.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        clockView.setPadding(0, 0, dp(10), 0);
        controlPill.addView(clockView);

        wifiIcon = new ImageView(this);
        wifiIcon.setImageResource(R.drawable.ic_wifi);
        wifiIcon.setColorFilter(0xE8FFFFFF);
        LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(dp(16), dp(16));
        wlp.rightMargin = dp(10);
        wifiIcon.setLayoutParams(wlp);
        controlPill.addView(wifiIcon);

        ImageView gearIcon = new ImageView(this);
        gearIcon.setImageResource(R.drawable.ic_settings);
        gearIcon.setColorFilter(0xEEFFFFFF);
        gearIcon.setLayoutParams(new LinearLayout.LayoutParams(dp(17), dp(17)));
        controlPill.addView(gearIcon);

        controlPill.setOnFocusChangeListener((v, hasFocus) -> {
            v.setBackground(makeGlassPill(hasFocus));
            int tint = hasFocus ? 0xFF0E131D : 0xF5FFFFFF;
            clockView.setTextColor(tint);
            weatherView.setTextColor(hasFocus ? 0xCC0E131D : 0xD8FFFFFF);
            wifiIcon.setColorFilter(tint);
            gearIcon.setColorFilter(tint);
            v.animate().scaleX(hasFocus ? 1.05f : 1f).scaleY(hasFocus ? 1.05f : 1f).setDuration(150).start();
            if (hasFocus) {
                updateShelf("Control Center", "SETTINGS", "Themes, cards, weather, PIN, backup & utilities");
            }
        });
        controlPill.setOnClickListener(v -> openControlCenterGuarded());
        topBar.addView(controlPill);

        content.addView(topBar);

        // === FROSTED GLASS TOP DOCK ===
        dockOuterWrapper = new LinearLayout(this);
        dockOuterWrapper.setOrientation(LinearLayout.VERTICAL);
        dockOuterWrapper.setClipChildren(false);
        dockOuterWrapper.setClipToPadding(false);
        GradientDrawable dockBg = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x2EFFFFFF, 0x18FFFFFF}
        );
        dockBg.setCornerRadius(dp(26));
        dockBg.setStroke(dp(1), 0x3DFFFFFF);
        dockOuterWrapper.setBackground(dockBg);
        dockOuterWrapper.setPadding(dp(22), dp(18), dp(22), dp(18));
        LinearLayout.LayoutParams dockWrapLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        dockWrapLp.bottomMargin = dp(22);
        dockOuterWrapper.setLayoutParams(dockWrapLp);

        dockContainer = new LinearLayout(this);
        dockContainer.setOrientation(LinearLayout.HORIZONTAL);
        dockContainer.setGravity(Gravity.CENTER);
        dockContainer.setClipChildren(false);
        dockContainer.setClipToPadding(false);
        dockOuterWrapper.addView(dockContainer);

        content.addView(dockOuterWrapper);

        // === APPS GRID ===
        content.addView(makeSectionHeader("Apps"));

        gridContainer = new LinearLayout(this);
        gridContainer.setOrientation(LinearLayout.VERTICAL);
        gridContainer.setClipChildren(false);
        gridContainer.setClipToPadding(false);
        LinearLayout.LayoutParams gridLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        gridLp.bottomMargin = dp(12);
        gridContainer.setLayoutParams(gridLp);
        content.addView(gridContainer);

        // === INPUTS & LIVE TV ===
        inputsSection = new LinearLayout(this);
        inputsSection.setOrientation(LinearLayout.VERTICAL);
        inputsSection.setClipChildren(false);
        inputsSection.setClipToPadding(false);
        inputsSection.addView(makeSectionHeader("Inputs & Live TV"));

        HorizontalScrollView hScroll = new HorizontalScrollView(this);
        hScroll.setHorizontalScrollBarEnabled(false);
        hScroll.setClipChildren(false);
        hScroll.setClipToPadding(false);
        inputsRow = new LinearLayout(this);
        inputsRow.setOrientation(LinearLayout.HORIZONTAL);
        inputsRow.setClipChildren(false);
        inputsRow.setClipToPadding(false);
        inputsRow.setPadding(dp(2), dp(4), dp(2), dp(12));
        hScroll.addView(inputsRow);
        inputsSection.addView(hScroll);
        content.addView(inputsSection);

        verticalScroll.addView(content);
        root.addView(verticalScroll);

        // === FULL-SCREEN IDLE SCREENSAVER OVERLAY ===
        idleOverlay = new FrameLayout(this);
        idleOverlay.setBackgroundColor(0xD8000000);
        idleOverlay.setAlpha(0f);
        idleOverlay.setVisibility(View.GONE);
        idleClockGroup = new LinearLayout(this);
        idleClockGroup.setOrientation(LinearLayout.VERTICAL);
        idleClockGroup.setGravity(Gravity.CENTER);
        idleTimeView = new TextView(this);
        idleTimeView.setTextColor(0xEEFFFFFF);
        idleTimeView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 64f);
        idleTimeView.setTypeface(Typeface.create("sans-serif-thin", Typeface.NORMAL));
        idleClockGroup.addView(idleTimeView);

        idleDateView = new TextView(this);
        idleDateView.setTextColor(0xA8FFFFFF);
        idleDateView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f);
        idleDateView.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        idleDateView.setPadding(0, dp(6), 0, 0);
        idleClockGroup.addView(idleDateView);

        idleOverlay.addView(idleClockGroup, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
        ));
        root.addView(idleOverlay, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
        ));

        setContentView(root);

        applyWallpaperState();
        updateClockWeatherWifi();

        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_PACKAGE_ADDED);
        filter.addAction(Intent.ACTION_PACKAGE_REMOVED);
        filter.addAction(Intent.ACTION_PACKAGE_CHANGED);
        filter.addDataScheme("package");
        registerReceiver(packageReceiver, filter);

        reloadAll();
    }

    @Override
    protected void onResume() {
        super.onResume();
        lastUserActivityMs = SystemClock.elapsedRealtime();
        handler.removeCallbacks(tickRunnable);
        handler.post(tickRunnable);
        applyWallpaperState();
        updateClockWeatherWifi();
        maybeRefreshWeather();
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(tickRunnable);
        handler.removeCallbacks(slideshowRunnable);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        try {
            unregisterReceiver(packageReceiver);
        } catch (Throwable ignored) {}
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (event.getAction() == KeyEvent.ACTION_DOWN) {
            lastUserActivityMs = SystemClock.elapsedRealtime();
            if (idleActive) {
                hideIdleOverlay();
                return true;
            }
        }
        return super.dispatchKeyEvent(event);
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_MENU || keyCode == KeyEvent.KEYCODE_SETTINGS) {
            openControlCenterGuarded();
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            if (dockContainer.getChildCount() > 0) {
                verticalScroll.smoothScrollTo(0, 0);
                dockContainer.getChildAt(0).requestFocus();
            }
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    private void showIdleOverlay(String customSub) {
        idleActive = true;
        Date now = new Date();
        idleTimeView.setText(timeFmt.format(now));
        idleDateView.setText(customSub != null ? customSub : dateOnlyFmt.format(now));
        idleOverlay.setVisibility(View.VISIBLE);
        idleOverlay.animate().alpha(1f).setDuration(600).start();
        driftStep = (driftStep + 1) % 4;
        float dx = (driftStep == 1 ? 28f : driftStep == 3 ? -28f : 0f);
        float dy = (driftStep == 2 ? 18f : driftStep == 0 ? -18f : 0f);
        idleClockGroup.animate().translationX(dp(dx)).translationY(dp(dy)).setDuration(2500).start();
    }

    private void hideIdleOverlay() {
        idleActive = false;
        idleOverlay.animate().alpha(0f).setDuration(240).withEndAction(() ->
                idleOverlay.setVisibility(View.GONE)).start();
    }

    private void checkIdleAndSleep() {
        long now = SystemClock.elapsedRealtime();
        if (sleepDeadlineMs > 0 && now >= sleepDeadlineMs) {
            sleepDeadlineMs = 0L;
            sleepMinutesSelected = 0;
            showIdleOverlay("Sleep Timer Reached \u00B7 Press any key to dismiss");
            return;
        }
        int idleMin = prefs.getIdleMinutes();
        if (idleMin > 0 && !idleActive && (now - lastUserActivityMs) >= idleMin * 60_000L) {
            showIdleOverlay(null);
        } else if (idleActive) {
            Date nowDate = new Date();
            idleTimeView.setText(timeFmt.format(nowDate));
            driftStep = (driftStep + 1) % 4;
            float dx = (driftStep == 1 ? 30f : driftStep == 3 ? -30f : 0f);
            float dy = (driftStep == 2 ? 20f : driftStep == 0 ? -20f : 0f);
            idleClockGroup.animate().translationX(dp(dx)).translationY(dp(dy)).setDuration(3500).start();
        }
    }

    private File getWallpaperFile() {
        return new File(getFilesDir(), WALLPAPER_FILE_NAME);
    }

    private File getBannerDir() {
        File dir = new File(getFilesDir(), "banners");
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    private File getCustomBannerFile(String pkg) {
        return new File(getBannerDir(), pkg.replaceAll("[^a-zA-Z0-9._-]", "_") + ".jpg");
    }

    private List<File> scanSlideshowFiles() {
        List<File> out = new ArrayList<>();
        List<File> dirs = new ArrayList<>();
        File ext = getExternalFilesDir("wallpapers");
        if (ext != null) dirs.add(ext);
        dirs.add(new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "wallpapers"));

        for (File dir : dirs) {
            if (dir != null && dir.exists() && dir.isDirectory()) {
                File[] files = dir.listFiles();
                if (files != null) {
                    Arrays.sort(files);
                    for (File f : files) {
                        String n = f.getName().toLowerCase(Locale.ROOT);
                        if (f.isFile() && (n.endsWith(".jpg") || n.endsWith(".jpeg") || n.endsWith(".png") || n.endsWith(".webp"))) {
                            out.add(f);
                        }
                    }
                }
            }
        }
        return out;
    }

    private void applyWallpaperState() {
        handler.removeCallbacks(slideshowRunnable);
        backgroundView.setWallpaperDim(prefs.getWallpaperDim());
        int themeId = prefs.getThemeId();

        if (themeId == Prefs.THEME_SLIDESHOW) {
            slideshowFiles.clear();
            slideshowFiles.addAll(scanSlideshowFiles());
            if (!slideshowFiles.isEmpty()) {
                slideshowIndex = slideshowIndex % slideshowFiles.size();
                Bitmap bmp = decodeSampledFile(slideshowFiles.get(slideshowIndex), 1280, 720);
                if (bmp != null) {
                    backgroundView.setWallpaperBitmap(bmp, false);
                    backgroundView.setTheme(Prefs.THEME_SLIDESHOW);
                    int mins = prefs.getSlideshowMinutes();
                    if (mins > 0 && slideshowFiles.size() > 1) {
                        handler.postDelayed(slideshowRunnable, mins * 60_000L);
                    }
                    return;
                }
            }
        }

        File wf = getWallpaperFile();
        if (themeId == Prefs.THEME_CUSTOM_PHOTO && wf.exists() && wf.length() > 0) {
            Bitmap bmp = decodeSampledFile(wf, 1280, 720);
            if (bmp != null) {
                backgroundView.setWallpaperBitmap(bmp, false);
                backgroundView.setTheme(Prefs.THEME_CUSTOM_PHOTO);
                return;
            }
        }

        backgroundView.setWallpaperBitmap(null, false);
        backgroundView.setTheme((themeId == Prefs.THEME_CUSTOM_PHOTO || themeId == Prefs.THEME_SLIDESHOW)
                ? Prefs.THEME_DYNAMIC
                : themeId);
    }

    private void launchPhotoPicker(int reqCode) {
        Intent openDoc = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        openDoc.addCategory(Intent.CATEGORY_OPENABLE);
        openDoc.setType("image/*");
        try {
            startActivityForResult(openDoc, reqCode);
            return;
        } catch (Throwable ignored) {}

        Intent getContent = new Intent(Intent.ACTION_GET_CONTENT);
        getContent.addCategory(Intent.CATEGORY_OPENABLE);
        getContent.setType("image/*");
        try {
            startActivityForResult(getContent, reqCode);
        } catch (Throwable t) {
            Toast.makeText(this, "No photo picker available on this TV.", Toast.LENGTH_LONG).show();
        }
    }

    private void exportBackup() {
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/json");
        intent.putExtra(Intent.EXTRA_TITLE, "mytvlauncher-backup.json");
        try {
            startActivityForResult(intent, REQ_EXPORT_BACKUP);
        } catch (Throwable t) {
            try {
                File out = new File(getExternalFilesDir(null), "mytvlauncher-backup.json");
                try (FileOutputStream fos = new FileOutputStream(out)) {
                    fos.write(prefs.exportJson().getBytes(StandardCharsets.UTF_8));
                }
                Toast.makeText(this, "Saved: " + out.getAbsolutePath(), Toast.LENGTH_LONG).show();
            } catch (Throwable e) {
                Toast.makeText(this, "Export failed", Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void importBackup() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        try {
            startActivityForResult(intent, REQ_IMPORT_BACKUP);
        } catch (Throwable t) {
            Toast.makeText(this, "No file picker available", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();

        if (requestCode == REQ_PICK_WALLPAPER) {
            saveWallpaperFromUri(uri);
        } else if (requestCode == REQ_PICK_BANNER && pendingBannerPkg != null) {
            saveCustomBannerFromUri(pendingBannerPkg, uri);
            pendingBannerPkg = null;
        } else if (requestCode == REQ_EXPORT_BACKUP) {
            try (OutputStream os = getContentResolver().openOutputStream(uri)) {
                os.write(prefs.exportJson().getBytes(StandardCharsets.UTF_8));
                Toast.makeText(this, "Backup exported!", Toast.LENGTH_SHORT).show();
            } catch (Throwable t) {
                Toast.makeText(this, "Could not export backup", Toast.LENGTH_SHORT).show();
            }
        } else if (requestCode == REQ_IMPORT_BACKUP) {
            try (InputStream is = getContentResolver().openInputStream(uri);
                 BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = br.readLine()) != null) sb.append(line);
                prefs.importJson(sb.toString());
                applyWallpaperState();
                updateClockWeatherWifi();
                reloadAll();
                Toast.makeText(this, "Backup restored!", Toast.LENGTH_SHORT).show();
            } catch (Throwable t) {
                Toast.makeText(this, "Invalid backup file", Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void saveWallpaperFromUri(Uri uri) {
        try {
            Bitmap bmp = decodeSampledUri(uri, 1280, 720);
            if (bmp == null) {
                Toast.makeText(this, "Could not read image", Toast.LENGTH_SHORT).show();
                return;
            }
            try (FileOutputStream fos = new FileOutputStream(getWallpaperFile())) {
                bmp.compress(Bitmap.CompressFormat.JPEG, 88, fos);
            }
            backgroundView.setWallpaperBitmap(bmp, true);
            prefs.setThemeId(Prefs.THEME_CUSTOM_PHOTO);
            backgroundView.setTheme(Prefs.THEME_CUSTOM_PHOTO);
            Toast.makeText(this, "Wallpaper updated", Toast.LENGTH_SHORT).show();
        } catch (Throwable t) {
            Toast.makeText(this, "Failed to save wallpaper", Toast.LENGTH_SHORT).show();
        }
    }

    private void saveCustomBannerFromUri(String pkg, Uri uri) {
        try {
            Bitmap bmp = decodeSampledUri(uri, 480, 270);
            if (bmp == null) {
                Toast.makeText(this, "Could not read image", Toast.LENGTH_SHORT).show();
                return;
            }
            try (FileOutputStream fos = new FileOutputStream(getCustomBannerFile(pkg))) {
                bmp.compress(Bitmap.CompressFormat.JPEG, 90, fos);
            }
            reloadAll();
            Toast.makeText(this, "Custom banner saved", Toast.LENGTH_SHORT).show();
        } catch (Throwable t) {
            Toast.makeText(this, "Failed to save banner", Toast.LENGTH_SHORT).show();
        }
    }

    private Bitmap decodeSampledUri(Uri uri, int reqW, int reqH) {
        try {
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inJustDecodeBounds = true;
            try (InputStream is1 = getContentResolver().openInputStream(uri)) {
                BitmapFactory.decodeStream(is1, null, opts);
            }
            opts.inSampleSize = computeSampleSize(opts.outWidth, opts.outHeight, reqW, reqH);
            opts.inJustDecodeBounds = false;
            opts.inPreferredConfig = Bitmap.Config.RGB_565;
            try (InputStream is2 = getContentResolver().openInputStream(uri)) {
                return BitmapFactory.decodeStream(is2, null, opts);
            }
        } catch (Throwable t) {
            return null;
        }
    }

    private Bitmap decodeSampledFile(File file, int reqW, int reqH) {
        try {
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(file.getAbsolutePath(), opts);
            opts.inSampleSize = computeSampleSize(opts.outWidth, opts.outHeight, reqW, reqH);
            opts.inJustDecodeBounds = false;
            opts.inPreferredConfig = Bitmap.Config.RGB_565;
            return BitmapFactory.decodeFile(file.getAbsolutePath(), opts);
        } catch (Throwable t) {
            return null;
        }
    }

    private static int computeSampleSize(int width, int height, int reqW, int reqH) {
        int inSampleSize = 1;
        if (height > reqH || width > reqW) {
            int halfH = height / 2;
            int halfW = width / 2;
            while ((halfH / inSampleSize) >= reqH && (halfW / inSampleSize) >= reqW) {
                inSampleSize *= 2;
            }
        }
        return inSampleSize;
    }

    private void updateClockWeatherWifi() {
        clockView.setVisibility(prefs.isShowClock() ? View.VISIBLE : View.GONE);
        if (prefs.isShowClock()) {
            Date now = new Date();
            clockView.setText(prefs.isShowDate() ? dateTimeFmt.format(now) : timeFmt.format(now));
        }

        String cachedW = prefs.getWeatherText();
        if (prefs.isWeatherEnabled() && !cachedW.isEmpty()) {
            weatherView.setText(cachedW + "  \u00B7");
            weatherView.setVisibility(View.VISIBLE);
        } else {
            weatherView.setVisibility(View.GONE);
        }

        boolean connected = false;
        try {
            ConnectivityManager cm = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm != null) {
                Network n = cm.getActiveNetwork();
                if (n != null) {
                    NetworkCapabilities nc = cm.getNetworkCapabilities(n);
                    connected = nc != null && (
                            nc.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
                                    || nc.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
                    );
                }
            }
        } catch (Throwable ignored) {}
        wifiIcon.setAlpha(connected ? 1f : 0.35f);
    }

    private void maybeRefreshWeather() {
        if (!prefs.isWeatherEnabled()) return;
        if (prefs.getWeatherCity().isEmpty()) return;
        long age = System.currentTimeMillis() - prefs.getWeatherTimestamp();
        if (age < WEATHER_TTL_MS && !prefs.getWeatherText().isEmpty()) return;
        WeatherHelper.fetchWeather(prefs.getWeatherLat(), prefs.getWeatherLon(), new WeatherHelper.WeatherCallback() {
            @Override
            public void onResult(String formatted) {
                prefs.setWeatherCache(formatted, System.currentTimeMillis());
                updateClockWeatherWifi();
            }

            @Override
            public void onError() {}
        });
    }

    private void reloadAll() {
        loadApps();
        loadInputs();
        rebuildUi();
    }

    private void loadApps() {
        allApps.clear();
        PackageManager pm = getPackageManager();
        Map<String, ResolveInfo> found = new HashMap<>();

        Intent leanbackIntent = new Intent(Intent.ACTION_MAIN);
        leanbackIntent.addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER);
        for (ResolveInfo ri : pm.queryIntentActivities(leanbackIntent, 0)) {
            if (ri.activityInfo == null) continue;
            String pkg = ri.activityInfo.packageName;
            if (getPackageName().equals(pkg)) continue;
            found.put(pkg, ri);
        }

        if (prefs.isShowMobileApps()) {
            Intent mobileIntent = new Intent(Intent.ACTION_MAIN);
            mobileIntent.addCategory(Intent.CATEGORY_LAUNCHER);
            for (ResolveInfo ri : pm.queryIntentActivities(mobileIntent, 0)) {
                if (ri.activityInfo == null) continue;
                String pkg = ri.activityInfo.packageName;
                if (getPackageName().equals(pkg) || found.containsKey(pkg)) continue;
                if ("com.google.android.tvlauncher".equals(pkg)) continue;
                found.put(pkg, ri);
            }
        }

        Set<String> hidden = prefs.getHidden();
        if (!prefs.isHiddenDefaultsApplied()) {
            for (String pkg : prefs.getDefaultHiddenPackages()) {
                if (found.containsKey(pkg)) hidden.add(pkg);
            }
            prefs.setHidden(hidden);
            prefs.markHiddenDefaultsApplied();
        }

        Map<String, String> customNames = prefs.getCustomAppNames();
        List<String> order = prefs.getOrder();
        List<String> pinned;

        if (!prefs.isDockInitialized()) {
            pinned = new ArrayList<>();
            for (String candidate : prefs.getDefaultDockCandidates()) {
                if (found.containsKey(candidate) && pinned.size() < Prefs.MAX_DOCK) {
                    pinned.add(candidate);
                }
            }
            if (pinned.isEmpty()) {
                for (String pkg : found.keySet()) {
                    if (hidden.contains(pkg)) continue;
                    pinned.add(pkg);
                    if (pinned.size() >= Math.min(5, found.size())) break;
                }
            }
            prefs.setPinned(pinned);
        } else {
            pinned = new ArrayList<>(prefs.getPinned());
        }

        for (ResolveInfo ri : found.values()) {
            String pkg = ri.activityInfo.packageName;
            ComponentName cn = new ComponentName(pkg, ri.activityInfo.name);
            CharSequence labelCs = ri.loadLabel(pm);
            String defaultLabel = labelCs != null ? labelCs.toString() : pkg;
            String label = customNames.containsKey(pkg) ? customNames.get(pkg) : defaultLabel;

            Drawable banner = null;
            File customBanner = getCustomBannerFile(pkg);
            if (customBanner.exists() && customBanner.length() > 0) {
                Bitmap b = decodeSampledFile(customBanner, 480, 270);
                if (b != null) banner = new BitmapDrawable(getResources(), b);
            }
            if (banner == null) {
                try {
                    banner = ri.activityInfo.loadBanner(pm);
                    if (banner == null) banner = pm.getApplicationBanner(pkg);
                } catch (Throwable ignored) {}
            }

            Drawable icon = null;
            try {
                icon = ri.loadIcon(pm);
            } catch (Throwable ignored) {}

            int accent = ColorUtils.extractAccent(banner != null ? banner : icon, 0xFF2B4A82);
            String subtitle = pinned.contains(pkg)
                    ? "Hold OK to reorder, rename or unpin"
                    : "Hold OK to pin, rename or hide";

            AppEntry entry = new AppEntry(
                    AppEntry.TYPE_APP,
                    label,
                    subtitle,
                    pkg,
                    cn,
                    null,
                    banner,
                    icon,
                    accent,
                    0
            );
            entry.isPinned = pinned.contains(pkg);
            entry.isHidden = hidden.contains(pkg);
            allApps.add(entry);
        }

        Map<String, Integer> orderIdx = new HashMap<>();
        for (int i = 0; i < order.size(); i++) orderIdx.put(order.get(i), i);
        Collections.sort(allApps, (a, b) -> {
            Integer ia = orderIdx.get(a.packageName);
            Integer ib = orderIdx.get(b.packageName);
            if (ia != null && ib != null) return ia.compareTo(ib);
            if (ia != null) return -1;
            if (ib != null) return 1;
            return a.label.compareToIgnoreCase(b.label);
        });
    }

    private void loadInputs() {
        inputEntries.clear();
        Set<String> hiddenInputs = prefs.getHiddenInputs();
        Map<String, String> customInputNames = prefs.getCustomInputNames();

        PackageManager pm = getPackageManager();
        ComponentName tvCenter = null;
        try {
            Intent launch = pm.getLaunchIntentForPackage("com.mediatek.wwtv.tvcenter");
            if (launch != null) tvCenter = launch.getComponent();
        } catch (Throwable ignored) {}

        String liveKey = "input:live_tv";
        if (!hiddenInputs.contains(liveKey)) {
            String liveLabel = customInputNames.containsKey(liveKey) ? customInputNames.get(liveKey) : "Live TV";
            inputEntries.add(new AppEntry(
                    AppEntry.TYPE_INPUT,
                    liveLabel,
                    "Open tuner & channels \u00B7 Hold OK to rename or hide",
                    "com.mediatek.wwtv.tvcenter",
                    tvCenter,
                    null,
                    null,
                    null,
                    0xFF2B6CB0,
                    R.drawable.ic_tv
            ));
        }

        try {
            TvInputManager tim = (TvInputManager) getSystemService(Context.TV_INPUT_SERVICE);
            if (tim != null) {
                List<TvInputInfo> list = tim.getTvInputList();
                List<AppEntry> hwInputs = new ArrayList<>();
                for (TvInputInfo info : list) {
                    if (info == null || info.isHidden(this)) continue;
                    int type = info.getType();
                    if (type == TvInputInfo.TYPE_HDMI || type == TvInputInfo.TYPE_COMPOSITE || type == TvInputInfo.TYPE_COMPONENT) {
                        String key = "input:" + info.getId();
                        if (hiddenInputs.contains(key)) continue;
                        CharSequence labelCs = info.loadCustomLabel(this);
                        if (labelCs == null || labelCs.length() == 0) labelCs = info.loadLabel(this);
                        String defaultLabel = labelCs != null ? labelCs.toString() : "Input";
                        String label = customInputNames.containsKey(key) ? customInputNames.get(key) : defaultLabel;
                        hwInputs.add(new AppEntry(
                                AppEntry.TYPE_INPUT,
                                label,
                                "Switch to " + label + " \u00B7 Hold OK to rename or hide",
                                null,
                                null,
                                info.getId(),
                                null,
                                null,
                                type == TvInputInfo.TYPE_HDMI ? 0xFF0F766E : 0xFF475569,
                                R.drawable.ic_hdmi
                        ));
                    }
                }
                Collections.sort(hwInputs, (a, b) -> a.label.compareToIgnoreCase(b.label));
                inputEntries.addAll(hwInputs);
            }
        } catch (Throwable ignored) {}

        inputEntries.add(new AppEntry(
                AppEntry.TYPE_SYSTEM,
                "TV Settings",
                "Open Android TV system settings",
                "com.android.tv.settings",
                null,
                null,
                null,
                null,
                0xFF374151,
                R.drawable.ic_settings
        ));
    }

    private void rebuildUi() {
        dockContainer.removeAllViews();
        gridContainer.removeAllViews();
        inputsRow.removeAllViews();

        List<String> pinnedOrder = prefs.getPinned();
        List<AppEntry> dockApps = new ArrayList<>();
        List<AppEntry> gridApps = new ArrayList<>();

        Map<String, AppEntry> byPkg = new HashMap<>();
        for (AppEntry e : allApps) byPkg.put(e.packageName, e);
        Set<String> inDock = new HashSet<>();
        for (String pkg : pinnedOrder) {
            AppEntry e = byPkg.get(pkg);
            if (e != null && !e.isHidden && dockApps.size() < Prefs.MAX_DOCK) {
                dockApps.add(e);
                inDock.add(pkg);
            }
        }
        for (AppEntry e : allApps) {
            if (e.isHidden || inDock.contains(e.packageName)) continue;
            gridApps.add(e);
        }

        int labelMode = prefs.getLabelMode();
        int cardStyle = prefs.getCardStyle();
        boolean brandGlow = prefs.isBrandGlowEnabled();
        boolean parallax = prefs.isParallaxEnabled();
        int usableWidth = screenWidthPx - dp(96);

        View firstCard = null;
        View restoreFocus = null;

        // === BUILD DOCK ===
        if (dockApps.isEmpty()) {
            dockOuterWrapper.setVisibility(View.GONE);
        } else {
            dockOuterWrapper.setVisibility(View.VISIBLE);
            int dockCount = Math.max(dockApps.size(), 1);
            int dockGap = dp(20);
            int dockInner = usableWidth - dp(44);
            int maxDockCardW = dp(190);
            int dockCardW = Math.min(maxDockCardW, (dockInner - dockGap * (dockCount - 1)) / Math.max(dockCount, 5));
            int dockCardH = (int) (dockCardW * 0.5625f);

            for (int i = 0; i < dockApps.size(); i++) {
                AppEntry entry = dockApps.get(i);
                AppCardView card = new AppCardView(this, entry, dockCardW, dockCardH, dp(16),
                        labelMode, cardStyle, brandGlow, parallax, true, this);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );
                if (i < dockApps.size() - 1) lp.rightMargin = dockGap;
                card.setLayoutParams(lp);
                dockContainer.addView(card);
                if (firstCard == null) firstCard = card;
                if (entry.getKey().equals(lastFocusedKey)) restoreFocus = card;
            }
        }

        // === BUILD GRID ===
        int cols = prefs.getGridColumns();
        int gridGap = dp(18);
        int gridCardW = (usableWidth - gridGap * (cols - 1)) / cols;
        int gridCardH = (int) (gridCardW * 0.5625f);

        LinearLayout currentRow = null;
        for (int i = 0; i < gridApps.size(); i++) {
            if (i % cols == 0) {
                currentRow = new LinearLayout(this);
                currentRow.setOrientation(LinearLayout.HORIZONTAL);
                currentRow.setClipChildren(false);
                currentRow.setClipToPadding(false);
                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );
                rlp.bottomMargin = dp(14);
                currentRow.setLayoutParams(rlp);
                gridContainer.addView(currentRow);
            }
            AppEntry entry = gridApps.get(i);
            AppCardView card = new AppCardView(this, entry, gridCardW, gridCardH, dp(15),
                    labelMode, cardStyle, brandGlow, parallax, false, this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
            );
            if ((i % cols) < cols - 1) lp.rightMargin = gridGap;
            card.setLayoutParams(lp);
            currentRow.addView(card);
            if (firstCard == null) firstCard = card;
            if (entry.getKey().equals(lastFocusedKey)) restoreFocus = card;
        }

        // === BUILD INPUTS ROW ===
        if (!prefs.isShowInputs() || inputEntries.isEmpty()) {
            inputsSection.setVisibility(View.GONE);
        } else {
            inputsSection.setVisibility(View.VISIBLE);
            int inputGap = dp(18);
            int inputCount = Math.max(inputEntries.size(), 5);
            int inputW = (usableWidth - inputGap * (inputCount - 1)) / inputCount;
            int inputH = dp(82);
            for (int i = 0; i < inputEntries.size(); i++) {
                AppEntry entry = inputEntries.get(i);
                AppCardView card = new AppCardView(this, entry, inputW, inputH, dp(14),
                        Prefs.LABEL_NEVER, Prefs.CARD_ORIGINAL, brandGlow, parallax, false, this);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );
                if (i < inputEntries.size() - 1) lp.rightMargin = inputGap;
                card.setLayoutParams(lp);
                inputsRow.addView(card);
                if (entry.getKey().equals(lastFocusedKey)) restoreFocus = card;
            }
        }

        View target = restoreFocus != null ? restoreFocus : firstCard;
        if (target != null) target.post(target::requestFocus);
    }

    @Override
    public void onFocusGained(AppCardView card, AppEntry entry) {
        lastFocusedKey = entry.getKey();
        String badge;
        if (entry.type == AppEntry.TYPE_INPUT) {
            badge = "INPUT";
        } else if (entry.type == AppEntry.TYPE_SYSTEM) {
            badge = "SYSTEM";
        } else {
            badge = entry.isPinned ? "DOCK" : "APP";
        }
        updateShelf(entry.label, badge, entry.subtitle);
        backgroundView.setAccentColor(entry.accentColor);

        Rect r = new Rect(0, -dp(24), card.getWidth(), card.getHeight() + dp(40));
        card.requestRectangleOnScreen(r, false);
    }

    private void updateShelf(String title, String badge, String subtitle) {
        shelfBadge.setText(badge);
        if (!title.equals(shelfTitle.getText().toString())) {
            shelfTitle.animate().alpha(0.35f).setDuration(80).withEndAction(() -> {
                shelfTitle.setText(title);
                shelfSubtitle.setText(subtitle);
                shelfTitle.animate().alpha(1f).setDuration(170).start();
            }).start();
        } else {
            shelfSubtitle.setText(subtitle);
        }
    }

    @Override
    public void onClick(AppEntry entry) {
        try {
            if (entry.type == AppEntry.TYPE_SYSTEM) {
                startActivity(new Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                return;
            }
            if (entry.type == AppEntry.TYPE_INPUT) {
                if (entry.inputId != null) {
                    Uri uri = TvContract.buildChannelUriForPassthroughInput(entry.inputId);
                    startActivity(new Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                } else if (entry.componentName != null) {
                    Intent i = new Intent(Intent.ACTION_MAIN);
                    i.setComponent(entry.componentName);
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(i);
                }
                return;
            }
            if (entry.componentName != null) {
                Intent i = new Intent(Intent.ACTION_MAIN);
                i.setComponent(entry.componentName);
                i.addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
                startActivity(i);
            }
        } catch (Throwable t) {
            try {
                Intent fallback = getPackageManager().getLaunchIntentForPackage(entry.packageName);
                if (fallback != null) {
                    startActivity(fallback);
                    return;
                }
            } catch (Throwable ignored) {}
            Toast.makeText(this, "Could not open " + entry.label, Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onLongClick(AppEntry entry) {
        if (entry.type == AppEntry.TYPE_INPUT) {
            String key = entry.inputId != null ? ("input:" + entry.inputId) : "input:live_tv";
            List<QuickActionDialog.Item> items = new ArrayList<>();
            items.add(new QuickActionDialog.Item("Open " + entry.label, "", () -> onClick(entry)));
            items.add(new QuickActionDialog.Item("Rename Input", "", () ->
                    TextInputDialog.show(this, "Rename Input", "e.g. PS5, Set-Top Box", entry.label, name -> {
                        prefs.setCustomInputName(key, name);
                        reloadAll();
                    })));
            if (prefs.getCustomInputNames().containsKey(key)) {
                items.add(new QuickActionDialog.Item("Reset Input Name", "", () -> {
                    prefs.setCustomInputName(key, "");
                    reloadAll();
                }));
            }
            items.add(new QuickActionDialog.Item("Hide Input", "", () -> runGuarded(() -> {
                Set<String> h = prefs.getHiddenInputs();
                h.add(key);
                prefs.setHiddenInputs(h);
                reloadAll();
            }), true));
            items.add(new QuickActionDialog.Item("Cancel", "", null));
            QuickActionDialog.show(this, entry.label, "Input Options", items);
            return;
        }
        if (entry.type != AppEntry.TYPE_APP) {
            onClick(entry);
            return;
        }

        List<QuickActionDialog.Item> items = new ArrayList<>();
        if (entry.isPinned) {
            items.add(new QuickActionDialog.Item("Unpin from Dock", "", () -> {
                List<String> p = new ArrayList<>(prefs.getPinned());
                p.remove(entry.packageName);
                prefs.setPinned(p);
                reloadAll();
            }));
            items.add(new QuickActionDialog.Item("Move Left in Dock", "\u2190", () -> movePinned(entry.packageName, -1)));
            items.add(new QuickActionDialog.Item("Move Right in Dock", "\u2192", () -> movePinned(entry.packageName, 1)));
        } else {
            if (prefs.getPinned().size() < Prefs.MAX_DOCK) {
                items.add(new QuickActionDialog.Item("Pin to Dock", "Top Row", () -> {
                    List<String> p = new ArrayList<>(prefs.getPinned());
                    if (!p.contains(entry.packageName)) p.add(entry.packageName);
                    prefs.setPinned(p);
                    reloadAll();
                }));
            }
            items.add(new QuickActionDialog.Item("Move Left", "\u2190", () -> moveOrder(entry.packageName, -1)));
            items.add(new QuickActionDialog.Item("Move Right", "\u2192", () -> moveOrder(entry.packageName, 1)));
        }

        items.add(new QuickActionDialog.Item("Rename App", "", () ->
                TextInputDialog.show(this, "Rename App", "Custom label", entry.label, name -> {
                    prefs.setCustomAppName(entry.packageName, name);
                    reloadAll();
                })));
        items.add(new QuickActionDialog.Item("Set Custom Banner...", "", () -> {
            pendingBannerPkg = entry.packageName;
            launchPhotoPicker(REQ_PICK_BANNER);
        }));
        if (getCustomBannerFile(entry.packageName).exists() || prefs.getCustomAppNames().containsKey(entry.packageName)) {
            items.add(new QuickActionDialog.Item("Reset Name & Banner", "", () -> {
                prefs.setCustomAppName(entry.packageName, "");
                File bf = getCustomBannerFile(entry.packageName);
                if (bf.exists()) bf.delete();
                reloadAll();
            }));
        }

        items.add(new QuickActionDialog.Item("Hide from Home Screen", "", () -> runGuarded(() -> {
            Set<String> h = prefs.getHidden();
            h.add(entry.packageName);
            prefs.setHidden(h);
            List<String> p = new ArrayList<>(prefs.getPinned());
            if (p.remove(entry.packageName)) prefs.setPinned(p);
            reloadAll();
        }), true));

        items.add(new QuickActionDialog.Item("App Info", "System", () -> {
            Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:" + entry.packageName));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        }));

        items.add(new QuickActionDialog.Item("Cancel", "", null));
        QuickActionDialog.show(this, entry.label, "Quick Actions", items);
    }

    private void runGuarded(Runnable action) {
        if (!prefs.hasPin()) {
            action.run();
            return;
        }
        PinDialog.show(this, "Enter PIN", "Protected by 4-digit PIN", pin -> {
            if (prefs.verifyPin(pin)) {
                action.run();
            } else {
                Toast.makeText(this, "Incorrect PIN", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void openControlCenterGuarded() {
        runGuarded(this::showControlCenter);
    }

    private void movePinned(String pkg, int delta) {
        List<String> p = new ArrayList<>(prefs.getPinned());
        int idx = p.indexOf(pkg);
        int target = idx + delta;
        if (idx < 0 || target < 0 || target >= p.size()) return;
        Collections.swap(p, idx, target);
        prefs.setPinned(p);
        reloadAll();
    }

    private void moveOrder(String pkg, int delta) {
        List<String> order = new ArrayList<>();
        for (AppEntry e : allApps) order.add(e.packageName);
        int idx = order.indexOf(pkg);
        int target = idx + delta;
        if (idx < 0 || target < 0 || target >= order.size()) return;
        Collections.swap(order, idx, target);
        prefs.setOrder(order);
        reloadAll();
    }

    private void showControlCenter() {
        List<QuickActionDialog.Item> items = new ArrayList<>();
        items.add(new QuickActionDialog.Item("Wallpaper & Theme", Prefs.THEME_NAMES[prefs.getThemeId()], this::showThemePicker));
        items.add(new QuickActionDialog.Item("Card Style", Prefs.CARD_STYLE_NAMES[prefs.getCardStyle()], () -> {
            prefs.setCardStyle((prefs.getCardStyle() + 1) % Prefs.CARD_STYLE_NAMES.length);
            rebuildUi();
            showControlCenter();
        }));
        items.add(new QuickActionDialog.Item("Brand Glow Aura", prefs.isBrandGlowEnabled() ? "ON" : "OFF", () -> {
            prefs.setBrandGlowEnabled(!prefs.isBrandGlowEnabled());
            rebuildUi();
            showControlCenter();
        }));
        items.add(new QuickActionDialog.Item("3D Parallax Tilt & Glint", prefs.isParallaxEnabled() ? "ON" : "OFF", () -> {
            prefs.setParallaxEnabled(!prefs.isParallaxEnabled());
            rebuildUi();
            showControlCenter();
        }));
        items.add(new QuickActionDialog.Item("Grid Columns", String.valueOf(prefs.getGridColumns()), () -> {
            int next = prefs.getGridColumns() >= 6 ? 4 : prefs.getGridColumns() + 1;
            prefs.setGridColumns(next);
            rebuildUi();
            showControlCenter();
        }));
        items.add(new QuickActionDialog.Item("App Labels", Prefs.LABEL_MODE_NAMES[Math.min(prefs.getLabelMode(), Prefs.LABEL_MODE_NAMES.length - 1)], () -> {
            prefs.setLabelMode((prefs.getLabelMode() + 1) % Prefs.LABEL_MODE_NAMES.length);
            rebuildUi();
            showControlCenter();
        }));
        items.add(new QuickActionDialog.Item("Idle Screensaver", prefs.getIdleMinutes() == 0 ? "OFF" : (prefs.getIdleMinutes() + " min"), () -> {
            int cur = prefs.getIdleMinutes();
            int next = nextIn(Prefs.IDLE_OPTIONS, cur);
            prefs.setIdleMinutes(next);
            showControlCenter();
        }));
        items.add(new QuickActionDialog.Item("Sleep Timer", sleepMinutesSelected == 0 ? "OFF" : (sleepMinutesSelected + " min"), this::showSleepTimerPicker));
        items.add(new QuickActionDialog.Item("Live Weather (Open-Meteo)", prefs.isWeatherEnabled() ? (prefs.getWeatherCity().isEmpty() ? "Set City" : prefs.getWeatherCity()) : "OFF", this::showWeatherMenu));
        items.add(new QuickActionDialog.Item("Show Clock", prefs.isShowClock() ? "ON" : "OFF", () -> {
            prefs.setShowClock(!prefs.isShowClock());
            updateClockWeatherWifi();
            showControlCenter();
        }));
        items.add(new QuickActionDialog.Item("Show Date in Clock Pill", prefs.isShowDate() ? "ON" : "OFF", () -> {
            prefs.setShowDate(!prefs.isShowDate());
            updateClockWeatherWifi();
            showControlCenter();
        }));
        items.add(new QuickActionDialog.Item("Show Inputs & Live TV Row", prefs.isShowInputs() ? "ON" : "OFF", () -> {
            prefs.setShowInputs(!prefs.isShowInputs());
            rebuildUi();
            showControlCenter();
        }));
        items.add(new QuickActionDialog.Item("Show Mobile / Sideloaded Apps", prefs.isShowMobileApps() ? "ON" : "OFF", () -> {
            prefs.setShowMobileApps(!prefs.isShowMobileApps());
            reloadAll();
            showControlCenter();
        }));

        int hiddenCount = prefs.getHidden().size();
        if (hiddenCount > 0) {
            items.add(new QuickActionDialog.Item("Manage Hidden Apps", hiddenCount + " hidden", this::showHiddenAppsPicker));
        }
        int hiddenInCount = prefs.getHiddenInputs().size();
        if (hiddenInCount > 0) {
            items.add(new QuickActionDialog.Item("Restore Hidden Inputs", hiddenInCount + " hidden", () -> {
                prefs.setHiddenInputs(new HashSet<>());
                reloadAll();
            }));
        }

        items.add(new QuickActionDialog.Item("Clear Background Memory", "RAM Boost", this::clearBackgroundMemory));
        items.add(new QuickActionDialog.Item("Start Screensaver Now", "", () -> showIdleOverlay(null)));
        items.add(new QuickActionDialog.Item("PIN Lock", prefs.hasPin() ? "Enabled" : "OFF", this::showPinMenu));
        items.add(new QuickActionDialog.Item("Backup / Restore Layout", "JSON", this::showBackupMenu));
        items.add(new QuickActionDialog.Item("Check for Updates", "v" + APP_VERSION, this::showUpdateMenu));
        items.add(new QuickActionDialog.Item("TV Settings", "System", () ->
                startActivity(new Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))));
        items.add(new QuickActionDialog.Item("Wi-Fi & Network", "", () ->
                startActivity(new Intent(Settings.ACTION_WIFI_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))));
        items.add(new QuickActionDialog.Item("Accessibility", "", () ->
                startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))));
        items.add(new QuickActionDialog.Item("Reset Layout to Defaults", "", () -> {
            prefs.resetLayout();
            reloadAll();
        }, true));
        items.add(new QuickActionDialog.Item("Close", "", null));

        QuickActionDialog.show(this, "Control Center", "MyTvlauncher v" + APP_VERSION + " \u00B7 All features free", items);
    }

    private void showThemePicker() {
        List<QuickActionDialog.Item> items = new ArrayList<>();
        int current = prefs.getThemeId();
        boolean hasPhoto = getWallpaperFile().exists() && getWallpaperFile().length() > 0;
        List<File> slideList = scanSlideshowFiles();

        items.add(new QuickActionDialog.Item("Pick Photo / Google Photos...", hasPhoto ? "Replace" : "Choose", () -> launchPhotoPicker(REQ_PICK_WALLPAPER)));
        if (hasPhoto) {
            items.add(new QuickActionDialog.Item("Use Saved Custom Photo", current == Prefs.THEME_CUSTOM_PHOTO ? "Active" : "", () -> {
                prefs.setThemeId(Prefs.THEME_CUSTOM_PHOTO);
                applyWallpaperState();
            }));
            items.add(new QuickActionDialog.Item("Clear Custom Photo", "", () -> {
                File f = getWallpaperFile();
                if (f.exists()) f.delete();
                prefs.setThemeId(Prefs.THEME_DYNAMIC);
                applyWallpaperState();
            }, true));
        }

        items.add(new QuickActionDialog.Item(
                "Wallpaper Slideshow",
                slideList.isEmpty() ? "No photos yet" : (slideList.size() + " photos" + (current == Prefs.THEME_SLIDESHOW ? " \u00B7 Active" : "")),
                () -> {
                    if (slideList.isEmpty()) {
                        Toast.makeText(this, "Add images to /sdcard/Pictures/wallpapers/", Toast.LENGTH_LONG).show();
                    } else {
                        prefs.setThemeId(Prefs.THEME_SLIDESHOW);
                        applyWallpaperState();
                    }
                }
        ));
        items.add(new QuickActionDialog.Item(
                "Slideshow Interval",
                prefs.getSlideshowMinutes() == 0 ? "OFF" : (prefs.getSlideshowMinutes() + " min"),
                () -> {
                    prefs.setSlideshowMinutes(nextIn(Prefs.SLIDESHOW_OPTIONS, prefs.getSlideshowMinutes()));
                    applyWallpaperState();
                    showThemePicker();
                }
        ));
        items.add(new QuickActionDialog.Item("Wallpaper Dimming", Prefs.DIM_NAMES[prefs.getWallpaperDim()], () -> {
            int next = (prefs.getWallpaperDim() + 1) % Prefs.DIM_NAMES.length;
            prefs.setWallpaperDim(next);
            backgroundView.setWallpaperDim(next);
            showThemePicker();
        }));
        items.add(new QuickActionDialog.Item("Google Photos Screensaver (Ambient)", "System", () -> {
            try {
                startActivity(new Intent(Settings.ACTION_DREAM_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            } catch (Throwable t) {
                startActivity(new Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            }
        }));

        for (int i = 0; i < Prefs.THEME_CUSTOM_PHOTO; i++) {
            final int id = i;
            items.add(new QuickActionDialog.Item(Prefs.THEME_NAMES[i], id == current ? "Active" : "", () -> {
                prefs.setThemeId(id);
                applyWallpaperState();
            }));
        }
        QuickActionDialog.show(this, "Wallpaper & Theme", "Instant preview \u00B7 100% free", items);
    }

    private void showWeatherMenu() {
        List<QuickActionDialog.Item> items = new ArrayList<>();
        items.add(new QuickActionDialog.Item("Enable Live Weather", prefs.isWeatherEnabled() ? "ON" : "OFF", () -> {
            prefs.setWeatherEnabled(!prefs.isWeatherEnabled());
            updateClockWeatherWifi();
            if (prefs.isWeatherEnabled()) maybeRefreshWeather();
            showWeatherMenu();
        }));
        items.add(new QuickActionDialog.Item("Set City", prefs.getWeatherCity().isEmpty() ? "Not set" : prefs.getWeatherCity(), () ->
                TextInputDialog.show(this, "Weather City", "e.g. Mumbai, London", prefs.getWeatherCity(), city -> {
                    if (city.isEmpty()) return;
                    Toast.makeText(this, "Looking up " + city + "...", Toast.LENGTH_SHORT).show();
                    WeatherHelper.lookupCity(city, new WeatherHelper.GeoCallback() {
                        @Override
                        public void onFound(String displayName, double lat, double lon) {
                            prefs.setWeatherLocation(displayName, lat, lon);
                            prefs.setWeatherEnabled(true);
                            prefs.setWeatherCache("", 0L);
                            maybeRefreshWeather();
                            Toast.makeText(MainActivity.this, "City set: " + displayName, Toast.LENGTH_SHORT).show();
                        }

                        @Override
                        public void onError(String message) {
                            Toast.makeText(MainActivity.this, message, Toast.LENGTH_SHORT).show();
                        }
                    });
                })));
        items.add(new QuickActionDialog.Item("Refresh Now", "", () -> {
            prefs.setWeatherCache("", 0L);
            maybeRefreshWeather();
        }));
        QuickActionDialog.show(this, "Live Weather", "Powered by free Open-Meteo (opt-in)", items);
    }

    private void showSleepTimerPicker() {
        int[] opts = {0, 15, 30, 60, 90};
        List<QuickActionDialog.Item> items = new ArrayList<>();
        for (int m : opts) {
            items.add(new QuickActionDialog.Item(
                    m == 0 ? "Off" : (m + " minutes"),
                    sleepMinutesSelected == m ? "Active" : "",
                    () -> {
                        sleepMinutesSelected = m;
                        sleepDeadlineMs = m == 0 ? 0L : (SystemClock.elapsedRealtime() + m * 60_000L);
                        Toast.makeText(this, m == 0 ? "Sleep timer off" : ("Sleep timer set: " + m + " min"), Toast.LENGTH_SHORT).show();
                    }
            ));
        }
        QuickActionDialog.show(this, "Sleep Timer", "Dims screen when timer ends", items);
    }

    private void showPinMenu() {
        List<QuickActionDialog.Item> items = new ArrayList<>();
        items.add(new QuickActionDialog.Item(prefs.hasPin() ? "Change 4-Digit PIN" : "Set 4-Digit PIN", "", () ->
                PinDialog.show(this, "New 4-Digit PIN", "Locks Control Center & hiding", pin -> {
                    prefs.setPin(pin);
                    Toast.makeText(this, "PIN saved", Toast.LENGTH_SHORT).show();
                })));
        if (prefs.hasPin()) {
            items.add(new QuickActionDialog.Item("Remove PIN", "", () -> {
                prefs.setPin("");
                Toast.makeText(this, "PIN removed", Toast.LENGTH_SHORT).show();
            }, true));
        }
        QuickActionDialog.show(this, "PIN Lock", "Optional parental lock", items);
    }

    private void showBackupMenu() {
        List<QuickActionDialog.Item> items = new ArrayList<>();
        items.add(new QuickActionDialog.Item("Export Layout Backup (JSON)", "", this::exportBackup));
        items.add(new QuickActionDialog.Item("Restore Layout Backup (JSON)", "", this::importBackup));
        QuickActionDialog.show(this, "Backup & Restore", "Save or transfer your setup", items);
    }

    private void showUpdateMenu() {
        List<QuickActionDialog.Item> items = new ArrayList<>();
        String repo = prefs.getGithubRepo();
        items.add(new QuickActionDialog.Item("Set GitHub Repo", repo.isEmpty() ? "e.g. user/MyTvlauncher" : repo, () ->
                TextInputDialog.show(this, "GitHub Repository", "owner/MyTvlauncher", repo, val -> {
                    prefs.setGithubRepo(val);
                    showUpdateMenu();
                })));
        items.add(new QuickActionDialog.Item("Check Latest Release", "v" + APP_VERSION, () -> {
            String targetRepo = prefs.getGithubRepo();
            if (targetRepo.isEmpty()) {
                Toast.makeText(this, "Set your GitHub repo first", Toast.LENGTH_SHORT).show();
                return;
            }
            UpdateChecker.check(targetRepo, APP_VERSION, (available, tag, msg) ->
                    Toast.makeText(MainActivity.this, msg, Toast.LENGTH_LONG).show());
        }));
        QuickActionDialog.show(this, "Check for Updates", "Opt-in GitHub release check", items);
    }

    private void clearBackgroundMemory() {
        try {
            ActivityManager am = (ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);
            int cleared = 0;
            if (am != null) {
                for (AppEntry e : allApps) {
                    if (e.packageName == null || getPackageName().equals(e.packageName)) continue;
                    try {
                        am.killBackgroundProcesses(e.packageName);
                        cleared++;
                    } catch (Throwable ignored) {}
                }
            }
            System.gc();
            Toast.makeText(this, "Cleared background memory (" + cleared + " apps trimmed)", Toast.LENGTH_SHORT).show();
        } catch (Throwable t) {
            Toast.makeText(this, "Memory cleanup unavailable", Toast.LENGTH_SHORT).show();
        }
    }

    private void showHiddenAppsPicker() {
        List<QuickActionDialog.Item> items = new ArrayList<>();
        for (AppEntry e : allApps) {
            if (!e.isHidden) continue;
            items.add(new QuickActionDialog.Item("Restore " + e.label, "Hidden", () -> {
                Set<String> h = prefs.getHidden();
                h.remove(e.packageName);
                prefs.setHidden(h);
                reloadAll();
            }));
        }
        items.add(new QuickActionDialog.Item("Restore All Hidden Apps", "", () -> {
            prefs.setHidden(new HashSet<>());
            reloadAll();
        }));
        QuickActionDialog.show(this, "Hidden Apps", "Select an app to show again", items);
    }

    private static int nextIn(int[] options, int current) {
        for (int i = 0; i < options.length; i++) {
            if (options[i] == current) return options[(i + 1) % options.length];
        }
        return options[0];
    }

    private TextView makeSectionHeader(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(0xC2FFFFFF);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        lp.leftMargin = dp(4);
        lp.bottomMargin = dp(10);
        tv.setLayoutParams(lp);
        return tv;
    }

    private GradientDrawable makeGlassPill(boolean focused) {
        GradientDrawable d = new GradientDrawable();
        d.setCornerRadius(dp(999));
        if (focused) {
            d.setColor(0xF5FFFFFF);
            d.setStroke(dp(1), 0xFFFFFFFF);
        } else {
            d.setColor(0x28FFFFFF);
            d.setStroke(dp(1), 0x38FFFFFF);
        }
        return d;
    }

    private int dp(float v) {
        return (int) TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()
        );
    }
}
