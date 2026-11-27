package com.vibe.tide;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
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
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {

    // Resolved apps survive activity recreation so returning home is instant.
    private static Apps.App[] cache;

    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final DecelerateInterpolator ease = new DecelerateInterpolator(2f);

    private TextView clock, date, caption, hint;
    private FrameLayout[] pinTiles;
    private View firstTile;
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
        if (cache != null) applyApps(cache);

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
        View f = getCurrentFocus();
        if (f == null) firstTile.requestFocus();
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
        // Pressing Home while already home puts focus back on the first tile.
        if (firstTile != null) firstTile.requestFocus();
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
                startActivity(new Intent(this, AllAppsActivity.class));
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
                if (!isDestroyed()) applyApps(found);
            });
        });
    }

    private void applyApps(Apps.App[] found) {
        for (int i = 0; i < pinTiles.length; i++) {
            final Apps.App a = found[i];
            final Apps.Pin pin = Apps.PINS[i];
            FrameLayout tile = pinTiles[i];
            tile.removeAllViews();
            if (a != null && a.banner != null) {
                tile.addView(image(a.banner, true), matchParent());
            } else if (a != null && a.icon != null) {
                FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(dp(44), dp(44), Gravity.CENTER);
                tile.addView(image(a.icon, false), lp);
            } else {
                tile.addView(label(pin.name, a == null), matchParent());
            }
            tile.setOnClickListener(v -> {
                if (a == null) Apps.openStore(this, pin);
                else if (!Apps.launch(this, a.launch)) Apps.toast(this, "Couldn't open " + pin.name);
            });
            if (tile.isFocused()) {
                caption.setText(pin.name);
                tile.getChildAt(0).setAlpha(1f);
            }
        }
    }

    // ---------------------------------------------------------------- ui

    private View buildUi() {
        FrameLayout root = new FrameLayout(this);
        root.setClipChildren(false);

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.VERTICAL);
        clock = text(68, "sans-serif-light", 1f);
        clock.setLetterSpacing(-0.01f);
        date = text(17, "sans-serif", 0.82f);
        date.setPadding(dp(3), 0, 0, 0);
        top.addView(clock);
        top.addView(date);
        FrameLayout.LayoutParams tlp = new FrameLayout.LayoutParams(wrap(), wrap(), Gravity.TOP | Gravity.START);
        tlp.setMargins(dp(52), dp(34), 0, 0);
        root.addView(top, tlp);

        LinearLayout bottom = new LinearLayout(this);
        bottom.setOrientation(LinearLayout.VERTICAL);
        bottom.setClipChildren(false);
        caption = text(19, "sans-serif-medium", 0.95f);
        caption.setLetterSpacing(0.02f);
        caption.setPadding(dp(2), 0, 0, dp(14));
        bottom.addView(caption);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setClipChildren(false);
        row.setClipToPadding(false);

        int w = dp(184), h = dp(104), gap = dp(22);
        pinTiles = new FrameLayout[Apps.PINS.length];
        for (int i = 0; i < Apps.PINS.length; i++) {
            pinTiles[i] = tile(Apps.PINS[i].name);
            pinTiles[i].addView(label(Apps.PINS[i].name, false), matchParent());
            row.addView(pinTiles[i], rowParams(w, h, gap));
        }

        FrameLayout settings = tile("Settings");
        settings.addView(glyph(R.drawable.ic_settings), centered(dp(34)));
        settings.setOnClickListener(v -> Apps.openSettings(this));
        row.addView(settings, rowParams(h, h, gap));

        FrameLayout all = tile("All apps");
        all.addView(glyph(R.drawable.ic_apps), centered(dp(32)));
        all.setOnClickListener(v -> startActivity(new Intent(this, AllAppsActivity.class)));
        row.addView(all, rowParams(h, h, 0));

        firstTile = pinTiles[0];
        bottom.addView(row);
        FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(wrap(), wrap(), Gravity.BOTTOM | Gravity.START);
        blp.setMargins(dp(52), 0, 0, dp(46));
        root.addView(bottom, blp);

        hint = text(13, "sans-serif", 0.62f);
        hint.setText("Press ☰ to make Tide open with the Home button");
        FrameLayout.LayoutParams hlp = new FrameLayout.LayoutParams(wrap(), wrap(), Gravity.TOP | Gravity.END);
        hlp.setMargins(0, dp(44), dp(52), 0);
        root.addView(hint, hlp);

        return root;
    }

    private FrameLayout tile(final String name) {
        final FrameLayout t = new FrameLayout(this);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(14));
        bg.setColor(0x2EFFFFFF);
        bg.setStroke(dp(1), 0x24FFFFFF);
        t.setBackground(bg);
        t.setClipToOutline(true);
        t.setFocusable(true);
        t.setClickable(true);

        final GradientDrawable ring = new GradientDrawable();
        ring.setCornerRadius(dp(14));
        ring.setColor(Color.TRANSPARENT);
        ring.setStroke(dp(3), Color.WHITE);

        t.setOnFocusChangeListener((v, has) -> {
            float s = has ? 1.09f : 1f;
            v.animate().scaleX(s).scaleY(s).translationZ(has ? dp(10) : 0)
                    .setDuration(130).setInterpolator(ease).start();
            t.setForeground(has ? ring : null);
            for (int i = 0; i < t.getChildCount(); i++) {
                t.getChildAt(i).animate().alpha(has ? 1f : 0.84f).setDuration(130).start();
            }
            if (has) caption.setText(name);
        });
        return t;
    }

    private ImageView image(Drawable d, boolean fill) {
        ImageView iv = new ImageView(this);
        iv.setImageDrawable(d);
        iv.setScaleType(fill ? ImageView.ScaleType.CENTER_CROP : ImageView.ScaleType.FIT_CENTER);
        iv.setAlpha(0.84f);
        return iv;
    }

    private ImageView glyph(int res) {
        ImageView iv = new ImageView(this);
        iv.setImageResource(res);
        iv.setAlpha(0.84f);
        return iv;
    }

    private TextView label(String s, boolean missing) {
        TextView tv = text(18, "sans-serif-medium", missing ? 0.5f : 0.84f);
        tv.setText(missing ? s + "\nGet it" : s);
        tv.setGravity(Gravity.CENTER);
        tv.setShadowLayer(0, 0, 0, 0);
        return tv;
    }

    private TextView text(float sp, String family, float alpha) {
        TextView tv = new TextView(this);
        tv.setTextSize(sp);
        tv.setTypeface(Typeface.create(family, Typeface.NORMAL));
        tv.setTextColor(Color.WHITE);
        tv.setAlpha(alpha);
        tv.setShadowLayer(dp(8), 0, dp(1), 0x66000000);
        tv.setIncludeFontPadding(false);
        return tv;
    }

    private void updateClock() {
        Locale loc = Locale.getDefault();
        boolean h24 = DateFormat.is24HourFormat(this);
        Date now = new Date();
        clock.setText(new SimpleDateFormat(h24 ? "H:mm" : "h:mm", loc).format(now));
        date.setText(new SimpleDateFormat("EEEE, MMMM d", loc).format(now));
    }

    private boolean homeButtonEnabled() {
        String on = Settings.Secure.getString(getContentResolver(),
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        return on != null && on.contains(getPackageName() + "/");
    }

    private LinearLayout.LayoutParams rowParams(int w, int h, int gapAfter) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(w, h);
        lp.setMargins(0, 0, gapAfter, 0);
        return lp;
    }

    private FrameLayout.LayoutParams centered(int size) {
        return new FrameLayout.LayoutParams(size, size, Gravity.CENTER);
    }

    private static FrameLayout.LayoutParams matchParent() {
        return new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
    }

    private static int wrap() { return ViewGroup.LayoutParams.WRAP_CONTENT; }

    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }
}
