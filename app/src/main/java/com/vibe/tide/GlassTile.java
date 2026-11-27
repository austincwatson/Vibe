package com.vibe.tide;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.view.ViewParent;
import android.view.animation.Interpolator;
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;

/**
 * A frosted-glass panel. Inside its bounds it draws a pre-blurred copy of the wallpaper,
 * lined up with the real wallpaper behind it, so it reads as glass without
 * live blur (which Fire TV hardware can't do cheaply). Selected tiles brighten, lift,
 * and pick up a faint sheen.
 */
class GlassTile extends FrameLayout {

    /** The house motion curve: quick start, long gentle settle. */
    static final Interpolator EASE = new PathInterpolator(0.2f, 0f, 0f, 1f);
    static final int DURATION = 240;

    private static Bitmap blur;

    private final Paint image = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
    private final Paint tint = new Paint();
    private final Paint sheen = new Paint();
    private final Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF dst = new RectF();
    private final RectF edgeRect = new RectF();

    private final float radius;
    private final boolean round;
    private float lift;          // 0 = resting, 1 = selected
    private float focusScale = 1.08f;
    private ValueAnimator anim;

    GlassTile(Context ctx, float radiusPx, boolean round) {
        super(ctx);
        this.radius = radiusPx;
        this.round = round;
        setWillNotDraw(false);
        setClipToOutline(true);
        setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View v, Outline o) {
                float r = GlassTile.this.round ? Math.min(v.getWidth(), v.getHeight()) / 2f : radius;
                o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), r);
            }
        });
        if (blur == null) {
            blur = BitmapFactory.decodeResource(ctx.getResources(), R.drawable.bg_blur);
        }
        edge.setStyle(Paint.Style.STROKE);
        edge.setStrokeWidth(Math.max(1f, ctx.getResources().getDisplayMetrics().density * 0.75f));
    }

    void setFocusScale(float s) { focusScale = s; }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        // Light catches the top edge, fades toward the bottom.
        edge.setShader(new LinearGradient(0, 0, 0, h, 0x66FFFFFF, 0x14FFFFFF, Shader.TileMode.CLAMP));
        float half = edge.getStrokeWidth() / 2f;
        edgeRect.set(half, half, w - half, h - half);
        updateSheen();
    }

    private void updateSheen() {
        int a = Math.round(0x52 * lift), b = Math.round(0x10 * lift);
        sheen.setShader(new LinearGradient(0, 0, getWidth() * 0.9f, getHeight(),
                new int[] {(a << 24) | 0xFFFFFF, (b << 24) | 0xFFFFFF, 0x00FFFFFF},
                new float[] {0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
    }

    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight();
        View root = getRootView();
        if (blur != null && root != null && root.getWidth() > 0) {
            int ox = 0, oy = 0;
            View v = this;
            while (v != root) {
                ox += v.getLeft() - v.getScrollX();
                oy += v.getTop() - v.getScrollY();
                ViewParent p = v.getParent();
                if (!(p instanceof View)) break;
                v = (View) p;
            }
            dst.set(-ox, -oy, root.getWidth() - ox, root.getHeight() - oy);
            c.drawBitmap(blur, null, dst, image);
        }
        // Milky glass: brighter when selected.
        int t = Math.round(255 * (0.10f + 0.12f * lift));
        tint.setColor((t << 24) | 0xFFFFFF);
        c.drawRect(0, 0, w, h, tint);
        if (lift > 0.01f) c.drawRect(0, 0, w, h, sheen);
        float r = round ? Math.min(w, h) / 2f : radius;
        c.drawRoundRect(edgeRect, r, r, edge);
    }

    /** Animates between resting and selected. */
    void setSelectedLook(boolean on) {
        float target = on ? 1f : 0f;
        if (anim != null) anim.cancel();
        anim = ValueAnimator.ofFloat(lift, target);
        anim.setDuration(DURATION);
        anim.setInterpolator(EASE);
        anim.addUpdateListener(a -> {
            lift = (float) a.getAnimatedValue();
            updateSheen();
            invalidate();
        });
        anim.start();
        float s = on ? focusScale : 1f;
        float d = getResources().getDisplayMetrics().density;
        animate().scaleX(s).scaleY(s).translationZ(on ? 18 * d : 0)
                .setDuration(DURATION).setInterpolator(EASE).start();
        for (int i = 0; i < getChildCount(); i++) {
            getChildAt(i).animate().alpha(on ? 1f : 0.82f).setDuration(DURATION).start();
        }
    }
}
