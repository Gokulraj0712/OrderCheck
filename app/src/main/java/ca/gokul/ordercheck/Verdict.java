package ca.gokul.ordercheck;

import java.util.Locale;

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
            case ACCEPT: return "ACCEPT";
            case OK: return "OK, BARELY";
            default: return "DECLINE";
        }
    }

    public int color() {
        switch (call) {
            case ACCEPT: return 0xFF1F8A4C;
            case OK: return 0xFFB7791F;
            default: return 0xFFC0362C;
        }
    }

    public String summary() {
        String s = String.format(Locale.CANADA, "$%.2f/km · $%.2f for %.1f km · gas $%.2f · left $%.2f",
                perKm, payout, km, gas, profit);
        if (perHour >= 0) s += String.format(Locale.CANADA, " · $%.0f/hr", perHour);
        return s;
    }
}
