package ca.gokul.ordercheck;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/**
 * The slim $/km scale on the offer bubble: red under Decline, amber up to Accept, green after,
 * with a dot where the offer sits. Read-only; the maths is in {@link RulesScale}.
 */
final class BubbleScale extends View {

    private static final int RED = 0xFFEF4444, AMBER = 0xFFF59E0B, GREEN = 0xFF22C55E;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final float d;
    private Rules rules = new Rules();
    private double perKm;
    private int dotColor = GREEN;

    BubbleScale(Context c) {
        super(c);
        d = c.getResources().getDisplayMetrics().density;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    void set(Rules rules, double perKm, int dotColor) {
        this.rules = rules;
        this.perKm = perKm;
        this.dotColor = dotColor;
        invalidate();
    }

    @Override
    protected void onMeasure(int w, int h) {
        setMeasuredDimension(getDefaultSize(getSuggestedMinimumWidth(), w), Math.round(16 * d));
    }

    @Override
    protected void onDraw(Canvas c) {
        float dot = 6 * d, left = dot, right = getWidth() - dot, cy = getHeight() / 2f, bar = 3 * d, gap = 2 * d;
        double end = RulesScale.end(rules.minPerKm, rules.goodPerKm);
        float x1 = left + RulesScale.fraction(rules.minPerKm, end) * (right - left);
        float x2 = left + RulesScale.fraction(Math.max(rules.goodPerKm, rules.minPerKm), end) * (right - left);
        band(c, left, x1 - gap / 2, cy, bar, RED);
        band(c, x1 + gap / 2, x2 - gap / 2, cy, bar, AMBER);
        band(c, x2 + gap / 2, right, cy, bar, GREEN);

        float x = left + RulesScale.fraction(perKm, end) * (right - left);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFFFFFFFF);
        c.drawCircle(x, cy, dot, paint);
        paint.setColor(dotColor);
        c.drawCircle(x, cy, dot - 2.5f * d, paint);
    }

    private void band(Canvas c, float from, float to, float cy, float half, int color) {
        if (to - from < 1) return;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor((0xA6 << 24) | (color & 0xFFFFFF));
        r.set(from, cy - half, to, cy + half);
        c.drawRoundRect(r, half, half, paint);
    }
}
