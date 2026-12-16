package ca.gokul.ordercheck;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class VerdictTest {

    private static final double D = 0.0001;

    /** Default thresholds, a car using 10 L/100 km and gas at $1.50/L: $0.15 of gas per km. */
    private static Rules rules() {
        Rules r = new Rules();
        r.litresPer100 = 10f;
        r.gasPrice = 1.50f;
        return r;
    }

    @Test public void numbers() {
        Verdict v = Verdict.of(10.00, 5.0, 30, rules());
        assertEquals(2.00, v.perKm, D);
        assertEquals(0.75, v.gas, D);
        assertEquals(9.25, v.profit, D);
        assertEquals(18.50, v.perHour, D);
    }

    @Test public void unknownMinutes_perHourIsMinusOne() {
        assertEquals(-1, Verdict.of(10.00, 5.0, 0, rules()).perHour, D);
    }

    @Test public void zeroPayoutOrDistance_isNull() {
        assertNull(Verdict.of(0, 5.0, 20, rules()));
        assertNull(Verdict.of(10.00, 0, 20, rules()));
        assertNull(Verdict.of(-1, 5.0, 20, rules()));
    }

    // Defaults: decline under $1.00/km, easy accept at $1.50/km.

    @Test public void atGoodPerKm_isAccept() {
        assertEquals(Verdict.Call.ACCEPT, Verdict.of(7.50, 5.0, 20, rules()).call);
    }

    @Test public void justUnderGoodPerKm_isOk() {
        assertEquals(Verdict.Call.OK, Verdict.of(7.45, 5.0, 20, rules()).call);
    }

    @Test public void atMinPerKm_isOk() {
        assertEquals(Verdict.Call.OK, Verdict.of(5.00, 5.0, 20, rules()).call);
    }

    @Test public void underMinPerKm_isDecline() {
        assertEquals(Verdict.Call.DECLINE, Verdict.of(4.99, 5.0, 20, rules()).call);
    }

    @Test public void underMinPayout_isDecline_evenWithGoodPerKm() {
        Rules r = rules();
        r.minPayout = 5.00f;
        assertEquals(Verdict.Call.DECLINE, Verdict.of(4.00, 1.0, 10, r).call);
        assertEquals(Verdict.Call.ACCEPT, Verdict.of(5.00, 1.0, 10, r).call);
    }

    @Test public void labels() {
        assertEquals("ACCEPT", Verdict.of(10.00, 5.0, 20, rules()).label());
        assertEquals("OK, BARELY", Verdict.of(6.00, 5.0, 20, rules()).label());
        assertEquals("DECLINE", Verdict.of(3.00, 5.0, 20, rules()).label());
    }

    @Test public void summary() {
        // $9.25 left over 20 min = $27.75/hr, shown rounded.
        assertEquals("$2.00/km · $10.00 for 5.0 km · gas $0.75 · left $9.25 · $28/hr",
                Verdict.of(10.00, 5.0, 20, rules()).summary());
        assertEquals("$2.00/km · $10.00 for 5.0 km · gas $0.75 · left $9.25",
                Verdict.of(10.00, 5.0, 0, rules()).summary());
    }
}
