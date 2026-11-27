package com.vibe.tide;

import android.accessibilityservice.AccessibilityService;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.SystemClock;
import android.view.accessibility.AccessibilityEvent;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Fire TV won't let you pick a different home app, so this watches for the stock
 * home screen coming up (Home button, boot, leaving an app) and opens Tide instead.
 * It only listens to the stock launcher's package and reads no screen content.
 */
public class HomeWatcher extends AccessibilityService {

    private static final long PAUSE_MS = 2 * 60 * 1000;
    private static volatile long pausedUntil;

    private final Set<String> homeActivities = new HashSet<>();
    private long lastRedirect;

    /** Lets the stock home screen stay up for a couple of minutes (opened from All apps). */
    static void pause(Context ctx) {
        allowFor(PAUSE_MS);
    }

    /**
     * Fire TV opens its Settings page by passing through the stock home screen, so
     * opening Settings holds the redirect off just long enough for that hop.
     */
    static void allowFor(long ms) {
        pausedUntil = Math.max(pausedUntil, SystemClock.elapsedRealtime() + ms);
    }

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        // Learn the stock launcher's real home activity names on this device.
        Intent home = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
        List<ResolveInfo> found = getPackageManager().queryIntentActivities(home, 0);
        if (found != null) {
            for (ResolveInfo ri : found) {
                if (ri.activityInfo != null && Apps.AMAZON_HOME_PKG.equals(ri.activityInfo.packageName)) {
                    homeActivities.add(ri.activityInfo.name);
                }
            }
        }
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent e) {
        if (e.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return;
        if (e.getPackageName() == null || e.getClassName() == null) return;
        if (!Apps.AMAZON_HOME_PKG.contentEquals(e.getPackageName())) return;

        String cls = e.getClassName().toString();
        boolean isHome = homeActivities.contains(cls) || cls.contains("HomeActivity");
        if (!isHome) return; // leave other stock screens (guides, profiles, dialogs) alone

        long now = SystemClock.elapsedRealtime();
        if (now < pausedUntil || now - lastRedirect < 400) return;
        lastRedirect = now;

        Intent tide = new Intent(this, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION);
        startActivity(tide);
    }

    @Override
    public void onInterrupt() {}
}
