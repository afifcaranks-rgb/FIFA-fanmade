package com.fanmade.jungletag;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.view.MotionEvent;
import android.view.View;

final class StickView extends View {
    interface Listener {
        void onMove(float x, float y);
    }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final String label;
    private Listener listener;
    private float knobX;
    private float knobY;
    private float centerX;
    private float centerY;
    private float radius;

    StickView(Context context, String label) {
        super(context);
        this.label = label;
        setLayerType(View.LAYER_TYPE_SOFTWARE, null);
    }

    void setListener(Listener listener) {
        this.listener = listener;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        centerX = getWidth() * 0.5f;
        centerY = getHeight() * 0.5f;
        radius = Math.min(getWidth(), getHeight()) * 0.42f;
        if (knobX == 0 && knobY == 0) {
            knobX = centerX;
            knobY = centerY;
        }

        paint.setShader(new RadialGradient(centerX, centerY, radius,
                new int[]{0x662D493A, 0xAA14231C}, null, Shader.TileMode.CLAMP));
        canvas.drawCircle(centerX, centerY, radius, paint);
        paint.setShader(null);
        paint.setColor(0x99D7F2DF);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2f);
        canvas.drawCircle(centerX, centerY, radius, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xCCB7EB72);
        canvas.drawCircle(knobX, knobY, radius * 0.34f, paint);
        paint.setColor(0xFFFFFFFF);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(10f * getResources().getDisplayMetrics().density);
        paint.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        canvas.drawText(label, centerX, getHeight() - 3f * getResources().getDisplayMetrics().density, paint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (radius <= 0) return true;
        if (event.getAction() == MotionEvent.ACTION_DOWN || event.getAction() == MotionEvent.ACTION_MOVE) {
            float dx = event.getX() - centerX;
            float dy = event.getY() - centerY;
            float length = (float) Math.hypot(dx, dy);
            if (length > radius) {
                dx = dx / length * radius;
                dy = dy / length * radius;
            }
            knobX = centerX + dx;
            knobY = centerY + dy;
            if (listener != null) listener.onMove(dx / radius, dy / radius);
            invalidate();
            return true;
        }
        if (event.getAction() == MotionEvent.ACTION_UP || event.getAction() == MotionEvent.ACTION_CANCEL) {
            knobX = centerX;
            knobY = centerY;
            if (listener != null) listener.onMove(0, 0);
            invalidate();
            return true;
        }
        return true;
    }
}
