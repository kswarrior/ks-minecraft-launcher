package com.ks.andriod.mcpe.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;

/**
 * Original KS MPL backdrop: a dark voxel-inspired landscape with emerald and cyan light.
 * Drawn in code so the app has no external image or font dependencies.
 */
public final class BackdropView extends View {

    private static final int[] BASE_COLORS = {0xFF0B241D, 0xFF06130F, 0xFF030A08};
    private static final float[] BASE_STOPS = {0f, 0.56f, 1f};

    private static final int[] MAIN_GLOW_COLORS = {0x5534D399, 0x2214B8A6, 0x00000000};
    private static final float[] MAIN_GLOW_STOPS = {0f, 0.46f, 1f};
    private static final int[] LEFT_GLOW_COLORS = {0x3322D3EE, 0x00000000};
    private static final float[] LEFT_GLOW_STOPS = {0f, 1f};
    private static final int[] TOP_GLOW_COLORS = {0x1A6EE7B7, 0x00000000};

    private static final int[] LEFT_OVERLAY_COLORS = {0xD905110D, 0x8C05110D, 0x0005110D};
    private static final float[] LEFT_OVERLAY_STOPS = {0f, 0.52f, 1f};
    private static final int[] TOP_VIGNETTE_COLORS = {0x40000000, 0x00000000};
    private static final int[] BOTTOM_VIGNETTE_COLORS = {0x00000000, 0x73000000};

    private static final int[] PARTICLE_COLORS = {
            0x3834D399, 0x2B22D3EE, 0x2A76E7B7, 0x2434D399
    };

    // Normalized x, y and pixel size (at density 1) for deterministic floating pixels.
    private static final float[] PARTICLES = {
            0.07f, 0.14f, 3f, 0.19f, 0.31f, 2f, 0.31f, 0.10f, 2f,
            0.45f, 0.19f, 2f, 0.57f, 0.11f, 3f, 0.66f, 0.28f, 2f,
            0.78f, 0.12f, 3f, 0.89f, 0.21f, 2f, 0.96f, 0.42f, 3f,
            0.74f, 0.45f, 2f, 0.63f, 0.42f, 3f, 0.92f, 0.74f, 2f,
            0.83f, 0.84f, 3f, 0.70f, 0.72f, 2f, 0.52f, 0.82f, 2f,
            0.06f, 0.76f, 2f, 0.15f, 0.66f, 3f, 0.39f, 0.58f, 2f,
            0.49f, 0.36f, 2f, 0.59f, 0.88f, 3f, 0.27f, 0.86f, 2f
    };

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final float density;

    private Shader baseShader;
    private Shader mainGlowShader;
    private Shader leftGlowShader;
    private Shader topGlowShader;
    private Shader leftOverlayShader;
    private Shader topVignetteShader;
    private Shader bottomVignetteShader;

