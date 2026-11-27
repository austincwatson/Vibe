package com.vibe.tide;

import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.Gravity;
import android.view.View;
import android.view.animation.Interpolator;
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * A vertical list of large, legible names. One cream pill slides behind the selected row,
 * and that row's text darkens as the pill arrives. Scrolls if it outgrows the screen.
 */
class PillList extends ScrollView {

    static final int CREAM = 0xFFEFE6D6;
    static final int INK = 0xFF2A2219;
    static final Interpolator EASE = new PathInterpolator(0.2f, 0f, 0f, 1f);
    static final int DURATION = 300;
    /** Spring-like settle for the pill, close to an iPhone sheet. */
    static final Interpolator SPRING = new PathInterpolator(0.32f, 0.72f, 0f, 1f);
    static final int GLIDE = 460;

    private final LinearLayout rows;
    private final Pill pill;
    private boolean placed;

    PillList(Context ctx) {
        super(ctx);
        setVerticalScrollBarEnabled(false);
        setOverScrollMode(OVER_SCROLL_NEVER);
        setClipToPadding(false);
        setFillViewport(true);

        FrameLayout content = new FrameLayout(ctx);
        pill = new Pill(ctx);
        content.addView(pill, new FrameLayout.LayoutParams(-1, -1));
        rows = new LinearLayout(ctx);
        rows.setOrientation(LinearLayout.VERTICAL);
        content.addView(rows, new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER_VERTICAL));
        addView(content, new LayoutParams(-1, -2));
    }

    /** Adds a row. Small rows are for secondary items like Settings. */
    View add(String name, boolean small, final Runnable onClick) {
        Context c = getContext();
        final LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setFocusable(true);
        row.setClickable(true);
        int v = dp(small ? 11 : 13);
        row.setPadding(dp(24), v, dp(24), v);

        final int rest = small ? 0x99EFE6D6 : 0xD1EFE6D6; // 60% and 82% cream
        final TextView label = new TextView(c);
        label.setTypeface(Font.regular(c));
        label.setTextSize(small ? 19 : 24);
        label.setLetterSpacing(-0.01f);
        label.setTextColor(rest);
        label.setIncludeFontPadding(false);
        label.setSingleLine(true);
        label.setEllipsize(android.text.TextUtils.TruncateAt.END);
        label.setText(name);
        row.addView(label, new LinearLayout.LayoutParams(0, -2, 1f));

        final TextView open = new TextView(c);
        open.setTypeface(Font.regular(c));
        open.setTextSize(15);
        open.setTextColor(0x8C2A2219);
        open.setIncludeFontPadding(false);
        open.setText("open ›");
        open.setAlpha(0f);
        row.addView(open, new LinearLayout.LayoutParams(-2, -2));

        row.setOnClickListener(x -> press(onClick));
        row.setOnFocusChangeListener((x, has) -> {
            if (has) slideTo(row);
            // Focus left the list (to search or the letter rail): fade the pill to a faint
            // marker so it doesn't sit behind the row's now-cream text.
            else post(() -> { if (!rows.hasFocus()) pill.animate().alpha(0.16f).setStartDelay(0).setDuration(DURATION).start(); });
            ValueAnimator a = ValueAnimator.ofObject(new ArgbEvaluator(),
                    label.getCurrentTextColor(), has ? INK : rest);
            a.setDuration(DURATION);
            a.setInterpolator(EASE);
            a.addUpdateListener(u -> label.setTextColor((Integer) u.getAnimatedValue()));
            a.start();
            open.animate().alpha(has ? 1f : 0f).setDuration(DURATION).setInterpolator(EASE).start();
        });
        rows.addView(row, new LinearLayout.LayoutParams(-1, -2));
        return row;
    }

    /** The pill gives a small squeeze, then the action runs. */
    private void press(final Runnable then) {
        pill.setPivotX(pill.getWidth() / 2f);
        pill.setPivotY(pill.centerY());
        pill.animate().scaleX(0.965f).scaleY(0.965f).setDuration(110).setInterpolator(EASE)
                .withEndAction(() -> {
                    pill.animate().scaleX(1f).scaleY(1f).setDuration(220).setInterpolator(SPRING).start();
                    then.run();
                }).start();
    }

    /** Rows drift in from the right one after another; the pill fades in last. */
    void enter() {
        float d = getResources().getDisplayMetrics().density;
        int n = 0;
        for (int i = 0; i < rows.getChildCount(); i++) {
            View r = rows.getChildAt(i);
            r.animate().cancel();
            r.setAlpha(0f);
            r.setTranslationX(18 * d);
            r.animate().alpha(1f).translationX(0).setStartDelay(200 + 60L * n)
                    .setDuration(750).setInterpolator(EASE).start();
            if (r.isFocusable()) n++;
        }
        pill.animate().cancel();
        pill.setAlpha(0f);
        pill.animate().alpha(1f).setStartDelay(420).setDuration(500).setInterpolator(EASE).start();
    }

    void divider() {
        View d = new View(getContext());
        d.setBackgroundColor(0x2EEFE6D6);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, Math.max(1, dp(0.75f)));
        lp.setMargins(dp(24), dp(10), dp(24), dp(10));
        rows.addView(d, lp);
    }

    View first() {
        for (int i = 0; i < rows.getChildCount(); i++) {
            if (rows.getChildAt(i).isFocusable()) return rows.getChildAt(i);
        }
        return null;
    }

    /** Lists that can be long start at the top instead of centring short results. */
    void alignTop() {
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) rows.getLayoutParams();
        lp.gravity = Gravity.TOP;
        rows.setLayoutParams(lp);
    }

    /** Scrolls so a row sits near the top, without moving focus (used by the letter rail). */
    void reveal(View row) {
        int y = ((View) row.getParent()).getTop() + row.getTop() - dp(24);
        smoothScrollTo(0, Math.max(0, y));
    }

    void clear() {
        rows.removeAllViews();
        placed = false;
        pill.setAlpha(0f);
    }

    private void slideTo(final View row) {
        if (row.getHeight() == 0) {
            row.post(() -> { if (row.isFocused()) slideTo(row); });
            return;
        }
        float top = rows.getTop() + row.getTop();
        float h = row.getHeight();
        if (!placed) {
            placed = true;
            pill.set(top, h);
            pill.animate().alpha(1f).setDuration(DURATION).start();
        } else {
            pill.glide(top, h);
            pill.animate().alpha(1f).setStartDelay(0).setDuration(DURATION).start();
        }
    }

    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    /** The cream capsule, drawn at an animatable top and height so it never re-lays out. */
    private static final class Pill extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();
        private float top, height;
        private ValueAnimator anim;

        Pill(Context c) {
            super(c);
            paint.setColor(CREAM);
            setAlpha(0f);
        }

        float centerY() { return top + height / 2f; }

        void set(float t, float h) {
            top = t;
            height = h;
            invalidate();
        }

        void glide(final float t, final float h) {
            if (anim != null) anim.cancel();
            final float t0 = top, h0 = height;
            anim = ValueAnimator.ofFloat(0f, 1f);
            anim.setDuration(GLIDE);
            anim.setInterpolator(SPRING);
            anim.addUpdateListener(a -> {
                float f = (float) a.getAnimatedValue();
                set(t0 + (t - t0) * f, h0 + (h - h0) * f);
            });
            anim.start();
        }

        @Override
        protected void onDraw(Canvas c) {
            if (height <= 0) return;
            r.set(0, top, getWidth(), top + height);
            c.drawRoundRect(r, height / 2f, height / 2f, paint);
        }
    }
}
