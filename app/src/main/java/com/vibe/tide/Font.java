package com.vibe.tide;

import android.content.Context;
import android.graphics.Typeface;

/** Tide's two typefaces: Instrument Serif for display, Inter Medium for small capitals. */
final class Font {
    private static Typeface serif, sans;

    private Font() {}

    static Typeface serif(Context ctx) {
        if (serif == null) serif = load(ctx, "fonts/instrument-serif.ttf", Typeface.SERIF);
        return serif;
    }

    static Typeface sans(Context ctx) {
        if (sans == null) sans = load(ctx, "fonts/inter-500.ttf", Typeface.DEFAULT);
        return sans;
    }

    private static Typeface load(Context ctx, String path, Typeface fallback) {
        try {
            return Typeface.createFromAsset(ctx.getAssets(), path);
        } catch (RuntimeException e) {
            return fallback;
        }
    }
}
