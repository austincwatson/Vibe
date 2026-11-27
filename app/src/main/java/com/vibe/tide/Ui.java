package com.vibe.tide;

import android.content.Context;
import android.graphics.Shader;
import android.graphics.drawable.BitmapDrawable;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.View;
import android.widget.ImageView;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;

/** Shared type styles and small layout helpers, so both screens stay in step. */
final class Ui {

    private Ui() {}

    /** Shown in the top-left corner of every screen. */
    static final String HOUSE = "Watson House";

    /** Instrument Serif keeps ~0.31em of empty descent under its numerals. */
    private static final float SERIF_DESCENT = 0.31f;

    static TextView serif(Context c, float sp) {
        TextView t = base(c, sp);
        t.setTypeface(Font.serif(c));
        t.setLetterSpacing(-0.02f);
        t.setPadding(0, 0, Math.round(t.getTextSize() * 0.08f), 0);
        return t;
    }

    static TextView serifItalic(Context c, float sp) {
        TextView t = base(c, sp);
        t.setTypeface(Font.serifItalic(c));
        // Italics lean past their advance width; give the last letter room.
        t.setPadding(0, 0, Math.round(t.getTextSize() * 0.2f), 0);
        return t;
    }

    /** Tiny lowercase corner text. */
    static TextView meta(Context c, String s) {
        TextView t = base(c, 11);
        t.setTypeface(Font.regular(c));
        t.setLetterSpacing(0.02f);
        t.setAlpha(0.6f);
        t.setText(s);
        return t;
    }

    static FrameLayout.LayoutParams corner(Context c, int gravity) {
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-2, -2, gravity);
        lp.setMargins(dp(c, 64), dp(c, 30), dp(c, 64), dp(c, 30));
        return lp;
    }

    /** Places a line a set gap below a serif headline's numerals, not its empty descent. */
    static LinearLayout.LayoutParams under(Context c, float serifSizePx, float gapDp, float leftDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.topMargin = -Math.round(serifSizePx * SERIF_DESCENT) + dp(c, gapDp);
        lp.leftMargin = dp(c, leftDp);
        return lp;
    }

    private static TextView base(Context c, float sp) {
        TextView t = new TextView(c);
        t.setTextSize(sp);
        t.setTextColor(PillList.CREAM);
        t.setIncludeFontPadding(false);
        t.setSingleLine(true);
        return t;
    }

    private static final String[] ORDINALS = {
        "first", "second", "third", "fourth", "fifth", "sixth", "seventh", "eighth", "ninth",
        "tenth", "eleventh", "twelfth", "thirteenth", "fourteenth", "fifteenth", "sixteenth",
        "seventeenth", "eighteenth", "nineteenth", "twentieth", "twenty-first", "twenty-second",
        "twenty-third", "twenty-fourth", "twenty-fifth", "twenty-sixth", "twenty-seventh",
        "twenty-eighth", "twenty-ninth", "thirtieth", "thirty-first",
    };

    /** "Friday, the twenty-seventh" in English; a plain long date in other languages. */
    static String longDate(Calendar now) {
        Locale loc = Locale.getDefault();
        String day = new SimpleDateFormat("EEEE", loc).format(now.getTime());
        if ("en".equals(loc.getLanguage())) {
            return day + ", the " + ORDINALS[now.get(Calendar.DAY_OF_MONTH) - 1];
        }
        return new SimpleDateFormat("EEEE d MMMM", loc).format(now.getTime());
    }

    // ------------------------------------------------------------ motion

    /** Fades a view up into place: the entrance for headlines. */
    static void rise(View v, long delayMs, float toAlpha) {
        float d = v.getResources().getDisplayMetrics().density;
        v.animate().cancel();
        v.setAlpha(0f);
        v.setTranslationY(18 * d);
        v.animate().alpha(toAlpha).translationY(0)
                .setStartDelay(delayMs).setDuration(950).setInterpolator(PillList.EASE).start();
    }

    /**
     * Gives a screen the shared backdrop: the gradient, drifting very slowly behind
     * everything, and the film grain fixed on top. The drift steps a fraction of a pixel
     * a few times a second, so it costs the TV almost nothing.
     */
    static Drift backdrop(FrameLayout root) {
        Context c = root.getContext();
        ImageView img = new ImageView(c);
        img.setImageResource(R.drawable.earth);
        img.setScaleType(ImageView.ScaleType.CENTER_CROP);
        img.setScaleX(1.08f);
        img.setScaleY(1.08f);
        root.addView(img, 0, new FrameLayout.LayoutParams(-1, -1));
        BitmapDrawable grain = (BitmapDrawable) c.getResources().getDrawable(R.drawable.grain, null);
        grain.setTileModeXY(Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
        root.setForeground(grain);
        return new Drift(img);
    }

    /** Moves the gradient along a slow 48-second figure, back and forth. */
    static final class Drift implements Runnable {
        private static final long PERIOD_MS = 48_000, STEP_MS = 125;
        private final View v;
        private final Handler h = new Handler(Looper.getMainLooper());
        private final long t0 = SystemClock.uptimeMillis();
        private boolean running;

        Drift(View v) { this.v = v; }

        void start() {
            float scale = android.provider.Settings.Global.getFloat(v.getContext().getContentResolver(),
                    android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f);
            if (scale == 0f) return; // the viewer turned animations off
            if (!running) { running = true; h.post(this); }
        }
        void stop() { running = false; h.removeCallbacks(this); }

        @Override public void run() {
            if (!running) return;
            double t = (SystemClock.uptimeMillis() - t0) % (2 * PERIOD_MS) / (double) PERIOD_MS;
            double k = t <= 1 ? t : 2 - t;                       // 0 to 1 and back
            double e = 0.5 - 0.5 * Math.cos(Math.PI * k);         // ease in and out
            float w = v.getWidth(), hgt = v.getHeight();
            v.setTranslationX((float) ((e - 0.5) * 0.032 * w));
            v.setTranslationY((float) ((e - 0.5) * 0.024 * hgt));
            h.postDelayed(this, STEP_MS);
        }
    }

    /**
     * Opens something with a flourish: the screen's content gently brightens, grows a
     * touch and fades, then the app crossfades in. If it can't open, the content returns.
     */
    static void launchAway(final android.app.Activity a, final View content, final java.util.concurrent.Callable<Boolean> open) {
        content.animate().cancel();
        content.animate().alpha(0f).scaleX(1.025f).scaleY(1.025f)
                .setDuration(380).setInterpolator(PillList.EASE).start();
        content.postDelayed(() -> {
            boolean ok;
            try { ok = open.call(); } catch (Exception e) { ok = false; }
            if (ok) {
                a.overridePendingTransition(R.anim.tide_fade_in, R.anim.tide_fade_out);
            } else {
                restore(content);
            }
        }, 200);
    }

    /** Puts content back after a launch (on return, or if the launch failed). */
    static void restore(View content) {
        content.animate().cancel();
        content.setAlpha(1f);
        content.setScaleX(1f);
        content.setScaleY(1f);
    }

    static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }
}
