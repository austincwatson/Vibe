package com.vibe.tide;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/** Every installed app, in the same pill list as home, beside a serif title. */
public class AllAppsActivity extends Activity {

    private PillList list;
    private TextView title, count;
    private FrameLayout content;
    private Ui.Drift drift;
    private boolean shown;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);

        FrameLayout screen = new FrameLayout(this);
        drift = Ui.backdrop(screen);
        content = new FrameLayout(this);
        screen.addView(content, new FrameLayout.LayoutParams(-1, -1));

        content.addView(Ui.meta(this, "tide"), Ui.corner(this, Gravity.TOP | Gravity.START));

        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        title = Ui.serif(this, 104);
        title.setText("All Apps");
        count = Ui.serifItalic(this, 28);
        left.addView(title);
        left.addView(count, Ui.under(this, title.getTextSize(), 14, 4));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER_VERTICAL | Gravity.START);
        lp.leftMargin = Ui.dp(this, 60);
        content.addView(left, lp);

        list = new PillList(this);
        list.setVerticalFadingEdgeEnabled(true);
        list.setFadingEdgeLength(Ui.dp(this, 48));
        list.setPadding(0, Ui.dp(this, 24), 0, Ui.dp(this, 24));
        FrameLayout.LayoutParams rp = new FrameLayout.LayoutParams(Ui.dp(this, 340), -1, Gravity.END);
        rp.setMargins(0, Ui.dp(this, 56), Ui.dp(this, 64), Ui.dp(this, 32));
        content.addView(list, rp);
        setContentView(screen);

        Ui.rise(title, 0, 1f);
        count.setAlpha(0f);

        new Thread(() -> {
            final List<Apps.App> found = Apps.allApps(getApplicationContext());
            runOnUiThread(() -> show(found));
        }).start();
    }

    @Override
    protected void onResume() {
        super.onResume();
        Ui.restore(content);
        drift.start();
        if (shown) {
            Ui.rise(title, 0, 1f);
            Ui.rise(count, 100, 0.78f);
            list.enter();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        drift.stop();
    }

    @Override
    public void finish() {
        super.finish();
        overridePendingTransition(R.anim.tide_fade_in, R.anim.tide_fade_out);
    }

    private void show(List<Apps.App> found) {
        list.clear();
        for (final Apps.App a : found) list.add(a.label, false, () -> open(a));
        list.divider();
        final Apps.App fire = fireHome();
        list.add(fire.label, true, () -> open(fire));
        count.setText(found.size() == 1 ? "1 app installed" : found.size() + " apps installed");
        Ui.rise(count, 100, 0.78f);
        list.enter();
        shown = true;
        View first = list.first();
        if (first != null) first.requestFocus();
    }

    private Apps.App fireHome() {
        Intent i = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                .setPackage(Apps.AMAZON_HOME_PKG);
        return new Apps.App(Apps.AMAZON_HOME_PKG, "Fire TV Home", i);
    }

    private void open(final Apps.App a) {
        if (Apps.AMAZON_HOME_PKG.equals(a.pkg)) HomeWatcher.pause(this);
        Ui.launchAway(this, content, () -> {
            if (Apps.launch(this, a.launch)) return true;
            Apps.toast(this, "Couldn't open " + a.label);
            return false;
        });
    }
}
