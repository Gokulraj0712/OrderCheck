package ca.gokul.ordercheck;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class RulesScaleTest {

    @Test public void endLeavesRoomPastAccept() {
        assertEquals(2.5, RulesScale.end(1.00, 1.50), 1e-9);   // 1.5 x 1.5 = 2.25, up to the next half
        assertEquals(2.0, RulesScale.end(0.50, 0.80), 1e-9);   // never under $2/km
        assertEquals(4.5, RulesScale.end(2.00, 3.00), 1e-9);
    }

    @Test public void fractionAndBack() {
        assertEquals(0.4f, RulesScale.fraction(1.00, 2.5), 1e-6);
        assertEquals(1f, RulesScale.fraction(9, 2.5), 1e-6);
        assertEquals(0f, RulesScale.fraction(-1, 2.5), 1e-6);
        assertEquals(1.00, RulesScale.valueAt(0.4f, 2.5), 1e-9);
        assertEquals(1.25, RulesScale.valueAt(0.49f, 2.5), 1e-9); // 1.225 to the nearest 5 cents
    }

    @Test public void verdictIgnoresMinimumPayout() {
        Rules r = new Rules();
        r.minPerKm = 1.00f;
        r.goodPerKm = 1.50f;
        r.minPayout = 50f;   // would decline every $10 test offer
        assertEquals(Verdict.Call.DECLINE, RulesScale.at(0.95, r).call);
        assertEquals(Verdict.Call.OK, RulesScale.at(1.20, r).call);
        assertEquals(Verdict.Call.ACCEPT, RulesScale.at(1.50, r).call);
    }
}
