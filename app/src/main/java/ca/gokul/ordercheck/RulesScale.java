package ca.gokul.ordercheck;

/**
 * The $/km scale on the Rules screen: red under "decline", amber up to "accept", green after.
 * Pure Java so it can be unit-tested.
 */
final class RulesScale {

    private RulesScale() { }

    /** The right end of the scale: room past "accept", in half dollars, at least $2/km. */
    static double end(double declineUnder, double acceptFrom) {
        double e = Math.max(Math.max(acceptFrom * 1.5, declineUnder + 1.0), 2.0);
        return Math.ceil(e * 2) / 2;
    }

    /** Where a $/km value sits on the scale, 0..1. */
    static float fraction(double perKm, double end) {
        return (float) Math.max(0, Math.min(1, perKm / end));
    }

    /** The $/km at a point on the scale, to 5 cents. */
    static double valueAt(float fraction, double end) {
        double v = Math.max(0, Math.min(1, fraction)) * end;
        return Math.round(v * 20) / 20.0;
    }

    /** The verdict for an offer at this $/km, going by the $/km rules only (not the minimum payout). */
    static Verdict at(double perKm, Rules r) {
        Rules perKmOnly = new Rules();
        perKmOnly.minPerKm = r.minPerKm;
        perKmOnly.goodPerKm = r.goodPerKm;
        perKmOnly.minPayout = 0;
        perKmOnly.litresPer100 = r.litresPer100;
        perKmOnly.gasPrice = r.gasPrice;
        return Verdict.of(Math.max(perKm, 0.001) * 10, 10, 0, perKmOnly);
    }
}
