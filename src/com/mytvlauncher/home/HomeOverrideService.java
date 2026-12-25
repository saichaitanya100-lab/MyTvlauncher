package com.mytvlauncher.home;

import android.accessibilityservice.AccessibilityService;
import android.content.Intent;
import android.os.SystemClock;
import android.view.accessibility.AccessibilityEvent;

public class HomeOverrideService extends AccessibilityService {
    private static volatile long bypassUntilMs = 0L;
    private long lastRedirectMs = 0L;

    public static void bypassFor(long millis) {
        bypassUntilMs = SystemClock.elapsedRealtime() + millis;
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event == null || event.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            return;
        }
        CharSequence pkg = event.getPackageName();
        if (pkg == null || !"com.google.android.tvlauncher".contentEquals(pkg)) {
            return;
        }
        long now = SystemClock.elapsedRealtime();
        if (now < bypassUntilMs || (now - lastRedirectMs) < 350L) {
            return;
        }
        lastRedirectMs = now;
        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
                | Intent.FLAG_ACTIVITY_NO_ANIMATION);
        startActivity(intent);
    }

    @Override
    public void onInterrupt() {
        // No-op
    }
}
