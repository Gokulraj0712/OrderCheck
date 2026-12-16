package ca.gokul.ordercheck;

/**
 * The user's accept/decline rules and car costs. Pure Java so Verdict can be
 * unit-tested; Prefs loads and saves them on the phone.
 */
public final class Rules {
    public static final float DEFAULT_MIN_PER_KM = 1.00f;
    public static final float DEFAULT_GOOD_PER_KM = 1.50f;
    public static final float DEFAULT_LITRES_PER_100 = 12.5f;
    public static final float DEFAULT_GAS_PRICE = 1.40f;
    public static final float DEFAULT_MIN_PAYOUT = 0.0f;

    public float minPerKm = DEFAULT_MIN_PER_KM;         // below this: decline
    public float goodPerKm = DEFAULT_GOOD_PER_KM;       // at or above this: easy accept
    public float litresPer100 = DEFAULT_LITRES_PER_100; // replaced by the car picked on the registration screen
    public float gasPrice = DEFAULT_GAS_PRICE;          // $ per litre
    public float minPayout = DEFAULT_MIN_PAYOUT;        // minimum payout acceptable

    public float gasPerKm() {
        return litresPer100 / 100f * gasPrice;
    }
}
