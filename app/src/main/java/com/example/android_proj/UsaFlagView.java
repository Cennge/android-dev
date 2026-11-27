package com.example.android_proj;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.util.AttributeSet;
import android.view.View;

/**
 * Прапор США, намальований лише графічними примітивами Canvas
 * (drawRect + drawPath), без готових зображень і без drawBitmap.
 *
 * Пропорції — з офіційної специфікації (висота прапора A = 1):
 * ширина 1.9, 13 смуг, синій кантон 7/13 × 0.76, 50 зірок у 9 рядах (6 і 5 по черзі).
 */
public class UsaFlagView extends View {

    private static final float WIDTH = 1.9f;          // B — ширина прапора
    private static final float UNION_HEIGHT = 7f / 13f; // C — висота кантона
    private static final float UNION_WIDTH = 0.76f;   // D — ширина кантона
    private static final float STAR_STEP_Y = 0.054f;  // E, F — крок зірок по вертикалі
    private static final float STAR_STEP_X = 0.063f;  // G, H — крок зірок по горизонталі
    private static final float STAR_DIAMETER = 0.0616f; // K — діаметр зірки
    private static final int STRIPES = 13;

    private final Paint red = paint(Color.rgb(0xB2, 0x22, 0x34));   // Old Glory Red
    private final Paint white = paint(Color.WHITE);
    private final Paint blue = paint(Color.rgb(0x3C, 0x3B, 0x6E));  // Old Glory Blue
    private final Path star = new Path();

    public UsaFlagView(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    private static Paint paint(int color) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(color);
        p.setStyle(Paint.Style.FILL);
        return p;
    }

    /** Висота завжди = ширина / 1.9, щоб пропорції були як у справжнього прапора. */
    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getSize(widthMeasureSpec);
        setMeasuredDimension(width, Math.round(width / WIDTH));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float h = getHeight();          // одиниця виміру — висота прапора
        float w = getWidth();
        float stripe = h / STRIPES;

        // 1. біле тло + 7 червоних смуг (непарні смуги — білі)
        canvas.drawRect(0, 0, w, h, white);
        for (int i = 0; i < STRIPES; i += 2) {
            canvas.drawRect(0, i * stripe, w, (i + 1) * stripe, red);
        }

        // 2. синій кантон у лівому верхньому куті
        canvas.drawRect(0, 0, UNION_WIDTH * h, UNION_HEIGHT * h, blue);

        // 3. 50 білих зірок: 9 рядів, по черзі 6 і 5 зірок
        float radius = STAR_DIAMETER * h / 2;
        for (int row = 0; row < 9; row++) {
            boolean six = row % 2 == 0;
            int count = six ? 6 : 5;
            float cy = STAR_STEP_Y * h * (row + 1);
            for (int col = 0; col < count; col++) {
                float cx = STAR_STEP_X * h * (six ? 1 + 2 * col : 2 + 2 * col);
                drawStar(canvas, cx, cy, radius);
            }
        }
    }

    /** П'ятикутна зірка: 10 вершин по черзі на зовнішньому і внутрішньому колі. */
    private void drawStar(Canvas canvas, float cx, float cy, float outer) {
        float inner = outer * 0.381966f; // sin(18°) / sin(54°) — класична п'ятикутна зірка
        star.reset();
        for (int i = 0; i < 10; i++) {
            float r = i % 2 == 0 ? outer : inner;
            double angle = Math.toRadians(-90 + i * 36); // перша вершина — вгору
            float x = cx + (float) (r * Math.cos(angle));
            float y = cy + (float) (r * Math.sin(angle));
            if (i == 0) {
                star.moveTo(x, y);
            } else {
                star.lineTo(x, y);
            }
        }
        star.close();
        canvas.drawPath(star, white);
    }
}
