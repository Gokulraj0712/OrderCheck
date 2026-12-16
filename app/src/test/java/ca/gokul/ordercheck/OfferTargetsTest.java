package ca.gokul.ordercheck;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class OfferTargetsTest {

    private static final double D = 0.001;

    @Test public void payoutsForATrip_defaultRules() {
        Rules r = new Rules(); // Decline under $1.00/km, Accept from $1.50/km
        assertEquals(9.20, OfferTargets.okFrom(9.2, r), D);
        assertEquals(13.80, OfferTargets.acceptFrom(9.2, r), D);
        // The verdict holds at the numbers shown, and a cent less drops a level.
        assertEquals(Verdict.Call.OK, Verdict.of(9.20, 9.2, 0, r).call);
        assertEquals(Verdict.Call.DECLINE, Verdict.of(9.19, 9.2, 0, r).call);
        assertEquals(Verdict.Call.ACCEPT, Verdict.of(13.80, 9.2, 0, r).call);
        assertEquals(Verdict.Call.OK, Verdict.of(13.79, 9.2, 0, r).call);
    }

    @Test public void payoutsForATrip_roundUpToTheCent() {
        Rules r = new Rules();
        r.goodPerKm = 1.55f;
        double accept = OfferTargets.acceptFrom(6.3, r); // 9.765
        assertEquals(9.77, accept, D);
        assertEquals(Verdict.Call.ACCEPT, Verdict.of(accept, 6.3, 0, r).call);
    }

    @Test public void minimumPayoutRaisesBothLines() {
        Rules r = new Rules();
        r.minPayout = 5f;
        assertEquals(5.00, OfferTargets.okFrom(2.0, r), D);
        assertEquals(5.00, OfferTargets.acceptFrom(2.0, r), D);
        assertEquals(0, OfferTargets.acceptUpTo(4.99, r), D);
        assertEquals(0, OfferTargets.okUpTo(4.99, r), D);
    }

    @Test public void distancesForAPayout() {
        Rules r = new Rules();
        assertEquals(8.3, OfferTargets.acceptUpTo(12.50, r), D); // 8.33
        assertEquals(12.5, OfferTargets.okUpTo(12.50, r), D);
        assertEquals(Verdict.Call.ACCEPT, Verdict.of(12.50, 8.3, 0, r).call);
        assertEquals(Verdict.Call.OK, Verdict.of(12.50, 8.4, 0, r).call);
        assertEquals(Verdict.Call.OK, Verdict.of(12.50, 12.5, 0, r).call);
        assertEquals(Verdict.Call.DECLINE, Verdict.of(12.50, 12.6, 0, r).call);
    }

    @Test public void noMinimumPerKm_anyDistanceIsOk() {
        Rules r = new Rules();
        r.minPerKm = 0f;
        assertEquals(-1, OfferTargets.okUpTo(12.50, r), D);
    }

    @Test public void noOkBand_whenAcceptIsNotAboveDecline() {
        Rules r = new Rules();
        r.goodPerKm = 1.00f;
        assertFalse(OfferTargets.hasOk(r));
        assertTrue(OfferTargets.hasOk(new Rules()));
        assertEquals(OfferTargets.okFrom(9.2, r), OfferTargets.acceptFrom(9.2, r), D);
    }
}
