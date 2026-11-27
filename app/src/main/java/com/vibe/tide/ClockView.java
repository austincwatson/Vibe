package com.vibe.tide;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/**
 * The serif clock. When the minute changes, only the digits that changed roll:
 * the old digit lifts and fades out while the new one rises in from below.
 */
class ClockView extends View {

    private static final float ROLL = 0.32f; // distance, in ems
    private static final int ROLL_MS = 700;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private String text = "", old = "";
    private float progress = 1f;
    private ValueAnimator anim;

    ClockView(Context c, float sp) {
        super(c);
        paint.setTypeface(Font.serif(c));
        paint.setTextSize(sp * c.getResources().getDisplayMetrics().scaledDensity);
        paint.setLetterSpacing(-0.02f);
        paint.setColor(PillList.CREAM);
        float d = c.getResources().getDisplayMetrics().density;
        paint.setShadowLayer(30 * d, 0, 2 * d, 0x2E000000);
        // Serif numerals overhang their advance width; leave room so the last digit never clips.
        setPadding(0, 0, Math.round(paint.getTextSize() * 0.08f), 0);
    }

    float textSizePx() { return paint.getTextSize(); }

    /** Shows new text; rolls the changed digits when animate is true. */
    void setText(String t, boolean animate) {
        if (t.equals(text)) return;
        old = text;
        text = t;
        if (anim != null) anim.cancel();
        if (!animate || old.isEmpty()) {
            progress = 1f;
        } else {
            anim = ValueAnimator.ofFloat(0f, 1f);
            anim.setDuration(ROLL_MS);
            anim.setInterpolator(PillList.EASE);
            anim.addUpdateListener(a -> { progress = (float) a.getAnimatedValue(); invalidate(); });
            progress = 0f;
            anim.start();
        }
        requestLayout();
        invalidate();
    }

    @Override
    protected void onMeasure(int w, int h) {
        Paint.FontMetrics fm = paint.getFontMetrics();
        // Size for the widest digits at this length, so the clock never changes width
        // (and never clips) as the minutes tick over.
        int width = (int) Math.ceil(Math.max(widest(text), progress < 1f ? widest(old) : 0));
        setMeasuredDimension(width + getPaddingLeft() + getPaddingRight(),
                (int) Math.ceil(fm.descent - fm.ascent));
    }

    private float widest(String s) {
        float best = paint.measureText(s);
        String digits = "0123456789";
        for (int d = 0; d < 10; d++) {
            StringBuilder b = new StringBuilder(s);
            for (int i = 0; i < b.length(); i++) if (Character.isDigit(b.charAt(i))) b.setCharAt(i, digits.charAt(d));
            best = Math.max(best, paint.measureText(b.toString()));
        }
        return best;
    }

    @Override
    protected void onDraw(Canvas c) {
        float base = -paint.getFontMetrics().ascent;
        float size = paint.getTextSize();
        float p = progress;
        if (p >= 1f) {
            paint.setAlpha(255);
            c.drawText(text, 0, base, paint);
            return;
        }
        if (old.length() != text.length()) {
            // Different length (9:59 to 10:00): the whole time rolls.
            drawAt(c, old, 0, base - ROLL * size * p, 1f - p);
            drawAt(c, text, 0, base + ROLL * size * (1f - p), p);
            return;
        }
        for (int i = 0; i < text.length(); i++) {
            float xo = paint.measureText(old, 0, i), xn = paint.measureText(text, 0, i);
            float x = xo + (xn - xo) * p;
            char a = old.charAt(i), b = text.charAt(i);
            if (a == b) {
                drawAt(c, String.valueOf(b), x, base, 1f);
            } else {
                drawAt(c, String.valueOf(a), xo, base - ROLL * size * p, 1f - p);
                drawAt(c, String.valueOf(b), xn, base + ROLL * size * (1f - p), p);
            }
        }
    }

    private void drawAt(Canvas c, String s, float x, float y, float alpha) {
        paint.setAlpha(Math.round(255 * Math.max(0f, Math.min(1f, alpha))));
        c.drawText(s, x, y, paint);
    }
}
