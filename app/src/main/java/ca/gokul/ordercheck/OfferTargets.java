package ca.gokul.ordercheck;

/**
 * What it takes, before the whole offer is typed: for a trip of so many km, the payouts that
 * make it OK or an Accept; for a payout, how far you can drive for each verdict. Rounded the
 * safe way (payouts up to the cent, km down to 0.1), so the verdict holds at the number shown.
 * Pure Java so it can be unit-tested.
 */
final class OfferTargets {

    private OfferTargets() { }

    /** The lowest payout that isn't a Decline for this trip. */
    static double okFrom(double km, Rules r) {
        return upToCent(Math.max(r.minPerKm * km, r.minPayout));
    }

    /** The lowest payout that's an Accept for this trip. */
    static double acceptFrom(double km, Rules r) {
        return Math.max(okFrom(km, r), upToCent(Math.max(r.goodPerKm * km, r.minPayout)));
    }

    /** Whether there's an OK band between Decline and Accept at all. */
    static boolean hasOk(Rules r) {
        return r.goodPerKm > r.minPerKm;
    }

    /** The longest trip that's still an Accept for this payout; 0 if it's under the minimum payout. */
    static double acceptUpTo(double payout, Rules r) {
        if (payout < r.minPayout || r.goodPerKm <= 0) return 0;
        return downToTenth(payout / r.goodPerKm);
    }

    /**
     * The longest trip that isn't a Decline for this payout; 0 if it's under the minimum payout,
     * -1 if any distance is fine (no minimum $/km).
     */
    static double okUpTo(double payout, Rules r) {
        if (payout < r.minPayout) return 0;
        if (r.minPerKm <= 0) return -1;
        return Math.max(acceptUpTo(payout, r), downToTenth(payout / r.minPerKm));
    }

    private static double upToCent(double v) {
        return Math.ceil(v * 100 - 1e-6) / 100;
    }

    private static double downToTenth(double v) {
        return Math.floor(v * 10 + 1e-6) / 10;
    }
}
