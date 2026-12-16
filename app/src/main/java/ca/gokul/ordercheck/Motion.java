package ca.gokul.ordercheck;

import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;

/** The small bits of motion every screen shares. */
final class Motion {

    private Motion() { }

    /** Cards rise and fade in one after another when a screen opens. */
    static void riseIn(View... views) {
        int i = 0;
        for (View v : views) {
            if (v == null) continue;
            float dy = 18 * v.getResources().getDisplayMetrics().density;
            v.setAlpha(0f);
            v.setTranslationY(dy);
            v.animate().alpha(1f).translationY(0).setStartDelay(50L * i++).setDuration(280)
                    .setInterpolator(new DecelerateInterpolator()).start();
        }
    }

    /** A quick grow-and-settle when a number changes. */
    static void pulse(View v) {
        v.animate().cancel();
        v.setScaleX(1.06f);
        v.setScaleY(1.06f);
        v.animate().scaleX(1f).scaleY(1f).setStartDelay(0).setDuration(160).start();
    }

    /** A card popping in with a little overshoot (the verdict). */
    static void pop(View v) {
        v.animate().cancel();
        v.setAlpha(0.4f);
        v.setScaleX(0.94f);
        v.setScaleY(0.94f);
        v.animate().alpha(1f).scaleX(1f).scaleY(1f).setStartDelay(0).setDuration(260)
                .setInterpolator(new OvershootInterpolator(1.6f)).start();
    }

    /** Buttons sink under the finger. */
    static void press(View v, boolean down) {
        float s = down ? 0.92f : 1f;
        v.animate().scaleX(s).scaleY(s).setStartDelay(0).setDuration(down ? 80 : 120).start();
    }
}
