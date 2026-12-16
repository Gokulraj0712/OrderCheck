package ca.gokul.ordercheck;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;

import java.util.HashSet;
import java.util.Set;

import org.junit.Test;

public class GigAppsTest {

    @Test public void byPackage() {
        assertSame(GigApps.UBER, GigApps.byPackage("com.ubercab.driver"));
        assertEquals("Lyft", GigApps.byPackage("com.lyft.android.driver").shortName);
        assertNull(GigApps.byPackage("com.example.other"));
        assertNull(GigApps.byPackage(null));
        assertEquals("", GigApps.shortName(""));
    }

    @Test public void packagesAndNamesAreUnique() {
        Set<String> pkgs = new HashSet<>(), names = new HashSet<>();
        for (GigApps.App a : GigApps.ALL) {
            assertEquals("duplicate package " + a.pkg, true, pkgs.add(a.pkg));
            assertEquals("duplicate name " + a.shortName, true, names.add(a.shortName));
        }
    }
}
