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
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** Every installed app, as uniform glass tiles with names, so nothing is out of reach. */
public class AllAppsActivity extends Activity {

    private final List<Apps.App> apps = new ArrayList<>();
    private BaseAdapter adapter;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0x73000000);
        root.setPadding(dp(64), dp(46), dp(64), 0);
        root.setClipChildren(false);

        TextView overline = text(12, 600, 0.82f);
        overline.setLetterSpacing(0.14f);
        overline.setText("TIDE");
        root.addView(overline);
        TextView title = text(44, 200, 1f);
        title.setLetterSpacing(-0.01f);
        title.setText("All Apps");
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(-2, -2);
        tlp.setMargins(dp(-2), dp(6), 0, dp(26));
        root.addView(title, tlp);

        GridView grid = new GridView(this);
        grid.setNumColumns(4);
        grid.setHorizontalSpacing(dp(24));
        grid.setVerticalSpacing(dp(24));
        grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        grid.setSelector(new ColorDrawable(Color.TRANSPARENT));
        grid.setClipToPadding(false);
        grid.setClipChildren(false);
        grid.setPadding(dp(10), dp(10), dp(10), dp(48));
        grid.setVerticalScrollBarEnabled(false);
        grid.setVerticalFadingEdgeEnabled(true);
        grid.setFadingEdgeLength(dp(32));
        root.addView(grid, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);

        adapter = new BaseAdapter() {
            @Override public int getCount() { return apps.size(); }
            @Override public Object getItem(int p) { return apps.get(p); }
            @Override public long getItemId(int p) { return p; }
            @Override public View getView(int p, View convert, ViewGroup parent) {
                Cell c = convert instanceof Cell ? (Cell) convert : new Cell();
                c.name.setText(apps.get(p).label);
                return c;
            }
        };
        grid.setAdapter(adapter);
        grid.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            Cell last;
            @Override public void onItemSelected(AdapterView<?> a, View v, int p, long id) {
                if (last != null && last != v) last.tile.setSelectedLook(false);
                if (v instanceof Cell) {
                    last = (Cell) v;
                    last.tile.setSelectedLook(true);
                }
            }
            @Override public void onNothingSelected(AdapterView<?> a) {
                if (last != null) last.tile.setSelectedLook(false);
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

    private Apps.App fireHome() {
        Intent i = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                .setPackage(Apps.AMAZON_HOME_PKG);
        return new Apps.App(Apps.AMAZON_HOME_PKG, "Fire TV Home", i);
    }

    private void open(Apps.App a) {
        if (Apps.AMAZON_HOME_PKG.equals(a.pkg)) HomeWatcher.pause(this);
        if (!Apps.launch(this, a.launch)) Apps.toast(this, "Couldn't open " + a.label);
    }

    /** A grid cell: one glass tile with the app's name set in it. */
    private final class Cell extends FrameLayout {
        final GlassTile tile;
        final TextView name;

        Cell() {
            super(AllAppsActivity.this);
            setClipChildren(false);
            tile = new GlassTile(AllAppsActivity.this, dp(14), false);
            tile.setFocusScale(1.07f);
            name = text(16, 500, 0.82f);
            name.setGravity(Gravity.CENTER);
            name.setMaxLines(2);
            name.setEllipsize(TextUtils.TruncateAt.END);
            name.setPadding(dp(14), 0, dp(14), 0);
            name.setShadowLayer(0, 0, 0, 0);
            tile.addView(name, new FrameLayout.LayoutParams(-1, -1));
            addView(tile, new FrameLayout.LayoutParams(-1, dp(96)));
        }
    }

    private TextView text(float sp, int weight, float alpha) {
        TextView tv = new TextView(this);
        tv.setTextSize(sp);
        tv.setTypeface(Font.inter(this, weight));
        tv.setTextColor(Color.WHITE);
        tv.setAlpha(alpha);
        tv.setIncludeFontPadding(false);
        return tv;
    }

    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }
}
