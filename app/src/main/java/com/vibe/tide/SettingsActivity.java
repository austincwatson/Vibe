package com.vibe.tide;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Tide's own Settings page. Fire TV's Settings normally live on the stock home screen,
 * which the Home helper would immediately send back to Tide, so the common screens open
 * directly from here and the full Fire TV page is one row further down.
 */
public class SettingsActivity extends Activity {

    private PillList list;
    private TextView title, sub;
    private FrameLayout content;
    private Ui.Drift drift;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);

        FrameLayout screen = new FrameLayout(this);
        drift = Ui.backdrop(screen);
        content = new FrameLayout(this);
        screen.addView(content, new FrameLayout.LayoutParams(-1, -1));

        content.addView(Ui.meta(this, Ui.HOUSE), Ui.corner(this, Gravity.TOP | Gravity.START));

        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        title = Ui.serif(this, 104);
        title.setText("Settings");
        sub = Ui.serifItalic(this, 28);
        sub.setText("for this Fire TV");
        left.addView(title);
        left.addView(sub, Ui.under(this, title.getTextSize(), 14, 4));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER_VERTICAL | Gravity.START);
        lp.leftMargin = Ui.dp(this, 60);
        lp.rightMargin = Ui.dp(this, 340 + 64 + 24);
        content.addView(left, lp);

        list = new PillList(this);
        for (final Apps.SettingsLink l : Apps.settingsLinks(this)) {
            list.add(l.name, false, () -> Ui.launchAway(this, content, () -> {
                // Start Fire TV's settings fresh so Back returns here, not to an older screen.
                Intent fresh = new Intent(l.intent).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK);
                if (Apps.launch(this, fresh)) return true;
                Apps.toast(this, "Couldn't open " + l.name);
                return false;
            }));
        }
        list.divider();
        list.add("All Fire TV settings", true,
                () -> Ui.launchAway(this, content, () -> Apps.openFireSettings(this)));
        FrameLayout.LayoutParams rp = new FrameLayout.LayoutParams(Ui.dp(this, 340), -1, Gravity.END);
        rp.setMargins(0, Ui.dp(this, 56), Ui.dp(this, 64), Ui.dp(this, 32));
        content.addView(list, rp);
        setContentView(screen);

        View first = list.first();
        if (first != null) first.requestFocus();
    }

    @Override
    protected void onResume() {
        super.onResume();
        Ui.restore(content);
        drift.start();
        Ui.rise(title, 0, 1f);
        Ui.rise(sub, 100, 0.78f);
        list.enter();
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
}
