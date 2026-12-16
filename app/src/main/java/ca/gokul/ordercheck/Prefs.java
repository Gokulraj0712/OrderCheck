package ca.gokul.ordercheck;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Everything Order Check saves on the phone, in one SharedPreferences file.
 * Keep the key names: changing one loses that setting for existing installs.
 */
final class Prefs {
    static final String FILE = "order_check";

    // What the offer reader saw last, for the "Last screen read" screen.
    static final String KEY_LAST_TEXT = "lastScreenText";
    static final String KEY_LAST_RESULT = "lastResult";
    static final String KEY_LAST_TIME = "lastReadAt";
    // Where the driver dragged the bubble.
    static final String KEY_BUBBLE_Y = "bubbleY";
    /** When the gas price was last changed on the Gas price screen (ms), 0 if never. */
    static final String KEY_GAS_TIME = "gasPriceAt";

    private Prefs() {}

    static SharedPreferences get(Context c) {
        return c.getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    static Rules loadRules(Context c) {
        SharedPreferences p = get(c);
        Rules r = new Rules();
        r.minPerKm = p.getFloat("minPerKm", r.minPerKm);
        r.goodPerKm = p.getFloat("goodPerKm", r.goodPerKm);
        r.litresPer100 = p.getFloat("litresPer100", r.litresPer100);
        r.gasPrice = p.getFloat("gasPrice", r.gasPrice);
        r.minPayout = p.getFloat("minPayout", r.minPayout);
        return r;
    }

    static void saveRules(Context c, Rules r) {
        get(c).edit()
                .putFloat("minPerKm", r.minPerKm)
                .putFloat("goodPerKm", r.goodPerKm)
                .putFloat("litresPer100", r.litresPer100)
                .putFloat("gasPrice", r.gasPrice)
                .putFloat("minPayout", r.minPayout)
                .apply();
    }
}
