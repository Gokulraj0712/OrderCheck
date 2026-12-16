package ca.gokul.ordercheck;

/** Works out $/km, gas and profit for one offer, and the accept/decline call. */
public final class Verdict {
    public enum Call { ACCEPT, OK, DECLINE }

    public final Call call;
    public final double payout, km, minutes, perKm, gas, profit, perHour;

    private Verdict(Call call, double payout, double km, double minutes,
                    double perKm, double gas, double profit, double perHour) {
        this.call = call; this.payout = payout; this.km = km; this.minutes = minutes;
        this.perKm = perKm; this.gas = gas; this.profit = profit; this.perHour = perHour;
    }

    /** @param minutes 0 or less when unknown */
    public static Verdict of(double payout, double km, double minutes, Rules r) {
        if (payout <= 0 || km <= 0) return null;
        double perKm = payout / km;
        double drivenKm = km;
        double gas = drivenKm * r.gasPerKm();
        double profit = payout - gas;
        double perHour = minutes > 0 ? profit / minutes * 60.0 : -1;
        Call call;
        if (payout < r.minPayout || perKm < r.minPerKm) call = Call.DECLINE;
        else if (perKm >= r.goodPerKm) call = Call.ACCEPT;
        else call = Call.OK;
        return new Verdict(call, payout, km, minutes, perKm, gas, profit, perHour);
    }

    public String label() {
        switch (call) {
            case ACCEPT: return "Accept";
            case OK: return "OK, barely";
            default: return "Decline";
        }
    }

    // Night drive colours, the same as res/values/colors.xml (verdict_*): keep both in step.

    /** The verdict's solid colour: the bubble and the home screen card. */
    public int color() {
        switch (call) {
            case ACCEPT: return 0xFF22C55E;
            case OK: return 0xFFF59E0B;
            default: return 0xFFEF4444;
        }
    }

    /** Dark text and icons that sit on {@link #color()}. */
    public int onColor() {
        switch (call) {
            case ACCEPT: return 0xFF04210F;
            case OK: return 0xFF2B1700;
            default: return 0xFF2A0505;
        }
    }

    /** The darker tiles for the numbers inside the verdict card (white text on them). */
    public int innerColor() {
        switch (call) {
            case ACCEPT: return 0xFF0A3A1C;
            case OK: return 0xFF5A3A06;
            default: return 0xFF6B1616;
        }
    }

    public String summary() {
        String s = Fmt.perKm(perKm) + " · " + Fmt.money(payout) + " for " + Fmt.km(km)
                + " · gas " + Fmt.money(gas) + " · left " + Fmt.money(profit);
        if (perHour >= 0) s += " · " + Fmt.perHour(perHour) + "/hr";
        return s;
    }
}
