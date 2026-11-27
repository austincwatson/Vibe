package com.vibe.tide;

import android.content.Context;
import android.graphics.Typeface;

/** Tide's type: Instrument Serif (roman and italic) for display, Inter for everything you read. */
final class Font {
    private static Typeface serif, serifItalic, regular, medium;

    private Font() {}

    static Typeface serif(Context c) {
        if (serif == null) serif = load(c, "instrument-serif.ttf", Typeface.SERIF);
        return serif;
    }

    static Typeface serifItalic(Context c) {
        if (serifItalic == null) serifItalic = load(c, "instrument-serif-italic.ttf", Typeface.SERIF);
        return serifItalic;
    }

    static Typeface regular(Context c) {
        if (regular == null) regular = load(c, "inter-400.ttf", Typeface.DEFAULT);
        return regular;
    }

    static Typeface medium(Context c) {
        if (medium == null) medium = load(c, "inter-500.ttf", Typeface.DEFAULT);
        return medium;
    }

    private static Typeface load(Context c, String file, Typeface fallback) {
        try {
            return Typeface.createFromAsset(c.getAssets(), "fonts/" + file);
        } catch (RuntimeException e) {
            return fallback;
        }
    }
}
