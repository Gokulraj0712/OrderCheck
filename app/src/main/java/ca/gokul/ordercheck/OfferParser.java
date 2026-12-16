package ca.gokul.ordercheck;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pulls payout, distance and time out of the text on an Uber Driver offer card.
 * Pure Java so it can be unit-tested off the phone.
 *
 * Typical card text (wording varies by version and region):
 *   "$8.45"  "Includes expected tip"  "27 min (9.8 km) total"
 *   "Pickup ... 2.1 km"  "Dropoff ... 7.7 km"  "Accept" / "Match"
 * If Uber changes its wording, open the app's "Last screen read" screen (side menu),
 * see what it captured, add a test with made-up text in the same shape, and adjust
 * the patterns below.
 */
public final class OfferParser {

    public static final class Offer {
        public final double payout, km, minutes;
        Offer(double payout, double km, double minutes) {
            this.payout = payout; this.km = km; this.minutes = minutes;
        }
        public String signature() {
            return String.format(Locale.ROOT, "%.2f|%.2f|%.0f", payout, km, minutes);
        }
    }

    private static final Pattern MONEY = Pattern.compile("(?<![+\\d.])(?:CA)?\\$\\s?(\\d{1,3}(?:[.,]\\d{1,2})?)");
    // Some regions use mi, some km. The screen recording shows "6.3 km".
    private static final Pattern KM = Pattern.compile("(\\d{1,3}(?:[.,]\\d{1,2})?)\\s?km\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern MI = Pattern.compile("(\\d{1,3}(?:[.,]\\d{1,2})?)\\s?mi\\b", Pattern.CASE_INSENSITIVE);
    // Time format in the recording is "21 min"
    private static final Pattern MIN = Pattern.compile("(\\d{1,3})\\s?min", Pattern.CASE_INSENSITIVE);

    // A pickup or drop-off leg: "Pickup", "Pick up", "Dropoff", "Drop-off", "Drop off".
    private static final Pattern LEG = Pattern.compile("\\b(pick[\\s-]?up|drop[\\s-]?off)\\b", Pattern.CASE_INSENSITIVE);

    // The offer's buttons. Not always readable: the newer card's big Accept button can
    // be missing from the node tree, so a card can also be recognised by its numbers.
    private static final Pattern OFFER_BUTTON = Pattern.compile("\\b(accept|match)\\b", Pattern.CASE_INSENSITIVE);

    /**
     * How many lines apart the payout, distance and time may be and still count as one
     * offer card. The newer card has them 1 to 3 lines apart:
     *   "$6.26"  "includes expected tip"  "21 min"  "6.3 km"
     */
    static final int CARD_LINES = 6;

    private OfferParser() {}

    /**
     * Returns null when the screen doesn't look like a delivery offer.
     *
     * A screen counts as an offer when it has an Accept / Match button, or when a $
     * amount, a distance and a time sit within {@link #CARD_LINES} lines of each other.
     * A $ amount and a distance alone (an earnings or trip history screen) is not enough.
     */
    public static Offer parse(List<String> lines) {
        StringBuilder all = new StringBuilder();
        for (String l : lines) all.append(l).append('\n');
        boolean hasButton = OFFER_BUTTON.matcher(all).find();

        List<Integer> distLines = linesWith(lines, KM, MI);
        List<Integer> minLines = linesWith(lines, MIN);

        // Payout: the largest plain $ amount on the card. Amounts near the distance (and,
        // without a button, near the time too) are the card; others, like today's earnings
        // on the map behind it, are only used when a button shows it's an offer.
        double payout = 0, anyPayout = 0;
        for (int i = 0; i < lines.size(); i++) {
            Matcher m = MONEY.matcher(lines.get(i));
            boolean onCard = near(i, distLines) && (hasButton || near(i, minLines));
            while (m.find()) {
                double v = num(m.group(1));
                if (v <= 0 || v >= 300) continue;
                anyPayout = Math.max(anyPayout, v);
                if (onCard) payout = Math.max(payout, v);
            }
        }
        if (payout <= 0 && hasButton) payout = anyPayout;
        if (payout <= 0) return null;

        double km = pickTotal(lines, KM, 1.0);
        if (km <= 0) km = pickTotal(lines, MI, 1.609344);
        if (km <= 0) return null;

        double minutes = pickTotal(lines, MIN, 1.0);
        return new Offer(payout, km, minutes);
    }

    /**
     * Picks the trip total from all the values on the card:
     * 1. A line that says "total" wins.
     * 2. One value: use it.
     * 3. The biggest value equals the sum of the rest: it's the total.
     * 4. Two or more values labelled pickup / drop-off (on their line or the line
     *    just before): add those legs up.
     * 5. Otherwise use the biggest value. The newer layout shows a bare "6.3 km"
     *    with no "total", next to other unlabelled numbers.
     */
    private static double pickTotal(List<String> lines, Pattern p, double scale) {
        List<Double> values = new ArrayList<>();
        double legSum = 0;
        int legs = 0;
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            Matcher m = p.matcher(line);
            boolean isTotal = line.toLowerCase(Locale.ROOT).contains("total");
            boolean isLeg = LEG.matcher(line).find() || (i > 0 && LEG.matcher(lines.get(i - 1)).find());
            while (m.find()) {
                double v = num(m.group(1)) * scale;
                if (isTotal) return v;
                values.add(v);
                if (isLeg) { legSum += v; legs++; }
            }
        }
        if (values.isEmpty()) return 0;
        if (values.size() == 1) return values.get(0);
        double sum = 0, max = 0;
        for (double v : values) { sum += v; max = Math.max(max, v); }
        if (Math.abs((sum - max) - max) < 0.15) return max;
        if (legs >= 2) return legSum;
        return max;
    }

    /** Indexes of the lines that match any of the patterns. */
    private static List<Integer> linesWith(List<String> lines, Pattern... patterns) {
        List<Integer> out = new ArrayList<>();
        for (int i = 0; i < lines.size(); i++) {
            for (Pattern p : patterns) {
                if (p.matcher(lines.get(i)).find()) { out.add(i); break; }
            }
        }
        return out;
    }

    private static boolean near(int line, List<Integer> others) {
        for (int o : others) if (Math.abs(o - line) <= CARD_LINES) return true;
        return false;
    }

    private static double num(String s) {
        try { return Double.parseDouble(s.replace(',', '.')); }
        catch (NumberFormatException e) { return 0; }
    }
}
