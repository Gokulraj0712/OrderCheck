package ca.gokul.ordercheck;

import android.content.Context;
import android.content.SharedPreferences;

/** The user's accept/decline rules and car costs, stored on the phone. */
public final class Rules {
    static final String PREFS = "order_check";

    public float minPerKm = 1.00f;     // below this: decline
    public float goodPerKm = 1.50f;    // at or above this: easy accept
    public float litresPer100 = 12.5f; // replaced by the car picked on the registration screen
    public float gasPrice = 1.40f;     // $ per litre
    public float minPayout = 0.0f;     // Minimum payout acceptable

    public static Rules load(Context c) {
        SharedPreferences p = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        Rules r = new Rules();
        r.minPerKm = p.getFloat("minPerKm", r.minPerKm);
        r.goodPerKm = p.getFloat("goodPerKm", r.goodPerKm);
        r.litresPer100 = p.getFloat("litresPer100", r.litresPer100);
        r.gasPrice = p.getFloat("gasPrice", r.gasPrice);
        r.minPayout = p.getFloat("minPayout", r.minPayout);
        return r;
    }

    public void save(Context c) {
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putFloat("minPerKm", minPerKm)
                .putFloat("goodPerKm", goodPerKm)
                .putFloat("litresPer100", litresPer100)
                .putFloat("gasPrice", gasPrice)
                .putFloat("minPayout", minPayout)
                .apply();
    }

    public float gasPerKm() {
        return litresPer100 / 100f * gasPrice;
    }
}
