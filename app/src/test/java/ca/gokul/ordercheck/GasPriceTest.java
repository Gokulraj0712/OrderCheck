package ca.gokul.ordercheck;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class GasPriceTest {

    @Test public void parsesDotOrComma() {
        assertEquals(1.459, GasPrice.parse("1.459"), 1e-9);
        assertEquals(1.459, GasPrice.parse(" 1,459 "), 1e-9);
        assertTrue(Double.isNaN(GasPrice.parse("")));
        assertTrue(Double.isNaN(GasPrice.parse("abc")));
    }

    @Test public void validRange() {
        assertTrue(GasPrice.valid(1.40));
        assertTrue(GasPrice.valid(GasPrice.MIN));
        assertFalse(GasPrice.valid(0.14));   // typed 14 cents by mistake
        assertFalse(GasPrice.valid(145.9));  // typed cents, not dollars
    }

    @Test public void sliderRoundTrip() {
        assertEquals(0, GasPrice.toSlider(0.50));
        assertEquals(GasPrice.SLIDER_STEPS, GasPrice.toSlider(3.00));
        assertEquals(90, GasPrice.toSlider(1.40));
        assertEquals(1.40, GasPrice.fromSlider(90), 1e-9);
        assertEquals(0, GasPrice.toSlider(0.31));          // held at the ends
        assertEquals(GasPrice.SLIDER_STEPS, GasPrice.toSlider(4.5));
    }

    @Test public void stepsByCents() {
        assertEquals(1.469, GasPrice.step(1.459, 1), 1e-9);
        assertEquals(1.449, GasPrice.step(1.459, -1), 1e-9);
        assertEquals(GasPrice.MIN, GasPrice.step(0.305, -1), 1e-9);
        assertEquals(GasPrice.MAX, GasPrice.step(4.995, 1), 1e-9);
    }

    @Test public void gasCostFollowsPrice() {
        Rules r = new Rules();
        r.litresPer100 = 8f;
        r.gasPrice = 1.5f;
        assertEquals(0.12, r.gasPerKm(), 1e-6);  // 8 L/100 km at $1.50/L
    }
}
