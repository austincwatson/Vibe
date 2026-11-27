package com.vibe.tide;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.format.DateFormat;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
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

    private TextView clock, date, hint;
    private GlassTile[] pinTiles;
    private ImageView[] pinGlyphs;
    private TextView[] pinLabels;
    private Apps.App[] apps = new Apps.App[Apps.PINS.length];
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
        if (getCurrentFocus() == null) firstTile.requestFocus();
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
                if (!isDestroyed()) applyApps(found);
            });
        });
    }

    private void applyApps(Apps.App[] found) {
        apps = found;
        for (int i = 0; i < pinTiles.length; i++) {
            boolean missing = found[i] == null;
            pinLabels[i].setText(missing ? "Get " + Apps.PINS[i].name : Apps.PINS[i].name);
            pinGlyphs[i].setImageAlpha(missing ? 110 : 255);
        }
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
        root.setClipChildren(false);

        // Date over a large, light clock, like a lock screen.
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.VERTICAL);
        date = text(12, 600, 0.82f);
        date.setLetterSpacing(0.14f);
        clock = text(96, 200, 1f);
        clock.setLetterSpacing(-0.02f);
        top.addView(date);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(wrap(), wrap());
        clp.setMargins(dp(-5), dp(2), 0, 0);
        top.addView(clock, clp);
        FrameLayout.LayoutParams tlp = new FrameLayout.LayoutParams(wrap(), wrap(), Gravity.TOP | Gravity.START);
        tlp.setMargins(dp(64), dp(46), 0, 0);
        root.addView(top, tlp);

        hint = text(13, 400, 0.55f);
        hint.setText("Press ☰ to open Tide with the Home button");
        FrameLayout.LayoutParams hlp = new FrameLayout.LayoutParams(wrap(), wrap(), Gravity.TOP | Gravity.END);
        hlp.setMargins(0, dp(46), dp(64), 0);
        root.addView(hint, hlp);

        // One row: three app panels, then two round utility buttons.
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setClipChildren(false);
        row.setClipToPadding(false);

        int n = Apps.PINS.length;
        pinTiles = new GlassTile[n];
        pinGlyphs = new ImageView[n];
        pinLabels = new TextView[n];
        for (int i = 0; i < n; i++) {
            final int idx = i;
            pinTiles[i] = new GlassTile(this, dp(16), false);
            pinGlyphs[i] = glyph(Apps.PINS[i].glyph);
            pinTiles[i].addView(pinGlyphs[i], centered(dp(38)));
            pinLabels[i] = label(Apps.PINS[i].name);
            row.addView(unit(pinTiles[i], pinLabels[i], dp(188), dp(106), 0), unitParams(dp(26)));
            pinTiles[i].setOnClickListener(v -> openPin(idx));
        }

        GlassTile settings = new GlassTile(this, 0, true);
        settings.setFocusScale(1.12f);
        settings.addView(glyph(R.drawable.g_sliders), centered(dp(26)));
        settings.setOnClickListener(v -> Apps.openSettings(this));
        row.addView(unit(settings, label("Settings"), dp(72), dp(72), dp(17)), unitParams(dp(18)));
        ((LinearLayout.LayoutParams) row.getChildAt(n).getLayoutParams()).leftMargin = dp(10);

        GlassTile all = new GlassTile(this, 0, true);
        all.setFocusScale(1.12f);
        all.addView(glyph(R.drawable.g_grid), centered(dp(26)));
        all.setOnClickListener(v -> openAllApps());
        row.addView(unit(all, label("All Apps"), dp(72), dp(72), dp(17)), unitParams(0));

        firstTile = pinTiles[0];
        FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(wrap(), wrap(), Gravity.BOTTOM | Gravity.START);
        blp.setMargins(dp(64), 0, 0, dp(40));
        root.addView(row, blp);
        return root;
    }

    /** A tile with its caption underneath; the caption appears only when selected. */
    private View unit(final GlassTile tile, final TextView caption, int w, int h, int topPad) {
        LinearLayout u = new LinearLayout(this);
        u.setOrientation(LinearLayout.VERTICAL);
        u.setGravity(Gravity.CENTER_HORIZONTAL);
        u.setClipChildren(false);
        u.setPadding(0, topPad, 0, 0);
        tile.setFocusable(true);
        tile.setClickable(true);
        u.addView(tile, new LinearLayout.LayoutParams(w, h));
        int extra = dp(48);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(w + 2 * extra, wrap());
        lp.setMargins(-extra, dp(18), -extra, 0);
        u.addView(caption, lp);
        caption.setAlpha(0f);
        caption.setTranslationY(-dp(4));
        tile.setOnFocusChangeListener((v, has) -> {
            tile.setSelectedLook(has);
            caption.animate().alpha(has ? 1f : 0f).translationY(has ? 0 : -dp(4))
                    .setDuration(GlassTile.DURATION).setInterpolator(GlassTile.EASE).start();
        });
        return u;
    }

    private LinearLayout.LayoutParams unitParams(int gapAfter) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(wrap(), wrap());
        lp.setMargins(0, 0, gapAfter, 0);
        return lp;
    }

    private ImageView glyph(int res) {
        ImageView iv = new ImageView(this);
        iv.setImageResource(res);
        iv.setAlpha(0.82f);
        return iv;
    }

    private TextView label(String s) {
        TextView tv = text(15, 500, 1f);
        tv.setText(s);
        tv.setGravity(Gravity.CENTER_HORIZONTAL);
        tv.setSingleLine(true);
        return tv;
    }

    private TextView text(float sp, int weight, float alpha) {
        TextView tv = new TextView(this);
        tv.setTextSize(sp);
        tv.setTypeface(Font.inter(this, weight));
        tv.setTextColor(Color.WHITE);
        tv.setAlpha(alpha);
        tv.setShadowLayer(dp(10), 0, dp(1), 0x40000000);
        tv.setIncludeFontPadding(false);
        return tv;
    }

    private void updateClock() {
        Locale loc = Locale.getDefault();
        boolean h24 = DateFormat.is24HourFormat(this);
        Date now = new Date();
        clock.setText(new SimpleDateFormat(h24 ? "H:mm" : "h:mm", loc).format(now));
        date.setText(new SimpleDateFormat("EEEE, MMMM d", loc).format(now).toUpperCase(loc));
    }

    private boolean homeButtonEnabled() {
        String on = Settings.Secure.getString(getContentResolver(),
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        return on != null && on.contains(getPackageName() + "/");
    }

    private FrameLayout.LayoutParams centered(int size) {
        return new FrameLayout.LayoutParams(size, size, Gravity.CENTER);
    }

    private static int wrap() { return ViewGroup.LayoutParams.WRAP_CONTENT; }

    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }
}
