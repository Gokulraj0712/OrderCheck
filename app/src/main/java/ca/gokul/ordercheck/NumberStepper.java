package ca.gokul.ordercheck;

import android.annotation.SuppressLint;
import android.os.Handler;
import android.os.Looper;
import android.view.HapticFeedbackConstants;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.TextView;

/**
 * A number you can type, or nudge with - and + (hold to repeat). Used on Gas price, Rules and Car.
 *
 * Buttons save at once. Typing is a preview ({@code committed == false}) until the box loses focus,
 * Done is tapped or the screen pauses ({@link #commit()}); a bad number then goes back to the last
 * saved one.
 */
final class NumberStepper {

    interface Listener { void onValue(double value, boolean committed); }
    /** A problem with a typed number, in words for the driver, or null if it's fine. */
    interface Check { String problem(double value); }

    private static final long REPEAT_START_MS = 150, REPEAT_MS = 70;

    private final EditText box;
    private final TextView error;
    private final double step, min, max;
    private final int decimals;
    private final Listener listener;
    private Check check;
    private double value, saved;
    private boolean syncing;

    NumberStepper(EditText box, View minus, View plus, TextView error,
                  double step, double min, double max, int decimals, Listener listener) {
        this.box = box; this.error = error;
        this.step = step; this.min = min; this.max = max; this.decimals = decimals;
        this.listener = listener;

        box.setSelectAllOnFocus(true);
        box.setImeOptions(EditorInfo.IME_ACTION_DONE);
        box.addTextChangedListener(new SimpleWatcher(this::typed));
        box.setOnEditorActionListener((v, action, e) -> {
            // Done on the keyboard, or Enter on a hardware keyboard.
            boolean enter = e != null && e.getKeyCode() == KeyEvent.KEYCODE_ENTER;
            if (action == EditorInfo.IME_ACTION_DONE || enter) {
                if (e == null || e.getAction() == KeyEvent.ACTION_DOWN) doneTyping();
                return true;
            }
            return false;
        });
        box.setOnFocusChangeListener((v, focused) -> { if (!focused) commitTyped(); });
        if (minus != null) bindButton(minus, -1);
        if (plus != null) bindButton(plus, +1);
    }

    /** Extra checks on top of the range, with their own message. */
    NumberStepper check(Check c) { check = c; return this; }

    double value() { return value; }

    /** Shows a saved value without telling the listener. */
    void set(double v) {
        value = saved = round(v);
        show();
    }

    /** Saves what was typed (call from onPause) and closes the keyboard. */
    void commit() { doneTyping(); }

    /** Changes the value as if the driver picked it (a slider): shown, saved, reported. */
    void pick(double v) {
        doneTyping();
        accept(round(clamp(v)));
    }

    private void accept(double v) {
        value = v;
        show();
        hideError();
        if (v != saved) {
            saved = v;
            listener.onValue(v, true);
        }
    }

    private void show() {
        syncing = true;
        box.setText(Fmt.number(value, decimals));
        syncing = false;
    }

    private void bindButton(View b, int dir) {
        holdToRepeat(b, () -> nudge(b, dir));
    }

    /** A tap runs {@code step} once; holding runs it again and again until let go. Buttons sink while pressed. */
    @SuppressLint("ClickableViewAccessibility")
    static void holdToRepeat(View b, Runnable step) {
        Handler handler = new Handler(Looper.getMainLooper());
        Runnable repeat = new Runnable() {
            @Override public void run() {
                step.run();
                handler.postDelayed(this, REPEAT_MS);
            }
        };
        b.setOnClickListener(v -> step.run());
        b.setOnLongClickListener(v -> { handler.postDelayed(repeat, REPEAT_START_MS); return true; });
        b.setOnTouchListener((v, e) -> {
            int a = e.getActionMasked();
            if (a == MotionEvent.ACTION_DOWN) Motion.press(v, true);
            else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                handler.removeCallbacks(repeat);
                Motion.press(v, false);
            }
            return false;
        });
    }

    private void nudge(View b, int dir) {
        doneTyping();
        double next = round(clamp(value + dir * step));
        if (next == value) return;
        b.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
        accept(next);
        Motion.pulse(box);
    }

    private void typed() {
        if (syncing) return;
        double v = GasPrice.parse(box.getText().toString());
        String problem = problem(v);
        if (problem != null) {
            showError(problem);
            return;
        }
        hideError();
        value = v;
        listener.onValue(v, false);
    }

    private String problem(double v) {
        if (Double.isNaN(v)) return "Enter a number.";
        if (check != null) {
            String p = check.problem(v);
            if (p != null) return p;
        }
        if (v < min || v > max) return "Enter a number from " + Fmt.number(min, decimals) + " to " + Fmt.number(max, decimals) + ".";
        return null;
    }

    private void commitTyped() {
        double v = GasPrice.parse(box.getText().toString());
        if (problem(v) == null) {
            accept(round(v));
        } else {
            // Not a usable number: show the saved one again, and tell the screen.
            value = saved;
            show();
            hideError();
            listener.onValue(saved, false);
        }
    }

    private void doneTyping() {
        if (!box.hasFocus()) return;
        InputMethodManager imm = box.getContext().getSystemService(InputMethodManager.class);
        if (imm != null) imm.hideSoftInputFromWindow(box.getWindowToken(), 0);
        box.clearFocus();
    }

    private void showError(String text) {
        if (error == null) return;
        error.setText(text);
        error.setVisibility(View.VISIBLE);
    }

    private void hideError() {
        if (error != null) error.setVisibility(View.GONE);
    }

    private double clamp(double v) { return Math.max(min, Math.min(max, v)); }

    private double round(double v) {
        double f = Math.pow(10, decimals);
        return Math.round(v * f) / f;
    }
}
