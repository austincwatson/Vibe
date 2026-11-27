package com.vibe.tide;

import android.content.Context;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;

/** Shared type styles and small layout helpers, so both screens stay in step. */
final class Ui {

    private Ui() {}

    /** Instrument Serif keeps ~0.31em of empty descent under its numerals. */
    private static final float SERIF_DESCENT = 0.31f;

    static TextView serif(Context c, float sp) {
        TextView t = base(c, sp);
        t.setTypeface(Font.serif(c));
        t.setLetterSpacing(-0.02f);
        return t;
    }

    static TextView serifItalic(Context c, float sp) {
        TextView t = base(c, sp);
        t.setTypeface(Font.serifItalic(c));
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
    static LinearLayout.LayoutParams under(Context c, TextView serif, float gapDp, float leftDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.topMargin = -Math.round(serif.getTextSize() * SERIF_DESCENT) + dp(c, gapDp);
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

    static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }
}
