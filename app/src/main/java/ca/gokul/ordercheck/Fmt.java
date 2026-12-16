package ca.gokul.ordercheck;

import java.util.Locale;

/**
 * Every number the app shows or puts in an input box, formatted one way: a "."
 * decimal point and no thousands separator, whatever the phone's language
 * (the input boxes only accept "." or ","). Pure Java so it can be unit-tested.
 */
public final class Fmt {
    /** Shown when a figure is unknown, like $/hour without a time. */
    public static final String UNKNOWN = "—";

    private Fmt() {}

    /** "$8.45" */
    public static String money(double v) {
        return String.format(Locale.ROOT, "$%.2f", v);
    }

    /** "$1.34/km" */
    public static String perKm(double v) {
        return money(v) + "/km";
    }

    /** "9.8 km" */
    public static String km(double v) {
        return String.format(Locale.ROOT, "%.1f km", v);
    }

    /** "27 min", or "—" when unknown (0 or less) */
    public static String minutes(double v) {
        return v > 0 ? String.format(Locale.ROOT, "%.0f min", v) : UNKNOWN;
    }

    /** "$28" (whole dollars), or "—" when unknown (less than 0) */
    public static String perHour(double v) {
        return v >= 0 ? String.format(Locale.ROOT, "$%.0f", v) : UNKNOWN;
    }

    /** A plain number for an input box: number(8.456, 1) is "8.5". */
    public static String number(double v, int decimals) {
        return String.format(Locale.ROOT, "%." + decimals + "f", v);
    }
}
