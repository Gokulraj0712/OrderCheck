package ca.gokul.ordercheck;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import java.util.Arrays;

import org.junit.Test;

/** Offer card text below is made up. Never paste real card text, addresses or names here. */
public class OfferParserTest {

    private static final double D = 0.001;

    private static OfferParser.Offer parse(String... lines) {
        return OfferParser.parse(Arrays.asList(lines));
    }

    private static void assertOffer(OfferParser.Offer o, double payout, double km, double minutes) {
        assertNotNull("expected an offer", o);
        assertEquals("payout", payout, o.payout, D);
        assertEquals("km", km, o.km, D);
        assertEquals("minutes", minutes, o.minutes, D);
    }

    // ---------- layouts ----------

    @Test public void classicCard_totalLineWins() {
        assertOffer(parse("Delivery", "$8.45", "Includes expected tip",
                "27 min (9.8 km) total", "Pickup", "2.1 km", "Dropoff", "7.7 km", "Accept"),
                8.45, 9.8, 27);
    }

    @Test public void newerCard_bareDistanceAndTime() {
        assertOffer(parse("Delivery", "Sample Diner", "$6.26", "includes expected tip", "21 min", "6.3 km"),
                6.26, 6.3, 21);
    }

    @Test public void eventTextOnly_singleLine() {
        assertOffer(parse("Delivery $7.10 includes expected tip 18 min 5.0 km"), 7.10, 5.0, 18);
    }

    // ---------- distance legs ----------

    @Test public void labelledLegsWithoutTotal_areAddedUp() {
        assertOffer(parse("Delivery", "$9.00", "Pickup 2.1 km", "Dropoff 7.7 km", "Accept"),
                9.00, 9.8, 0);
    }

    @Test public void labelOnLineBefore_countsAsLeg() {
        assertOffer(parse("Delivery", "$9.00", "Pick up", "2.5 km", "Drop-off", "4.0 km", "Accept"),
                9.00, 6.5, 0);
    }

    @Test public void legMinutes_areAddedUp() {
        assertOffer(parse("Delivery", "$9.00", "Pickup 6 min (2.0 km)", "Drop off 14 min (5.0 km)"),
                9.00, 7.0, 20);
    }

    @Test public void legsPlusUnlabelledTotal_usesTotal() {
        // 2.1 + 4.2 = 6.3: the biggest value is the sum of the rest, so it is the total.
        assertOffer(parse("Delivery", "$8.00", "Pickup 2.1 km", "Dropoff 4.2 km", "6.3 km", "Accept"),
                8.00, 6.3, 0);
    }

    @Test public void oneLabelledLeg_usesBiggestValue() {
        // Only "how far to the restaurant" is labelled; the bare 6.3 km is the trip.
        assertOffer(parse("Delivery", "$6.26", "Pickup 1.2 km away", "21 min", "6.3 km"),
                6.26, 6.3, 21);
    }

    @Test public void unlabelledValues_useBiggest() {
        assertOffer(parse("Delivery", "$6.26", "21 min", "1.5 km", "6.3 km"), 6.26, 6.3, 21);
    }

    // ---------- units and number formats ----------

    @Test public void miles_areConvertedToKm() {
        assertOffer(parse("Delivery", "$10.00", "25 min (5.0 mi) total"), 10.00, 8.04672, 25);
    }

    @Test public void kmPreferredOverMiles() {
        assertOffer(parse("Delivery", "$10.00", "5.0 km", "3.1 mi", "Accept"), 10.00, 5.0, 0);
    }

    @Test public void commaDecimals() {
        assertOffer(parse("Delivery", "$8,45", "21 min", "6,3 km"), 8.45, 6.3, 21);
    }

    @Test public void canadianDollarPrefix() {
        assertOffer(parse("Delivery", "CA$12.40", "30 min", "9.0 km"), 12.40, 9.0, 30);
    }

    @Test public void kmWithoutSpace() {
        assertOffer(parse("Delivery", "$5.00", "12min", "4.2km"), 5.00, 4.2, 12);
    }

    @Test public void wholeDollarPayout() {
        assertOffer(parse("Delivery", "$9", "20 min", "6 km"), 9.0, 6.0, 20);
    }

    // ---------- payout ----------

    @Test public void payout_isLargestPlainAmount() {
        assertOffer(parse("Delivery", "$4.50 base", "$2.00 tip", "$6.50", "20 min", "6.0 km"),
                6.50, 6.0, 20);
    }

    @Test public void payout_ignoresPlusBonus() {
        assertOffer(parse("Delivery", "$6.00", "+$12.00 boost", "20 min", "6.0 km"), 6.00, 6.0, 20);
    }

