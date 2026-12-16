package ca.gokul.ordercheck;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

public class HistoryTest {

    private static final double D = 0.001;
    private static final long MIN = 60_000L;

    private static History.Entry entry(long at, double payout, double km, double minutes) {
        return History.Entry.of(at, Verdict.of(payout, km, minutes, new Rules()), "com.lyft.android.driver");
    }

    @Test public void encodeDecode_roundTrip() {
        List<History.Entry> list = new ArrayList<>();
        History.add(list, entry(1_000, 12.50, 9.2, 18));
        History.add(list, entry(1_000 + 20 * MIN, 6.40, 8.5, 0));
        List<History.Entry> back = History.decode(History.encode(list));
        assertEquals(2, back.size());
        History.Entry e = back.get(1);
        assertEquals(1_000, e.at);
        assertEquals(12.50, e.payout, D);
        assertEquals(9.2, e.km, D);
        assertEquals(18, e.minutes, D);
        assertEquals(Verdict.Call.OK, e.call);
        assertEquals(12.50 / 9.2, e.perKm, D);
        assertEquals(Verdict.Call.DECLINE, back.get(0).call);
        assertEquals("com.lyft.android.driver", e.app);
    }

    @Test public void decode_entryWithoutApp() {
        History.Entry e = History.Entry.decode("1000;12.5;9.2;18.0;OK;1.36;1.06;11.44;38.1");
        assertEquals(12.5, e.payout, D);
        assertEquals("", e.app);
    }

    @Test public void add_sameNumbersFromAnotherApp_isAnotherOffer() {
        List<History.Entry> list = new ArrayList<>();
        Verdict v = Verdict.of(12.50, 9.2, 18, new Rules());
        assertTrue(History.add(list, History.Entry.of(0, v, "com.ubercab.driver")));
        assertTrue(History.add(list, History.Entry.of(MIN, v, "com.doordash.driverapp")));
        assertFalse(History.add(list, History.Entry.of(2 * MIN, v, "com.ubercab.driver")));
    }

    @Test public void decode_skipsBadLines() {
        assertEquals(0, History.decode("").size());
        assertEquals(0, History.decode(null).size());
        assertNull(History.Entry.decode("1;2;3"));
        assertNull(History.Entry.decode("x;1;1;1;OK;1;1;1;1"));
        assertNull(History.Entry.decode("1;1;1;1;MAYBE;1;1;1;1"));
        assertEquals(1, History.decode("junk\n" + entry(5, 8, 4, 10).encode() + "\n").size());
    }

    @Test public void add_sameOfferWithinTenMinutes_isNotAddedAgain() {
        List<History.Entry> list = new ArrayList<>();
        assertTrue(History.add(list, entry(0, 12.50, 9.2, 18)));
        assertFalse(History.add(list, entry(5 * MIN, 12.50, 9.2, 17))); // the time ticked down
        assertTrue(History.add(list, entry(5 * MIN, 9.90, 6.1, 16)));   // a different offer
        assertTrue(History.add(list, entry(11 * MIN, 12.50, 9.2, 18))); // later: a new one
        assertEquals(3, list.size());
        assertEquals(11 * MIN, list.get(0).at);
    }

    @Test public void add_keepsAtMostMax_oldestGo() {
        List<History.Entry> list = new ArrayList<>();
        for (int i = 0; i < History.MAX + 5; i++) History.add(list, entry(i * 11 * MIN, 5 + i * 0.01, 4, 10));
        assertEquals(History.MAX, list.size());
        assertEquals((History.MAX + 4) * 11 * MIN, list.get(0).at);
        assertEquals(5 * 11 * MIN, list.get(History.MAX - 1).at);
    }

    @Test public void since_andSummary() {
        List<History.Entry> list = new ArrayList<>();
        History.add(list, entry(0, 6.40, 8.5, 20));        // decline
        History.add(list, entry(20 * MIN, 12.50, 9.2, 18)); // ok
        History.add(list, entry(40 * MIN, 16.80, 9.2, 22)); // accept
        List<History.Entry> recent = History.since(list, 20 * MIN);
        assertEquals(2, recent.size());

        History.Summary s = History.summarize(list);
        assertEquals(3, s.count);
        assertEquals(1, s.accept);
        assertEquals(1, s.ok);
        assertEquals(1, s.decline);
        assertEquals((6.40 + 12.50 + 16.80) / 3, s.avgPayout, D);
        assertEquals(26.9, s.totalKm, D);
        assertEquals((6.40 + 12.50 + 16.80) / 26.9, s.avgPerKm, D);

        assertEquals(0, History.summarize(new ArrayList<>()).avgPerKm, D);
    }
}
