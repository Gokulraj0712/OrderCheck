package ca.gokul.ordercheck;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class FuelUseTest {

    @Test public void ratings() {
        assertEquals(0, FuelUse.rating(4.5));   // hybrid
        assertEquals(1, FuelUse.rating(8.0));   // small sedan
        assertEquals(2, FuelUse.rating(10.0));
        assertEquals(3, FuelUse.rating(12.5));
        assertEquals(4, FuelUse.rating(16));    // big truck
    }

    @Test public void mpg() {
        assertEquals(29.4, FuelUse.mpgUs(8.0), 0.05);
        assertEquals(0, FuelUse.mpgUs(0), 1e-9);
    }

    @Test public void slider() {
        assertEquals(0, FuelUse.toSlider(2.5));
        assertEquals(50, FuelUse.toSlider(8.0));
        assertEquals(FuelUse.SLIDER_STEPS, FuelUse.toSlider(25));
        assertEquals(8.0, FuelUse.fromSlider(50), 1e-9);
        assertEquals(12.5, FuelUse.fromSlider(95), 1e-9);
    }
}
