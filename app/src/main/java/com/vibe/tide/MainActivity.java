package com.vibe.tide;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ResolveInfo;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.format.DateFormat;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Home: a grainy earth-tone gradient, a large serif clock on the left, and the apps in
 * big legible type on the right with a cream pill behind the selected one.
 */
public class MainActivity extends Activity {

    // Resolved apps survive activity recreation so returning home is instant.
    private static Apps.App[] cache;

    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Handler ui = new Handler(Looper.getMainLooper());

    private ClockView clock;
    private TextView date, hint;
    private PillList list;
    private FrameLayout content;
    private Ui.Drift drift;
    private View firstRow;
    private Apps.App[] apps = new Apps.App[Apps.PINS.length];
    private boolean dirty = true;
    private boolean resumed;

    private final BroadcastReceiver tick = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { updateClock(true); }
    };

    private final BroadcastReceiver packages = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            dirty = true;
            if (resumed) refreshApps();
        }
    };

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(buildUi());
        if (cache != null) apps = cache;

        IntentFilter pf = new IntentFilter();
        pf.addAction(Intent.ACTION_PACKAGE_ADDED);
        pf.addAction(Intent.ACTION_PACKAGE_REMOVED);
        pf.addAction(Intent.ACTION_PACKAGE_CHANGED);
        pf.addDataScheme("package");
        registerReceiver(packages, pf);
    }

    @Override
    protected void onResume() {
        super.onResume();
        resumed = true;
        updateClock(false);
        Ui.restore(content);
        Ui.rise(clock, 0, 1f);
        Ui.rise(date, 120, 0.78f);
        list.enter();
        drift.start();
        IntentFilter tf = new IntentFilter(Intent.ACTION_TIME_TICK);
        tf.addAction(Intent.ACTION_TIME_CHANGED);
        tf.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        registerReceiver(tick, tf);
        if (dirty) refreshApps();
        hint.setVisibility(homeButtonEnabled() ? View.GONE : View.VISIBLE);
        if (getCurrentFocus() == null) firstRow.requestFocus();
    }

    @Override
    protected void onPause() {
        super.onPause();
        resumed = false;
        drift.stop();
        try { unregisterReceiver(tick); } catch (IllegalArgumentException ignored) {}
    }

    @Override
    protected void onDestroy() {
        try { unregisterReceiver(packages); } catch (IllegalArgumentException ignored) {}
        worker.shutdownNow();
        super.onDestroy();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        // Pressing Home while already home returns to the first app.
        if (firstRow != null) firstRow.requestFocus();
    }

    @Override
    public void onBackPressed() {
        // This is the home screen; there's nowhere to go back to.
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_MENU) {
            if (!homeButtonEnabled()) {
                Apps.launch(this, new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
            } else {
                openAllApps();
            }
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    // ---------------------------------------------------------------- apps

    private void refreshApps() {
        dirty = false;
        final Context app = getApplicationContext();
        worker.execute(() -> {
            List<ResolveInfo> all = Apps.launchables(app);
            final Apps.App[] found = new Apps.App[Apps.PINS.length];
            for (int i = 0; i < Apps.PINS.length; i++) found[i] = Apps.resolve(app, Apps.PINS[i], all);
            ui.post(() -> {
                cache = found;
                apps = found;
            });
        });
    }

    private void openPin(int i) {
        final Apps.Pin pin = Apps.PINS[i];
        final Apps.App a = apps[i];
        Ui.launchAway(this, content, () -> {
            if (a == null) return Apps.openStore(this, pin);
            if (Apps.launch(this, a.launch)) return true;
            Apps.toast(this, "Couldn't open " + pin.name);
            return false;
        });
    }

    private void openAllApps() {
        open(AllAppsActivity.class);
    }

    private void open(Class<? extends Activity> screen) {
        startActivity(new Intent(this, screen));
        overridePendingTransition(R.anim.tide_fade_in, R.anim.tide_fade_out);
    }

    // ---------------------------------------------------------------- ui

    private View buildUi() {
        // The backdrop drifts underneath; everything else lives in one content layer
        // so opening an app can fade it while the gradient stays put.
        FrameLayout screen = new FrameLayout(this);
        drift = Ui.backdrop(screen);
        content = new FrameLayout(this);
        screen.addView(content, new FrameLayout.LayoutParams(-1, -1));
        FrameLayout root = content;

        root.addView(Ui.meta(this, Ui.HOUSE), Ui.corner(this, Gravity.TOP | Gravity.START));
        hint = Ui.meta(this, "☰  set as home");
        root.addView(hint, Ui.corner(this, Gravity.TOP | Gravity.END));

        // Clock and date, left.
        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        clock = new ClockView(this, 232);
        date = Ui.serifItalic(this, 30);
        date.setAlpha(0.78f);
        left.addView(clock);
        left.addView(date, Ui.under(this, clock.textSizePx(), 14, 8));
        // The column spans everything left of the app list, so a wide time like 10:37
        // is never cut down to the width of the date line beneath it.
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER_VERTICAL | Gravity.START);
        lp.leftMargin = Ui.dp(this, 58);
        lp.rightMargin = Ui.dp(this, 300 + 64 + 24);
        root.addView(left, lp);

        // Apps, right.
        list = new PillList(this);
        for (int i = 0; i < Apps.PINS.length; i++) {
            final int idx = i;
            View row = list.add(Apps.PINS[i].name, false, () -> openPin(idx));
            if (i == 0) firstRow = row;
        }
        list.divider();
        list.add("Settings", true, () -> open(SettingsActivity.class));
        list.add("All Apps", true, this::openAllApps);
        FrameLayout.LayoutParams rp = new FrameLayout.LayoutParams(Ui.dp(this, 300), -1, Gravity.END);
        rp.setMargins(0, Ui.dp(this, 80), Ui.dp(this, 64), Ui.dp(this, 80));
        root.addView(list, rp);
        return screen;
    }

    private void updateClock(boolean animate) {
        Calendar now = Calendar.getInstance();
        boolean h24 = DateFormat.is24HourFormat(this);
        clock.setText(new SimpleDateFormat(h24 ? "H:mm" : "h:mm", Locale.getDefault()).format(now.getTime()), animate);
        date.setText(Ui.longDate(now));
    }

    private boolean homeButtonEnabled() {
        String on = Settings.Secure.getString(getContentResolver(),
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        return on != null && on.contains(getPackageName() + "/");
    }
}
