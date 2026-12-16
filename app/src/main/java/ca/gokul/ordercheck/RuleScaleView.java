package ca.gokul.ordercheck;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;

/**
 * The $/km scale on Rules: red under "decline", amber up to "accept", green after, with a knob
 * the driver drags to try any $/km. A bubble above the knob shows the verdict at that rate.
 */
public class RuleScaleView extends View {

    interface Listener { void onProbe(double perKm, Verdict v); }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final Path path = new Path();
    private final float dp;
    private Rules rules = new Rules();
    private double end = 2.5, probe = 1.2;
    private Verdict.Call lastCall;
    private Listener listener;
    private boolean interactive = true;

    public RuleScaleView(Context c, AttributeSet a) {
        super(c, a);
        dp = getResources().getDisplayMetrics().density;
        text.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        setFocusable(true);
    }

    void setListener(Listener l) { listener = l; }

    /** Off: the knob only shows a rate (the home screen); dragging does nothing. */
    void setInteractive(boolean on) {
        interactive = on;
        setFocusable(on);
    }

    /** New rules: the scale and its colours follow; the knob stays where it was. */
    void setRules(Rules r) {
        rules = r;
        end = RulesScale.end(r.minPerKm, r.goodPerKm);
        probe = Math.min(probe, end);
        report(false);
        invalidate();
    }

    void setProbe(double perKm) {
        probe = perKm;
        report(false);
        invalidate();
    }

    @Override
    protected void onMeasure(int w, int h) {
        setMeasuredDimension(getDefaultSize(getSuggestedMinimumWidth(), w), Math.round(112 * dp));
    }

    private float left() { return 14 * dp; }
    private float right() { return getWidth() - 14 * dp; }
    private float xOf(double perKm) { return left() + RulesScale.fraction(perKm, end) * (right() - left()); }

    @Override
    protected void onDraw(Canvas c) {
        float trackTop = 52 * dp, trackH = 14 * dp;
        float l = left(), r = right();

        // The three bands, inside a rounded track.
        c.save();
        rect.set(l, trackTop, r, trackTop + trackH);
        path.reset();
        path.addRoundRect(rect, trackH / 2, trackH / 2, Path.Direction.CW);
        c.clipPath(path);
        float xMin = xOf(rules.minPerKm), xGood = xOf(Math.max(rules.goodPerKm, rules.minPerKm));
        band(c, l, xMin, trackTop, trackH, 0xFFEF4444);
        band(c, xMin, xGood, trackTop, trackH, 0xFFF59E0B);
        band(c, xGood, r, trackTop, trackH, 0xFF22C55E);
        c.restore();

        // Ticks and their prices under the track.
        text.setTextSize(12 * dp);
        text.setTextAlign(Paint.Align.CENTER);
        tick(c, xMin, trackTop, trackH, Fmt.money(rules.minPerKm));
        if (rules.goodPerKm > rules.minPerKm) tick(c, xGood, trackTop, trackH, Fmt.money(rules.goodPerKm));
        text.setColor(0x80FFFFFF);
        text.setTextAlign(Paint.Align.LEFT);
        c.drawText("$0", l, trackTop + trackH + 36 * dp, text);
        text.setTextAlign(Paint.Align.RIGHT);
        c.drawText(Fmt.money(end) + "/km", r, trackTop + trackH + 36 * dp, text);

        // The knob, ringed in the verdict colour.
        Verdict v = RulesScale.at(probe, rules);
        float x = xOf(probe), cy = trackTop + trackH / 2;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0x33000000);
        c.drawCircle(x, cy + 2 * dp, 13 * dp, paint);
        paint.setColor(0xFFFFFFFF);
        c.drawCircle(x, cy, 12 * dp, paint);
        paint.setColor(v.color());
        c.drawCircle(x, cy, 7 * dp, paint);

        // The bubble above the knob: "$1.20/km · OK, barely".
        String label = Fmt.perKm(probe) + " · " + v.label();
        text.setTextSize(13 * dp);
        text.setTextAlign(Paint.Align.CENTER);
        float tw = text.measureText(label) + 24 * dp, th = 28 * dp, by = 6 * dp;
        float bx = Math.max(0, Math.min(getWidth() - tw, x - tw / 2));
        paint.setColor(v.color());
        rect.set(bx, by, bx + tw, by + th);
        c.drawRoundRect(rect, th / 2, th / 2, paint);
        path.reset();
        path.moveTo(x - 6 * dp, by + th - 1);
        path.lineTo(x + 6 * dp, by + th - 1);
        path.lineTo(x, by + th + 7 * dp);
        path.close();
        c.drawPath(path, paint);
        text.setColor(v.onColor());
        c.drawText(label, bx + tw / 2, by + th / 2 + 4.5f * dp, text);
    }

    private void band(Canvas c, float from, float to, float top, float h, int color) {
        if (to <= from) return;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(color);
        c.drawRect(from, top, to, top + h, paint);
    }

    private void tick(Canvas c, float x, float top, float h, String label) {
        paint.setColor(0xFFFFFFFF);
        paint.setStyle(Paint.Style.FILL);
        c.drawRect(x - dp, top - 3 * dp, x + dp, top + h + 3 * dp, paint);
        text.setColor(0xFFFFFFFF);
        c.drawText(label, x, top + h + 18 * dp, text);
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (!interactive) return super.onTouchEvent(e);
        int a = e.getActionMasked();
        if (a == MotionEvent.ACTION_DOWN || a == MotionEvent.ACTION_MOVE) {
            getParent().requestDisallowInterceptTouchEvent(true); // don't scroll the screen while dragging
            float f = (e.getX() - left()) / (right() - left());
            double v = RulesScale.valueAt(f, end);
            if (v != probe) {
                probe = v;
                report(true);
                invalidate();
            }
            return true;
        }
        return a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL || super.onTouchEvent(e);
    }

    private void report(boolean byFinger) {
        Verdict v = RulesScale.at(probe, rules);
        if (byFinger && v.call != lastCall) performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
        lastCall = v.call;
        setContentDescription((interactive ? "Try a rate: " : "This offer: ") + Fmt.perKm(probe) + " is " + v.label());
        if (listener != null) listener.onProbe(probe, v);
    }
}
