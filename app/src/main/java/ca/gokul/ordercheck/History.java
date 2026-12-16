package ca.gokul.ordercheck;

import java.util.ArrayList;
import java.util.List;

/**
 * The offers the bubble showed, newest first, for the History screen. Only numbers and the
 * time are kept: never names, addresses or screen text. Pure Java so it can be unit-tested;
 * {@link Prefs} stores the encoded text.
 */
final class History {

    /** The most offers kept; the oldest go first. */
    static final int MAX = 500;
    /** The same offer (payout and km) read again within this time is not a new entry. */
    static final long SAME_OFFER_MS = 10 * 60_000L;

    private History() { }

    /** One offer as it was judged when it showed, with the rules of that moment. */
    static final class Entry {
        final long at;
        final double payout, km, minutes, perKm, gas, profit, perHour;
        final Verdict.Call call;
        /** The gig app's package (see {@link GigApps}); "" if not known. */
        final String app;

        Entry(long at, double payout, double km, double minutes, Verdict.Call call,
              double perKm, double gas, double profit, double perHour, String app) {
            this.at = at; this.payout = payout; this.km = km; this.minutes = minutes; this.call = call;
            this.perKm = perKm; this.gas = gas; this.profit = profit; this.perHour = perHour;
            this.app = app == null ? "" : app;
        }

        static Entry of(long at, Verdict v, String app) {
            return new Entry(at, v.payout, v.km, v.minutes, v.call, v.perKm, v.gas, v.profit, v.perHour, app);
        }

        /** Same as {@link OfferParser.Offer#key()} (payout and km), plus the app. */
        String key() {
            return app + "|" + Fmt.number(payout, 2) + "|" + Fmt.number(km, 1);
        }

        String encode() {
            return at + ";" + payout + ";" + km + ";" + minutes + ";" + call.name() + ";"
                    + perKm + ";" + gas + ";" + profit + ";" + perHour + ";" + app;
        }

        /** Null for a line that isn't an entry. The app (10th field) may be missing. */
        static Entry decode(String line) {
            String[] f = line.split(";", -1);
            if (f.length != 9 && f.length != 10) return null;
            try {
                return new Entry(Long.parseLong(f[0]), Double.parseDouble(f[1]), Double.parseDouble(f[2]),
                        Double.parseDouble(f[3]), Verdict.Call.valueOf(f[4]), Double.parseDouble(f[5]),
                        Double.parseDouble(f[6]), Double.parseDouble(f[7]), Double.parseDouble(f[8]),
                        f.length == 10 ? f[9] : "");
            } catch (IllegalArgumentException e) {
                return null;
            }
        }
    }

    static List<Entry> decode(String text) {
        List<Entry> out = new ArrayList<>();
        if (text == null || text.isEmpty()) return out;
        for (String line : text.split("\n")) {
            Entry e = Entry.decode(line.trim());
            if (e != null) out.add(e);
        }
        return out;
    }

    static String encode(List<Entry> list) {
        StringBuilder sb = new StringBuilder();
        for (Entry e : list) sb.append(e.encode()).append('\n');
        return sb.toString();
    }

    /**
     * Puts the entry first, unless the same offer was added in the last {@link #SAME_OFFER_MS}.
     * Keeps at most {@link #MAX}. Returns whether it was added.
     */
    static boolean add(List<Entry> list, Entry e) {
        for (Entry old : list) {
            if (e.at - old.at > SAME_OFFER_MS) break; // newest first: the rest are older
            if (old.key().equals(e.key())) return false;
        }
        list.add(0, e);
        while (list.size() > MAX) list.remove(list.size() - 1);
        return true;
    }

    /** The entries at or after {@code from} (ms). */
    static List<Entry> since(List<Entry> list, long from) {
        List<Entry> out = new ArrayList<>();
        for (Entry e : list) if (e.at >= from) out.add(e);
        return out;
    }

    /** Counts and averages for the top of the History screen. */
    static final class Summary {
        int count, accept, ok, decline;
        /** Averages over all the entries; 0 when there are none. */
        double avgPerKm, avgPayout, totalKm;
    }

    static Summary summarize(List<Entry> list) {
        Summary s = new Summary();
        double payout = 0;
        for (Entry e : list) {
            s.count++;
            if (e.call == Verdict.Call.ACCEPT) s.accept++;
            else if (e.call == Verdict.Call.OK) s.ok++;
            else s.decline++;
            payout += e.payout;
            s.totalKm += e.km;
        }
        if (s.count > 0) {
            s.avgPayout = payout / s.count;
            s.avgPerKm = s.totalKm > 0 ? payout / s.totalKm : 0;
        }
        return s;
    }
}
