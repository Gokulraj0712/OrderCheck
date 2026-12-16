package ca.gokul.ordercheck;

import static org.junit.Assert.assertEquals;

import java.util.Locale;

import org.junit.After;
import org.junit.Test;

public class FmtTest {

    private final Locale before = Locale.getDefault();

    @After public void restoreLocale() { Locale.setDefault(before); }

    @Test public void formats() {
        assertEquals("$8.45", Fmt.money(8.449));
        assertEquals("$1.34/km", Fmt.perKm(1.3449));
        assertEquals("9.8 km", Fmt.km(9.81));
        assertEquals("27 min", Fmt.minutes(27));
        assertEquals("$28", Fmt.perHour(27.75));
        assertEquals("8.5", Fmt.number(8.46, 1));
        assertEquals("1.40", Fmt.number(1.4f, 2));
    }

    @Test public void unknown() {
        assertEquals("—", Fmt.minutes(0));
        assertEquals("—", Fmt.perHour(-1));
        assertEquals("$0", Fmt.perHour(0));
    }

    @Test public void sameOnAFrenchOrGermanPhone() {
        Locale.setDefault(Locale.CANADA_FRENCH);
        assertEquals("$1234.50", Fmt.money(1234.5));
        Locale.setDefault(Locale.GERMANY);
        assertEquals("8.5", Fmt.number(8.46, 1));
    }
}
