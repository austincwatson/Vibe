package com.vibe.tide;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.format.DateFormat;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.Interpolator;
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * The Gallery home screen. The photo does the work: a serif clock in the sky, and one
 * line of spaced capitals along the bottom. A small dot glides under whatever is selected.
 */
public class MainActivity extends Activity {

    /** The one motion curve: quick start, long gentle settle. */
    static final Interpolator EASE = new PathInterpolator(0.2f, 0f, 0f, 1f);
    static final int DURATION = 320;
    static final float DIM = 0.5f;

    // Resolved apps survive activity recreation so returning home is instant.
    private static Apps.App[] cache;

    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Handler ui = new Handler(Looper.getMainLooper());

    private TextView clock, date, hint;
    private TextView[] items;
    private View dot;
    private Apps.App[] apps = new Apps.App[Apps.PINS.length];
    private boolean dotPlaced;
    private boolean dirty = true;
    private boolean resumed;

    private final BroadcastReceiver tick = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { updateClock(); }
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
        updateClock();
        IntentFilter tf = new IntentFilter(Intent.ACTION_TIME_TICK);
        tf.addAction(Intent.ACTION_TIME_CHANGED);
        tf.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        registerReceiver(tick, tf);
        if (dirty) refreshApps();
        hint.setVisibility(homeButtonEnabled() ? View.GONE : View.VISIBLE);
        if (getCurrentFocus() == null) items[0].requestFocus();
    }

    @Override
    protected void onPause() {
        super.onPause();
        resumed = false;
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
        // Pressing Home while already home returns to the first item.
        if (items != null) items[0].requestFocus();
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
        Apps.Pin pin = Apps.PINS[i];
        Apps.App a = apps[i];
        if (a == null) Apps.openStore(this, pin);
        else if (!Apps.launch(this, a.launch)) Apps.toast(this, "Couldn't open " + pin.name);
    }

    private void openAllApps() {
        startActivity(new Intent(this, AllAppsActivity.class));
    }

    // ---------------------------------------------------------------- ui

    private View buildUi() {
        FrameLayout root = new FrameLayout(this);

        // Date in spaced capitals over a large serif clock, centered in the sky.
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.VERTICAL);
        head.setGravity(Gravity.CENTER_HORIZONTAL);
        date = caps(this, 11, 0.32f);
        date.setAlpha(0.78f);
        clock = new TextView(this);
        clock.setTypeface(Font.serif(this));
        clock.setTextSize(150);
        clock.setLetterSpacing(-0.01f);
        clock.setTextColor(Color.WHITE);
        clock.setIncludeFontPadding(false);
        clock.setShadowLayer(dp(30), 0, dp(2), 0x2E000000);
        head.addView(date);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(wrap(), wrap());
        clp.topMargin = dp(10);
        head.addView(clock, clp);
        FrameLayout.LayoutParams hp = new FrameLayout.LayoutParams(wrap(), wrap(), Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        hp.topMargin = dp(72);
        root.addView(head, hp);

        hint = caps(this, 10, 0.28f);
        hint.setText("☰  Set as home");
        hint.setAlpha(0.45f);
        FrameLayout.LayoutParams hlp = new FrameLayout.LayoutParams(wrap(), wrap(), Gravity.TOP | Gravity.END);
        hlp.setMargins(0, dp(40), dp(48), 0);
        root.addView(hint, hlp);

        // The menu: one line of spaced capitals, with a dot that follows focus.
        FrameLayout navWrap = new FrameLayout(this);
        LinearLayout nav = new LinearLayout(this);
        nav.setOrientation(LinearLayout.HORIZONTAL);
        nav.setPadding(0, 0, 0, dp(18));

        String[] names = new String[Apps.PINS.length + 2];
        for (int i = 0; i < Apps.PINS.length; i++) names[i] = Apps.PINS[i].name;
        names[Apps.PINS.length] = "Settings";
        names[Apps.PINS.length + 1] = "All Apps";

        items = new TextView[names.length];
        for (int i = 0; i < names.length; i++) {
            final int idx = i;
            TextView t = caps(this, 13, 0.22f);
            t.setText(names[i]);
            t.setAlpha(DIM);
            t.setFocusable(true);
            t.setClickable(true);
            t.setPadding(0, dp(6), 0, dp(6));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(wrap(), wrap());
            lp.setMargins(i == 0 ? 0 : dp(27), 0, i == names.length - 1 ? 0 : dp(27), 0);
            nav.addView(t, lp);
            t.setOnFocusChangeListener((v, has) -> {
                v.animate().alpha(has ? 1f : DIM).setDuration(DURATION).setInterpolator(EASE).start();
                if (has) moveDot(v);
            });
            if (i < Apps.PINS.length) t.setOnClickListener(v -> openPin(idx));
            items[i] = t;
        }
        items[Apps.PINS.length].setOnClickListener(v -> Apps.openSettings(this));
        items[Apps.PINS.length + 1].setOnClickListener(v -> openAllApps());
        navWrap.addView(nav);

        dot = new View(this);
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(Color.WHITE);
        dot.setBackground(d);
        dot.setAlpha(0f);
        navWrap.addView(dot, new FrameLayout.LayoutParams(dp(4), dp(4), Gravity.BOTTOM | Gravity.START));

        FrameLayout.LayoutParams np = new FrameLayout.LayoutParams(wrap(), wrap(), Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        np.bottomMargin = dp(36);
        root.addView(navWrap, np);
        return root;
    }

    /** Glides the dot to sit centered under the selected item. */
    private void moveDot(final View item) {
        if (item.getWidth() == 0) {
            item.post(() -> { if (item.isFocused()) moveDot(item); });
            return;
        }
        float x = item.getLeft() + item.getWidth() / 2f - dot.getWidth() / 2f;
        if (!dotPlaced) {
            dotPlaced = true;
            dot.setTranslationX(x);
            dot.animate().alpha(1f).setDuration(DURATION).start();
        } else {
            dot.animate().translationX(x).alpha(1f).setDuration(DURATION).setInterpolator(EASE).start();
        }
    }

    /** Small spaced capitals in Inter Medium: Tide's label style. */
    static TextView caps(Context ctx, float sp, float tracking) {
        TextView tv = new TextView(ctx);
        tv.setTypeface(Font.sans(ctx));
        tv.setTextSize(sp);
        tv.setLetterSpacing(tracking);
        tv.setAllCaps(true);
        tv.setTextColor(Color.WHITE);
        tv.setIncludeFontPadding(false);
        tv.setSingleLine(true);
        float d = ctx.getResources().getDisplayMetrics().density;
        tv.setShadowLayer(12 * d, 0, d, 0x38000000);
        return tv;
    }

    private void updateClock() {
        Locale loc = Locale.getDefault();
        boolean h24 = DateFormat.is24HourFormat(this);
        Date now = new Date();
        clock.setText(new SimpleDateFormat(h24 ? "H:mm" : "h:mm", loc).format(now));
        date.setText(new SimpleDateFormat("EEEE", loc).format(now) + "  ·  "
                + new SimpleDateFormat("MMMM d", loc).format(now));
    }

    private boolean homeButtonEnabled() {
        String on = Settings.Secure.getString(getContentResolver(),
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        return on != null && on.contains(getPackageName() + "/");
    }

    private static int wrap() { return ViewGroup.LayoutParams.WRAP_CONTENT; }

    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }
}
