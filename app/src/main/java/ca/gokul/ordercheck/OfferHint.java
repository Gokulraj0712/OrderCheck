package ca.gokul.ordercheck;

/**
 * One line under the verdict on the home screen: how far an offer is from the next verdict,
 * e.g. "$1.20 more and it's an Accept". Pure Java so it can be unit-tested.
 */
final class OfferHint {

    private OfferHint() { }

    static String of(Verdict v, Rules r) {
        switch (v.call) {
            case ACCEPT: {
                double above = v.payout - r.goodPerKm * v.km;
                return above >= 0.005 ? Fmt.money(above) + " above your Accept line" : "Right on your Accept line";
            }
            case OK:
                return Fmt.money(upToCent(r.goodPerKm * v.km - v.payout)) + " more and it's an Accept";
            default: {
                if (v.perKm >= r.minPerKm) {
                    return "Under your " + Fmt.money(r.minPayout) + " minimum payout";
                }
                double need = Math.max(r.minPerKm * v.km, r.minPayout) - v.payout;
                String next = r.goodPerKm <= r.minPerKm ? "an Accept" : "OK, barely";
                return Fmt.money(upToCent(need)) + " more and it's " + next;
            }
        }
    }

    /** Rounds up to the cent, so "$x more" is always enough. */
    private static double upToCent(double v) {
        return Math.max(0.01, Math.ceil(v * 100 - 1e-6) / 100);
    }
}