    @Test public void payout_ignoresAmountsOf300OrMore() {
        assertOffer(parse("Delivery", "$7.25", "$450.00 this week", "20 min", "6.0 km"), 7.25, 6.0, 20);
    }

    // ---------- not an offer ----------

    @Test public void noOfferWords_returnsNull() {
        assertNull(parse("Good evening", "$8.00", "Earnings"));
    }

    @Test public void noAmount_returnsNull() {
        assertNull(parse("Delivery", "21 min", "6.3 km"));
    }

    @Test public void noDistance_returnsNull() {
        assertNull(parse("Delivery", "$6.26", "21 min"));
    }

    @Test public void emptyScreen_returnsNull() {
        assertNull(parse());
    }

    @Test public void missingTime_isZeroWhenButtonShows() {
        assertOffer(parse("Delivery", "$6.26", "6.3 km", "Accept"), 6.26, 6.3, 0);
    }

    // ---------- telling offers from other screens ----------

    @Test public void amountAndDistanceWithoutTimeOrButton_isNotAnOffer() {
        // Trip history: "Delivery", an amount and a distance, but no time and no button.
        assertNull(parse("Trip history", "Delivery", "7:42 PM", "$8.45", "6.3 km"));
    }

    @Test public void numbersFarApart_isNotAnOffer() {
        assertNull(parse("$45.20", "Today", "a", "b", "c", "d", "e", "f", "g", "Online 21 min", "6.3 km"));
    }

    @Test public void earningsPillBehindCard_isNotThePayout() {
        // Today's earnings on the map are bigger than the offer: the card's amount wins.
        assertOffer(parse("$45.20", "Today's earnings", "a", "b", "c", "d", "e", "f",
                        "Delivery", "$6.26", "includes expected tip", "21 min", "6.3 km"),
                6.26, 6.3, 21);
    }

    @Test public void button_allowsNumbersFarApart() {
        assertOffer(parse("$9.50", "a", "b", "c", "d", "e", "f", "g", "21 min", "6.3 km", "Accept"),
                9.50, 6.3, 21);
    }

    @Test public void matchButton_counts() {
        assertOffer(parse("$9.50", "6.3 km", "Match"), 9.50, 6.3, 0);
    }

    @Test public void acceptanceRate_isNotAButton() {
        assertNull(parse("Acceptance rate 92%", "$9.50", "6.3 km"));
    }

    // ---------- signature ----------

    @Test public void signature_isStableForSameOffer() {
        OfferParser.Offer a = parse("Delivery", "$6.26", "21 min", "6.3 km");
        OfferParser.Offer b = parse("Delivery", "Another line", "$6.26", "21 min", "6.3 km");
        assertEquals("6.26|6.30|21", a.signature());
        assertEquals(a.signature(), b.signature());
    }

    // ---------- several offers on one screen ----------

    private static java.util.List<OfferParser.Offer> all(String... lines) {
        return OfferParser.parseAll(Arrays.asList(lines));
    }

    @Test public void parseAll_twoNewerCards() {
        java.util.List<OfferParser.Offer> o = all("Earnings today", "$84.20",
                "Sample Diner", "$6.26", "includes expected tip", "21 min", "6.3 km", "Accept",
                "Sample Cafe", "$9.10", "includes expected tip", "28 min", "11.2 km", "Accept");
        assertEquals(2, o.size());
        assertOffer(o.get(0), 6.26, 6.3, 21);
        assertOffer(o.get(1), 9.10, 11.2, 28);
    }

    @Test public void parseAll_threeClassicCards_eachUsesItsOwnTotal() {
        java.util.List<OfferParser.Offer> o = all(
                "$8.45", "27 min (9.8 km) total", "Pickup", "2.1 km", "Dropoff", "7.7 km", "Accept",
                "$12.00", "31 min (12.4 km) total", "Pickup", "3.0 km", "Dropoff", "9.4 km", "Accept",
                "$5.10", "15 min (4.0 km) total", "Accept");
        assertEquals(3, o.size());
        assertOffer(o.get(0), 8.45, 9.8, 27);
        assertOffer(o.get(1), 12.00, 12.4, 31);
        assertOffer(o.get(2), 5.10, 4.0, 15);
    }

    @Test public void parseAll_tipLineInOneCard_staysOneOffer() {
        java.util.List<OfferParser.Offer> o = all("$8.45", "27 min (9.8 km) total",
                "Includes $2.00 tip", "Pickup", "2.1 km", "Dropoff", "7.7 km", "Accept");
        assertEquals(1, o.size());
        assertOffer(o.get(0), 8.45, 9.8, 27);
    }

