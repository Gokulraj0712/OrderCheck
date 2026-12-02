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
 * If Uber changes its wording, open the app's "Last screen read" box,
 * see what it captured, and adjust the patterns below.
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
    
    // Crucial fix: The screen recording shows a large "Accept" button, but it might not be read as text 
    // depending on how Uber structures the node tree. We need to be more lenient.
    // The text on the video is exactly:
    // Delivery
    // (some text)
    // $6.26
    // includes expected tip
    // 21 min
    // 6.3 km
    // We should trigger if we see "Delivery" or "trip" or "min".
    private static final Pattern OFFER_WORDS = Pattern.compile("\\b(accept|match|tap to accept|delivery|trip|min|km)\\b", Pattern.CASE_INSENSITIVE);

    private OfferParser() {}

    /** Returns null when the screen doesn't look like a delivery offer. */
    public static Offer parse(List<String> lines) {
        StringBuilder all = new StringBuilder();
        for (String l : lines) all.append(l).append('\n');
        String text = all.toString();

        if (!OFFER_WORDS.matcher(text).find()) return null;

        // Payout: the largest plain $ amount on the card (the headline total).
        double payout = 0;
        Matcher m = MONEY.matcher(text);
        while (m.find()) {
            double v = num(m.group(1));
            if (v > payout && v < 300) payout = v;
        }
        if (payout <= 0) return null;

        double km = pickTotal(lines, KM, 1.0);
        if (km <= 0) km = pickTotal(lines, MI, 1.609344);
        if (km <= 0) return null;

        double minutes = pickTotal(lines, MIN, 1.0);
        return new Offer(payout, km, minutes);
    }

    /**
     * If a line says "total", use its value. If there's one value, use it.
     * Otherwise add them up (pickup leg + drop-off leg), unless the biggest one
     * already equals the sum of the rest (then it's the total).
     */
    private static double pickTotal(List<String> lines, Pattern p, double scale) {
        List<Double> values = new ArrayList<>();
        for (String line : lines) {
            Matcher m = p.matcher(line);
            boolean isTotal = line.toLowerCase(Locale.ROOT).contains("total");
            while (m.find()) {
                double v = num(m.group(1)) * scale;
                if (isTotal) return v;
                values.add(v);
            }
        }
        if (values.isEmpty()) return 0;
        if (values.size() == 1) return values.get(0);
        double sum = 0, max = 0;
        for (double v : values) { sum += v; max = Math.max(max, v); }
        if (Math.abs((sum - max) - max) < 0.15) return max;
        // In the new layout, it just says "6.3 km", it doesn't say "total". 
        // We should just return the maximum value found.
        return max;
    }

    private static double num(String s) {
        try { return Double.parseDouble(s.replace(',', '.')); }
        catch (NumberFormatException e) { return 0; }
    }
}
