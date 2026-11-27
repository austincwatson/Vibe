package com.vibe.tide;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** A plain grid of every installed app, so nothing is ever out of reach. */
public class AllAppsActivity extends Activity {

    private final DecelerateInterpolator ease = new DecelerateInterpolator(2f);
    private final List<Apps.App> apps = new ArrayList<>();
    private BaseAdapter adapter;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0x99000000);
        root.setPadding(dp(52), dp(36), dp(52), 0);
        root.setClipChildren(false);

        TextView title = new TextView(this);
        title.setText("All apps");
        title.setTextSize(28);
        title.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        title.setTextColor(Color.WHITE);
        title.setPadding(0, 0, 0, dp(18));
        root.addView(title);

        GridView grid = new GridView(this);
        grid.setNumColumns(5);
        grid.setHorizontalSpacing(dp(22));
        grid.setVerticalSpacing(dp(10));
        grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        grid.setSelector(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
        grid.setDrawSelectorOnTop(false);
        grid.setClipToPadding(false);
        grid.setClipChildren(false);
        grid.setPadding(dp(8), dp(10), dp(8), dp(40));
        grid.setVerticalScrollBarEnabled(false);
        root.addView(grid, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);

        adapter = new BaseAdapter() {
            @Override public int getCount() { return apps.size(); }
            @Override public Object getItem(int p) { return apps.get(p); }
            @Override public long getItemId(int p) { return p; }
            @Override public View getView(int p, View convert, ViewGroup parent) {
                return cell(apps.get(p), (Cell) convert);
            }
        };
        grid.setAdapter(adapter);
        grid.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            View last;
            @Override public void onItemSelected(android.widget.AdapterView<?> a, View v, int p, long id) {
                if (last != null && last != v) focus(last, false);
                focus(v, true);
                last = v;
            }
            @Override public void onNothingSelected(android.widget.AdapterView<?> a) {
                if (last != null) focus(last, false);
                last = null;
            }
        });
        grid.setOnItemClickListener((a, v, p, id) -> open(apps.get(p)));

        // Loading app banners takes a moment; do it off the main thread.
        new Thread(() -> {
            final List<Apps.App> found = Apps.allApps(getApplicationContext());
            runOnUiThread(() -> {
                apps.clear();
                apps.add(fireHome());
                apps.addAll(found);
                adapter.notifyDataSetChanged();
            });
        }).start();
    }

    private Apps.App fireHome() {
        Intent i = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                .setPackage(Apps.AMAZON_HOME_PKG);
        return new Apps.App(Apps.AMAZON_HOME_PKG, "Fire TV home", i, null, null);
    }

    private void open(Apps.App a) {
        if (Apps.AMAZON_HOME_PKG.equals(a.pkg)) HomeWatcher.pause(this);
        if (!Apps.launch(this, a.launch)) Apps.toast(this, "Couldn't open " + a.label);
    }

    private void focus(View v, boolean has) {
        if (!(v instanceof Cell)) return;
        Cell c = (Cell) v;
        float s = has ? 1.08f : 1f;
        c.card.animate().scaleX(s).scaleY(s).setDuration(130).setInterpolator(ease).start();
        c.card.setForeground(has ? c.ring : null);
        c.name.setAlpha(has ? 1f : 0.7f);
    }

    private Cell cell(Apps.App a, Cell c) {
        if (c == null) c = new Cell();
        c.card.removeAllViews();
        if (a.banner != null) {
            ImageView iv = new ImageView(this);
            iv.setImageDrawable(a.banner);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            c.card.addView(iv, new FrameLayout.LayoutParams(-1, -1));
        } else if (a.icon != null) {
            ImageView iv = new ImageView(this);
            iv.setImageDrawable(a.icon);
            c.card.addView(iv, new FrameLayout.LayoutParams(dp(40), dp(40), Gravity.CENTER));
        }
        c.name.setText(a.label);
        return c;
    }

    /** A grid cell: a rounded 16:9 card and a name under it. */
    private final class Cell extends LinearLayout {
        final FrameLayout card = new FrameLayout(AllAppsActivity.this);
        final TextView name = new TextView(AllAppsActivity.this);
        final GradientDrawable ring = new GradientDrawable();

        Cell() {
            super(AllAppsActivity.this);
            setOrientation(VERTICAL);
            setClipChildren(false);

            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(dp(12));
            bg.setColor(0x2EFFFFFF);
            card.setBackground(bg);
            card.setClipToOutline(true);
            ring.setCornerRadius(dp(12));
            ring.setColor(Color.TRANSPARENT);
            ring.setStroke(dp(3), Color.WHITE);
            addView(card, new LayoutParams(-1, dp(84)));

            name.setTextColor(Color.WHITE);
            name.setTextSize(14);
            name.setAlpha(0.7f);
            name.setSingleLine(true);
            name.setEllipsize(TextUtils.TruncateAt.END);
            name.setPadding(dp(2), dp(8), 0, dp(6));
            addView(name);
        }
    }

    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }
}
