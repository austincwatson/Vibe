package com.vibe.tide;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Finding, describing and launching installed apps. Kept small and dependency-free. */
final class Apps {

    private Apps() {}

    static final String AMAZON_HOME_PKG = "com.amazon.tv.launcher";

    /** One installed, launchable app. */
    static final class App {
        final String pkg;
        final String label;
        final Intent launch;
        final Drawable banner; // 16:9 TV banner, may be null
        final Drawable icon;   // square icon, may be null

        App(String pkg, String label, Intent launch, Drawable banner, Drawable icon) {
            this.pkg = pkg;
            this.label = label;
            this.launch = launch;
            this.banner = banner;
            this.icon = icon;
        }
    }

    /** A pinned home-screen slot: known package names first, then a label search. */
    static final class Pin {
        final String name;
        final String[] packages;
        final String[] labelKeywords;
        final String storeSearch;

        Pin(String name, String[] packages, String[] labelKeywords, String storeSearch) {
            this.name = name;
            this.packages = packages;
            this.labelKeywords = labelKeywords;
            this.storeSearch = storeSearch;
        }
    }

    static final Pin[] PINS = {
        new Pin("Apple TV",
                new String[] {"com.apple.atve.amazon.appletv", "com.apple.atve.androidtv.appletv"},
                new String[] {"apple tv"}, "Apple TV"),
        new Pin("TBN",
                new String[] {"com.tbn.tbnapp", "com.tbn.android", "tv.tbn.app", "org.tbn.tbnapp"},
                new String[] {"tbn", "trinity broadcasting"}, "TBN"),
        new Pin("Prime Video",
                new String[] {"com.amazon.firebat", "com.amazon.avod", "com.amazon.amazonvideo.livingroom"},
                new String[] {"prime video"}, "Prime Video"),
    };

    /** Resolves a pin to an installed app, or null if it isn't installed. */
    static App resolve(Context ctx, Pin pin, List<ResolveInfo> all) {
        PackageManager pm = ctx.getPackageManager();
        for (String pkg : pin.packages) {
            App app = fromPackage(pm, pkg);
            if (app != null) return app;
        }
        for (ResolveInfo ri : all) {
            String label = String.valueOf(ri.loadLabel(pm)).toLowerCase(Locale.ROOT);
            for (String kw : pin.labelKeywords) {
                if (label.contains(kw)) {
                    App app = fromPackage(pm, ri.activityInfo.packageName);
                    if (app != null) return app;
                }
            }
        }
        return null;
    }

    static App fromPackage(PackageManager pm, String pkg) {
        Intent launch = null;
        if (Build.VERSION.SDK_INT >= 21) launch = pm.getLeanbackLaunchIntentForPackage(pkg);
        if (launch == null) launch = pm.getLaunchIntentForPackage(pkg);
        if (launch == null) return null;
        try {
            CharSequence label = pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0));
            return new App(pkg, String.valueOf(label), launch, banner(pm, launch, pkg), icon(pm, pkg));
        } catch (PackageManager.NameNotFoundException e) {
            return null;
        }
    }

    private static Drawable banner(PackageManager pm, Intent launch, String pkg) {
        if (Build.VERSION.SDK_INT < 20) return null;
        try {
            Drawable d = launch.getComponent() != null ? pm.getActivityBanner(launch.getComponent()) : null;
            if (d == null) d = pm.getApplicationBanner(pkg);
            return d;
        } catch (Exception e) {
            return null;
        }
    }

    private static Drawable icon(PackageManager pm, String pkg) {
        try {
            return pm.getApplicationIcon(pkg);
        } catch (Exception e) {
            return null;
        }
    }

    /** Every launchable app (TV apps and phone-style apps), excluding Tide itself. */
    static List<ResolveInfo> launchables(Context ctx) {
        PackageManager pm = ctx.getPackageManager();
        List<ResolveInfo> out = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        seen.add(ctx.getPackageName());
        String[] cats = Build.VERSION.SDK_INT >= 21
                ? new String[] {Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER}
                : new String[] {Intent.CATEGORY_LAUNCHER};
        for (String cat : cats) {
            Intent i = new Intent(Intent.ACTION_MAIN).addCategory(cat);
            List<ResolveInfo> found = pm.queryIntentActivities(i, 0);
            if (found == null) continue;
            for (ResolveInfo ri : found) {
                ActivityInfo ai = ri.activityInfo;
                if (ai != null && seen.add(ai.packageName)) out.add(ri);
            }
        }
        return out;
    }

    /** All apps, sorted by name, for the All Apps screen. */
    static List<App> allApps(Context ctx) {
        PackageManager pm = ctx.getPackageManager();
        List<App> apps = new ArrayList<>();
        for (ResolveInfo ri : launchables(ctx)) {
            App a = fromPackage(pm, ri.activityInfo.packageName);
            if (a != null) apps.add(a);
        }
        Collections.sort(apps, (a, b) -> a.label.compareToIgnoreCase(b.label));
        return apps;
    }

    static boolean launch(Context ctx, Intent intent) {
        try {
            Intent i = new Intent(intent).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(i);
            return true;
        } catch (ActivityNotFoundException | SecurityException e) {
            return false;
        }
    }

    static void openSettings(Context ctx) {
        PackageManager pm = ctx.getPackageManager();
        Intent fire = pm.getLaunchIntentForPackage("com.amazon.tv.settings.v2");
        if (fire != null && launch(ctx, fire)) return;
        if (launch(ctx, new Intent(Settings.ACTION_SETTINGS))) return;
        toast(ctx, "Couldn't open Settings");
    }

    /** Pin isn't installed: jump to the Appstore search for it. */
    static void openStore(Context ctx, Pin pin) {
        Uri amzn = Uri.parse("amzn://apps/android?s=" + Uri.encode(pin.storeSearch));
        if (launch(ctx, new Intent(Intent.ACTION_VIEW, amzn))) return;
        toast(ctx, pin.name + " isn't installed");
    }

    static void toast(Context ctx, String msg) {
        Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show();
    }
}
