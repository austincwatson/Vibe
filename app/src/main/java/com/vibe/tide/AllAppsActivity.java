package com.vibe.tide;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AbsListView;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.GridView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** Every installed app, set in the same spaced capitals as home, on a softened photo. */
public class AllAppsActivity extends Activity {

    private final List<Apps.App> apps = new ArrayList<>();
    private BaseAdapter adapter;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setPadding(0, dp(56), 0, 0);

        TextView title = new TextView(this);
        title.setTypeface(Font.serif(this));
        title.setTextSize(64);
        title.setTextColor(Color.WHITE);
        title.setIncludeFontPadding(false);
        title.setText("All Apps");
        root.addView(title);

        View rule = new View(this);
        rule.setBackgroundColor(0x4DFFFFFF);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(dp(28), Math.max(1, dp(0.5f)));
        rp.setMargins(0, dp(22), 0, dp(14));
        root.addView(rule, rp);

        GridView grid = new GridView(this);
        grid.setNumColumns(3);
        grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        grid.setSelector(new ColorDrawable(Color.TRANSPARENT));
        grid.setVerticalScrollBarEnabled(false);
        grid.setVerticalFadingEdgeEnabled(true);
        grid.setFadingEdgeLength(dp(40));
        grid.setPadding(0, dp(12), 0, dp(40));
        grid.setClipToPadding(false);
        root.addView(grid, new LinearLayout.LayoutParams(dp(720), 0, 1f));
        setContentView(root);

        adapter = new BaseAdapter() {
            @Override public int getCount() { return apps.size(); }
            @Override public Object getItem(int p) { return apps.get(p); }
            @Override public long getItemId(int p) { return p; }
            @Override public View getView(int p, View convert, ViewGroup parent) {
                TextView t = (TextView) convert;
                if (t == null) {
                    t = MainActivity.caps(AllAppsActivity.this, 13, 0.22f);
                    t.setGravity(Gravity.CENTER);
                    t.setEllipsize(TextUtils.TruncateAt.END);
                    t.setPadding(dp(8), 0, dp(8), 0);
                    t.setLayoutParams(new AbsListView.LayoutParams(-1, dp(46)));
                }
                t.setText(apps.get(p).label);
                t.setAlpha(p == grid.getSelectedItemPosition() && grid.hasFocus() ? 1f : MainActivity.DIM);
                return t;
            }
        };
        grid.setAdapter(adapter);
        grid.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            View last;
            @Override public void onItemSelected(AdapterView<?> a, View v, int p, long id) {
                if (last != null && last != v) fade(last, false);
                fade(v, true);
                last = v;
            }
            @Override public void onNothingSelected(AdapterView<?> a) {
                if (last != null) fade(last, false);
                last = null;
            }
        });
        grid.setOnItemClickListener((a, v, p, id) -> open(apps.get(p)));

        new Thread(() -> {
            final List<Apps.App> found = Apps.allApps(getApplicationContext());
            runOnUiThread(() -> {
                apps.clear();
                apps.addAll(found);
                apps.add(fireHome());
                adapter.notifyDataSetChanged();
            });
        }).start();
    }

    private void fade(View v, boolean on) {
        if (v == null) return;
        v.animate().alpha(on ? 1f : MainActivity.DIM)
                .setDuration(MainActivity.DURATION).setInterpolator(MainActivity.EASE).start();
    }

    private Apps.App fireHome() {
        Intent i = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                .setPackage(Apps.AMAZON_HOME_PKG);
        return new Apps.App(Apps.AMAZON_HOME_PKG, "Fire TV Home", i);
    }

    private void open(Apps.App a) {
        if (Apps.AMAZON_HOME_PKG.equals(a.pkg)) HomeWatcher.pause(this);
        if (!Apps.launch(this, a.launch)) Apps.toast(this, "Couldn't open " + a.label);
    }

    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }
}