    @Test public void parseAll_cardReadTwice_isOneOffer() {
        // A container's description repeats its children's text.
        java.util.List<OfferParser.Offer> o = all("Offer $6.26, 21 min, 6.3 km",
                "$6.26", "includes expected tip", "21 min", "6.3 km", "Accept");
        assertEquals(1, o.size());
        assertOffer(o.get(0), 6.26, 6.3, 21);
    }

    @Test public void parseAll_tipAmountsInSeveralCards() {
        java.util.List<OfferParser.Offer> o = all(
                "$7.40", "Includes $1.50 tip", "18 min", "5.2 km", "Accept",
                "$10.25", "Includes $3.00 tip", "26 min", "9.9 km", "Accept");
        assertEquals(2, o.size());
        assertOffer(o.get(0), 7.40, 5.2, 18);
        assertOffer(o.get(1), 10.25, 9.9, 26);
    }

    @Test public void parseAll_noOffer_isEmpty() {
        assertEquals(0, all("Earnings", "$84.20", "Trips", "12.4 km").size());
    }

    @Test public void key_ignoresMinutes() {
        assertEquals(parse("$6.26", "21 min", "6.3 km", "Accept").key(),
                parse("$6.26", "22 min", "6.3 km", "Accept").key());
    }

    // ---------- other gig apps (made-up text in the shape of each app's card) ----------

    private static final double MI = 1.609344;

    @Test public void lyft_milesAndPickupLeg() {
        assertOffer(parse("Lyft", "$14.20", "est. 24 min · 9.6 mi", "Pickup 4 min (1.1 mi)", "Accept"),
                14.20, 9.6 * MI, 24);
    }

    @Test public void doordash_guaranteedMilesNoMinutes() {
        assertOffer(parse("$7.50", "Guaranteed (incl. tips)", "4.2 mi", "Deliver by 12:30 PM", "Accept", "Decline"),
                7.50, 4.2 * MI, 0);
    }

    @Test public void doordash_km() {
        assertOffer(parse("$9.25", "Guaranteed (incl. tips)", "6.8 km", "Deliver by 7:45 PM", "Accept"),
                9.25, 6.8, 0);
    }

    @Test public void instacart_batchWithHoursAndPeakPay() {
        assertOffer(parse("$24.80", "Batch earnings", "Peak pay $2.00", "1 hr 5 min", "12.3 km",
                "Shop and deliver · 18 items", "Accept batch"),
                24.80, 12.3, 65);
    }

    @Test public void hopp_minutesAndKmOnOneLine() {
        assertOffer(parse("Hopp", "$11.60", "14 min · 7.9 km", "Accept"), 11.60, 7.9, 14);
    }

    @Test public void skip_estimatedMinutes() {
        assertOffer(parse("$8.15", "Est. 22 min", "5.4 km", "Accept"), 8.15, 5.4, 22);
    }

    @Test public void hourlyRate_isNotThePayout() {
        assertOffer(parse("$12.00", "$32.40/hr est.", "22 min", "8.0 km", "Accept"), 12.00, 8.0, 22);
        assertOffer(parse("$12.00", "$32.40 / hr", "22 min", "8.0 km", "Accept"), 12.00, 8.0, 22);
    }

    @Test public void hours_becomeMinutes() {
        assertEquals(Arrays.asList("65 min", "120 min · 30 km", "90 min", "$32.40/hr"),
                OfferParser.normalize(Arrays.asList("1 hr 5 min", "2 hr · 30 km", "1h 30min", "$32.40/hr")));
    }

    @Test public void parseAll_twoInstacartBatches() {
        java.util.List<OfferParser.Offer> o = all(
                "$24.80", "Batch earnings", "1 hr 5 min", "12.3 km", "Accept batch",
                "$16.40", "Batch earnings", "45 min", "7.1 km", "Accept batch");
        assertEquals(2, o.size());
        assertOffer(o.get(0), 24.80, 12.3, 65);
        assertOffer(o.get(1), 16.40, 7.1, 45);
    }

    @Test public void parseAll_twoDoorDashCards_noMinutes() {
        java.util.List<OfferParser.Offer> o = all(
                "$9.25", "Guaranteed (incl. tips)", "6.8 km", "Deliver by 7:45 PM", "Accept",
                "$13.40", "Guaranteed (incl. tips)", "7.1 km", "Deliver by 8:10 PM", "Accept");
        assertEquals(2, o.size());
        assertOffer(o.get(0), 9.25, 6.8, 0);
        assertOffer(o.get(1), 13.40, 7.1, 0);
    }
}