    public BackdropView(Context context) {
        super(context);
        density = context.getResources().getDisplayMetrics().density;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    public BackdropView(Context context, AttributeSet attrs) {
        super(context, attrs);
        density = context.getResources().getDisplayMetrics().density;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    public BackdropView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        density = context.getResources().getDisplayMetrics().density;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    @Override
    protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
        super.onSizeChanged(width, height, oldWidth, oldHeight);
        if (width <= 0 || height <= 0) {
            return;
        }
        final float w = width;
        final float h = height;

        baseShader = new LinearGradient(
                0f, 0f, w, h, BASE_COLORS, BASE_STOPS, Shader.TileMode.CLAMP);

        mainGlowShader = new RadialGradient(
                w * 0.82f, h * 0.30f, Math.max(w, h) * 0.62f,
                MAIN_GLOW_COLORS, MAIN_GLOW_STOPS, Shader.TileMode.CLAMP);
        leftGlowShader = makeRadialGlow(
                w * 0.08f, h * 1.02f, w * 0.50f, LEFT_GLOW_COLORS, LEFT_GLOW_STOPS);
        topGlowShader = makeRadialGlow(
                w * 0.38f, h * 0.05f, w * 0.28f, TOP_GLOW_COLORS, LEFT_GLOW_STOPS);

        leftOverlayShader = new LinearGradient(
                0f, 0f, w * 0.78f, 0f,
                LEFT_OVERLAY_COLORS, LEFT_OVERLAY_STOPS, Shader.TileMode.CLAMP);
        topVignetteShader = new LinearGradient(
                0f, 0f, 0f, h * 0.22f,
                TOP_VIGNETTE_COLORS, null, Shader.TileMode.CLAMP);
        bottomVignetteShader = new LinearGradient(
                0f, h * 0.58f, 0f, h,
                BOTTOM_VIGNETTE_COLORS, null, Shader.TileMode.CLAMP);
    }

    private static Shader makeRadialGlow(float cx, float cy, float radius,
                                         int[] colors, float[] stops) {
        if (radius <= 0f) {
            return null;
        }
        return new RadialGradient(cx, cy, radius, colors, stops, Shader.TileMode.CLAMP);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        final float w = getWidth();
        final float h = getHeight();
        if (w <= 0f || h <= 0f || baseShader == null) {
            return;
        }

        paint.setStyle(Paint.Style.FILL);

        // Deep green-black base gradient.
        paint.setShader(baseShader);
        canvas.drawRect(0f, 0f, w, h, paint);

        // Atmospheric glows.
        drawShaderRect(canvas, mainGlowShader, w, h);
        drawShaderRect(canvas, leftGlowShader, w, h);
        drawShaderRect(canvas, topGlowShader, w, h);

        // Subtle isometric grid.
        paint.setShader(null);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(1f));
        paint.setColor(0x0DFFFFFF);
        final float step = dp(62f);
        for (float x = -h; x <= w; x += step) {
            canvas.drawLine(x, 0f, x + h, h, paint);
        }
        for (float x = 0f; x <= w + h; x += step) {
            canvas.drawLine(x, 0f, x - h, h, paint);
        }

        // Low-contrast voxel cluster on the right.
        drawCube(canvas, w * 0.84f, h * 0.33f, dp(50f),
                0x3D6EE7B7, 0x3510B981, 0x30047857);
        drawCube(canvas, w * 0.95f, h * 0.58f, dp(66f),
                0x3076E7B7, 0x2B10B981, 0x26047857);
        drawCube(canvas, w * 0.72f, h * 0.56f, dp(30f),
                0x2676E7B7, 0x2210B981, 0x1E047857);
        drawCube(canvas, w * 0.69f, h * 0.22f, dp(18f),
                0x3034D399, 0x2422D3EE, 0x1C0EA5E9);

        // Pixel dust.
        paint.setShader(null);
        paint.setStyle(Paint.Style.FILL);
        for (int i = 0; i + 2 < PARTICLES.length; i += 3) {
            int colorIndex = (i / 3) % PARTICLE_COLORS.length;
            paint.setColor(PARTICLE_COLORS[colorIndex]);
            float size = Math.max(dp(PARTICLES[i + 2]), dp(2f));
            float left = PARTICLES[i] * w;
            float top = PARTICLES[i + 1] * h;
            canvas.drawRect(left, top, left + size, top + size, paint);
        }

        // Keep the left-hand copy readable, then frame top and bottom with soft vignettes.
        drawShaderRect(canvas, leftOverlayShader, w, h);
        drawShaderRect(canvas, topVignetteShader, w, h);
        drawShaderRect(canvas, bottomVignetteShader, w, h);
        paint.setShader(null);
    }

    private void drawShaderRect(Canvas canvas, Shader shader, float w, float h) {
        if (shader == null) {
            return;
        }
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(shader);
        canvas.drawRect(0f, 0f, w, h, paint);
    }

    private void drawCube(Canvas canvas, float cx, float cy, float halfWidth,
                          int topColor, int leftColor, int rightColor) {
        final float halfHeight = halfWidth * 0.5f;
        final float extrusion = halfWidth * 1.12f;

        paint.setShader(null);
        paint.setStyle(Paint.Style.FILL);

        // Top face.
        path.reset();
        path.moveTo(cx, cy - halfHeight);
        path.lineTo(cx + halfWidth, cy);
        path.lineTo(cx, cy + halfHeight);
        path.lineTo(cx - halfWidth, cy);
        path.close();
        paint.setColor(topColor);
        canvas.drawPath(path, paint);

        // Left face.
        path.reset();
        path.moveTo(cx - halfWidth, cy);
        path.lineTo(cx, cy + halfHeight);
        path.lineTo(cx, cy + halfHeight + extrusion);
        path.lineTo(cx - halfWidth, cy + extrusion);
        path.close();
        paint.setColor(leftColor);
        canvas.drawPath(path, paint);

        // Right face.
        path.reset();
        path.moveTo(cx, cy + halfHeight);
        path.lineTo(cx + halfWidth, cy);
        path.lineTo(cx + halfWidth, cy + extrusion);
        path.lineTo(cx, cy + halfHeight + extrusion);
        path.close();
        paint.setColor(rightColor);
        canvas.drawPath(path, paint);

        // Soft luminous edge.
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(dp(1f), halfWidth * 0.022f));
        paint.setColor(0x3D4ADE80);
        path.reset();
        path.moveTo(cx, cy - halfHeight);
        path.lineTo(cx + halfWidth, cy);
        path.lineTo(cx + halfWidth, cy + extrusion);
        path.lineTo(cx, cy + halfHeight + extrusion);
        path.lineTo(cx - halfWidth, cy + extrusion);
        path.lineTo(cx - halfWidth, cy);
        path.close();
        canvas.drawPath(path, paint);
    }

    private float dp(float value) {
        return value * density;
    }
}
