package org.telegram.ui.Components.blur3.drawable;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

import androidx.annotation.NonNull;

/**
 * Glazegram flat border replacement for the original glossy glass nine-patch rim renderer.
 * Draws a clean hairline border only when an explicit stroke/outline ring color is provided,
 * with no specular crescents and no bitmap/nine-patch cache overhead.
 */
public final class GlassRimRenderer {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF rect = new RectF();

    public GlassRimRenderer() {
        paint.setStyle(Paint.Style.STROKE);
    }

    public void draw(@NonNull Canvas canvas, float left, float top, float right, float bottom,
                     @NonNull float[] shapeRadii, @NonNull GlassRim rim, float alpha) {
        final float w = right - left, h = bottom - top;
        if (w < 1 || h < 1 || alpha <= 0) {
            return;
        }
        final int color;
        final float strokeWidth;
        if (rim.hasStroke()) {
            color = rim.strokeColor;
            strokeWidth = rim.strokeWidth;
        } else if (rim.hasRing()) {
            color = rim.ringColor;
            strokeWidth = rim.ringWidth;
        } else {
            return;
        }
        final int a = Math.round(Color.alpha(color) * alpha);
        if (a <= 0 || strokeWidth <= 0) {
            return;
        }
        paint.setColor((color & 0x00FFFFFF) | (a << 24));
        paint.setStrokeWidth(strokeWidth);
        final float half = strokeWidth * 0.5f;
        rect.set(left + half, top + half, right - half, bottom - half);
        path.reset();
        path.addRoundRect(rect, shapeRadii, Path.Direction.CW);
        canvas.drawPath(path, paint);
    }

    public void drawPath(@NonNull Canvas canvas, @NonNull Path shape, long shapeKey,
                         float left, float top, float right, float bottom,
                         @NonNull GlassRim rim, float alpha) {
        if (alpha <= 0) {
            return;
        }
        final int color;
        final float strokeWidth;
        if (rim.hasStroke()) {
            color = rim.strokeColor;
            strokeWidth = rim.strokeWidth;
        } else if (rim.hasRing()) {
            color = rim.ringColor;
            strokeWidth = rim.ringWidth;
        } else {
            return;
        }
        final int a = Math.round(Color.alpha(color) * alpha);
        if (a <= 0 || strokeWidth <= 0) {
            return;
        }
        paint.setColor((color & 0x00FFFFFF) | (a << 24));
        paint.setStrokeWidth(strokeWidth);
        canvas.drawPath(shape, paint);
    }
}
