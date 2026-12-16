package ca.gokul.ordercheck;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class OfferHintTest {

    private static Rules rules() {
        Rules r = new Rules();
        r.minPerKm = 1.00f;
        r.goodPerKm = 1.50f;
        r.minPayout = 0f;
        return r;
    }

    private static String hint(double payout, double km, Rules r) {
        return OfferHint.of(Verdict.of(payout, km, 0, r), r);
    }

    @Test public void okNeedsThisMuchForAccept() {
        assertEquals("$1.30 more and it's an Accept", hint(12.50, 9.2, rules())); // 9.2 x 1.50 = 13.80
    }

    @Test public void declineNeedsThisMuchForOk() {
        assertEquals("$2.00 more and it's OK, barely", hint(8.00, 10, rules()));
    }

    @Test public void declineRoundsUpToTheCent() {
        assertEquals("$0.01 more and it's OK, barely", hint(9.999, 10, rules()));
    }

    @Test public void acceptShowsTheMargin() {
        assertEquals("$5.00 above your Accept line", hint(20, 10, rules()));
        assertEquals("Right on your Accept line", hint(15, 10, rules()));
    }

    @Test public void minimumPayout() {
        Rules r = rules();
        r.minPayout = 6f;
        assertEquals("Under your $6.00 minimum payout", hint(5, 2, r));       // $2.50/km but too small
        assertEquals("$1.00 more and it's OK, barely", hint(5, 6, r));        // needs $6 for both rules
    }

    @Test public void noOkBandMeansNextIsAccept() {
        Rules r = rules();
        r.goodPerKm = 1.00f;
        assertEquals("$2.00 more and it's an Accept", hint(8, 10, r));
    }
}
