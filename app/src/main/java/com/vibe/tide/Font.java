package com.vibe.tide;

import android.content.Context;
import android.graphics.Typeface;
import android.util.SparseArray;

/** Inter, bundled, in the few weights Tide uses: 200 (clock), 400, 500, 600. */
final class Font {
    private static final SparseArray<Typeface> cache = new SparseArray<>();

    private Font() {}

    static Typeface inter(Context ctx, int weight) {
        Typeface t = cache.get(weight);
        if (t == null) {
            try {
                t = Typeface.createFromAsset(ctx.getAssets(), "fonts/inter-" + weight + ".ttf");
            } catch (RuntimeException e) {
                t = Typeface.DEFAULT;
            }
            cache.put(weight, t);
        }
        return t;
    }
}
