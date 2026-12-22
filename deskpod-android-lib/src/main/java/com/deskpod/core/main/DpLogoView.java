package com.deskpod.core.main;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;

/**
 * The DeskPod logo from the UI mockup, drawn in code so it stays sharp at any size.
 * Coordinates follow the mockup SVG (a 40 x 40 box).
 */
public class DpLogoView extends View {

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();

    public DpLogoView(Context context) {
        super(context);
        init();
    }

    public DpLogoView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setColor(0xFF0B0D1A);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float size = Math.min(getWidth(), getHeight());
        if (size <= 0) return;
        float u = size / 40f;
        float left = (getWidth() - size) / 2f;
        float top = (getHeight() - size) / 2f;

        // Gradient rounded square: x 2..38, rx 14 (purple to cyan, top-left to bottom-right)
        box.set(left + 2 * u, top + 2 * u, left + 38 * u, top + 38 * u);
        fill.setShader(new LinearGradient(box.left, box.top, box.right, box.bottom,
                0xFF8B6DFF, 0xFF22D3EE, Shader.TileMode.CLAMP));
        canvas.drawRoundRect(box, 14 * u, 14 * u, fill);

        // Monitor outline: x 9, y 11, 22 x 14, rx 3, stroke 2.5
        line.setStrokeWidth(2.5f * u);
        box.set(left + 9 * u, top + 11 * u, left + 31 * u, top + 25 * u);
        canvas.drawRoundRect(box, 3 * u, 3 * u, line);

        // Stand: M15 31 h10 and M20 25 v6
        canvas.drawLine(left + 15 * u, top + 31 * u, left + 25 * u, top + 31 * u, line);
        canvas.drawLine(left + 20 * u, top + 25 * u, left + 20 * u, top + 31 * u, line);
    }
}
