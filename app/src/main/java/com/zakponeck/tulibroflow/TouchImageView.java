package com.zakponeck.tulibroflow;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.RectF;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;

/** Visor de página con zoom de pellizco, arrastre y doble toque. Código propio. */
public class TouchImageView extends View {
    private Bitmap bitmap;
    private final Matrix matrix = new Matrix();
    private float scale = 1f, baseScale = 1f;
    private float transX = 0, transY = 0;
    private float lastX, lastY;
    private boolean dragging = false;
    private final ScaleGestureDetector scaleDetector;
    private final GestureDetector gestureDetector;

    public TouchImageView(Context ctx) {
        super(ctx);
        scaleDetector = new ScaleGestureDetector(ctx, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override public boolean onScale(ScaleGestureDetector d) {
                float newScale = clamp(scale * d.getScaleFactor(), baseScale, baseScale * 5f);
                float factor = newScale / scale;
                transX = d.getFocusX() - (d.getFocusX() - transX) * factor;
                transY = d.getFocusY() - (d.getFocusY() - transY) * factor;
                scale = newScale;
                clampTranslation();
                invalidate();
                return true;
            }
        });
        gestureDetector = new GestureDetector(ctx, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDoubleTap(MotionEvent e) {
                if (scale > baseScale * 1.2f) {
                    resetTransform();
                } else {
                    float target = baseScale * 2.5f;
                    float factor = target / scale;
                    transX = e.getX() - (e.getX() - transX) * factor;
                    transY = e.getY() - (e.getY() - transY) * factor;
                    scale = target;
                    clampTranslation();
                }
                invalidate();
                return true;
            }
        });
    }

    public void setBitmap(Bitmap bmp) {
        bitmap = bmp;
        resetTransform();
        invalidate();
    }

    private void resetTransform() {
        if (bitmap == null || getWidth() == 0) { scale = 1; baseScale = 1; transX = transY = 0; return; }
        baseScale = Math.min((float) getWidth() / bitmap.getWidth(),
                (float) getHeight() / bitmap.getHeight());
        scale = baseScale;
        transX = (getWidth() - bitmap.getWidth() * scale) / 2f;
        transY = (getHeight() - bitmap.getHeight() * scale) / 2f;
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        resetTransform();
    }

    private float clamp(float v, float min, float max) { return Math.max(min, Math.min(max, v)); }

    private void clampTranslation() {
        if (bitmap == null) return;
        float imgW = bitmap.getWidth() * scale, imgH = bitmap.getHeight() * scale;
        if (imgW <= getWidth()) transX = (getWidth() - imgW) / 2f;
        else transX = clamp(transX, getWidth() - imgW, 0);
        if (imgH <= getHeight()) transY = (getHeight() - imgH) / 2f;
        else transY = clamp(transY, getHeight() - imgH, 0);
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (bitmap == null) return;
        matrix.reset();
        matrix.postScale(scale, scale);
        matrix.postTranslate(transX, transY);
        canvas.drawBitmap(bitmap, matrix, null);
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        scaleDetector.onTouchEvent(e);
        gestureDetector.onTouchEvent(e);
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                lastX = e.getX(); lastY = e.getY(); dragging = true;
                getParent().requestDisallowInterceptTouchEvent(true);
                break;
            case MotionEvent.ACTION_MOVE:
                if (dragging && e.getPointerCount() == 1 && scale > baseScale * 1.05f) {
                    transX += e.getX() - lastX;
                    transY += e.getY() - lastY;
                    clampTranslation();
                    invalidate();
                }
                lastX = e.getX(); lastY = e.getY();
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                dragging = false;
                break;
        }
        return true;
    }
}
