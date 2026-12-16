package ca.gokul.ordercheck;

/**
 * The maths behind the Gas price screen: limits, the slider, the -/+ steps and reading
 * typed text. Pure Java so it can be unit-tested.
 */
final class GasPrice {

    /** A price outside this range ($/L) is a typo, and is not saved. */
    static final double MIN = 0.30, MAX = 5.00;
    /** The slider covers the usual pump prices, in steps of 1 cent. */
    static final double SLIDER_MIN = 0.50, SLIDER_MAX = 3.00;
    static final int SLIDER_STEPS = (int) Math.round((SLIDER_MAX - SLIDER_MIN) * 100);

    private GasPrice() { }

    static boolean valid(double price) {
        return price >= MIN && price <= MAX;
    }

    /** "1.459" or "1,459" as a price; NaN if it isn't a number. */
    static double parse(String text) {
        try {
            return Double.parseDouble(text.trim().replace(',', '.'));
        } catch (NumberFormatException e) {
            return Double.NaN;
        }
    }

    /** The slider position for a price, held at either end. */
    static int toSlider(double price) {
        long s = Math.round((price - SLIDER_MIN) * 100);
        return (int) Math.max(0, Math.min(SLIDER_STEPS, s));
    }

    static double fromSlider(int position) {
        return round3(SLIDER_MIN + position / 100.0);
    }

    /** The price moved by some cents (e.g. -1), kept within MIN..MAX. */
    static double step(double price, int cents) {
        return Math.max(MIN, Math.min(MAX, round3(price + cents / 100.0)));
    }

    /** Pump signs give a tenth of a cent: $1.459/L. */
    static double round3(double v) {
        return Math.round(v * 1000) / 1000.0;
    }
}
