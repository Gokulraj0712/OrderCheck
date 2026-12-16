package ca.gokul.ordercheck;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * The gig driver apps Order Check reads offers from. Add an app here and in
 * res/xml/offer_reader_config.xml (packageNames) and the manifest's &lt;queries&gt;.
 * Pure Java so it can be unit-tested.
 */
final class GigApps {

    /** One driver app: its Android package, its full name and a short name for the bubble. */
    static final class App {
        final String pkg, name, shortName;
        App(String pkg, String name, String shortName) {
            this.pkg = pkg; this.name = name; this.shortName = shortName;
        }
    }

    static final App UBER = new App("com.ubercab.driver", "Uber Driver", "Uber");

    /** In the order shown on the Apps screen. Uber first: it was the only app before. */
    static final List<App> ALL = Collections.unmodifiableList(Arrays.asList(
            UBER,
            new App("com.lyft.android.driver", "Lyft Driver", "Lyft"),
            new App("com.doordash.driverapp", "DoorDash Dasher", "DoorDash"),
            new App("com.instacart.shopper", "Instacart Shopper", "Instacart"),
            new App("ee.hopp.driver", "Hopp Driver", "Hopp"),
            new App("com.delco.courier", "Skip courier", "Skip"),
            new App("com.walmart.sparkdriver", "Spark Driver", "Spark"),
            new App("com.grubhub.driver", "Grubhub for Drivers", "Grubhub")));

    private GigApps() { }

    /** The app with this package, or null if it isn't one of ours. */
    static App byPackage(CharSequence pkg) {
        if (pkg == null) return null;
        for (App a : ALL) if (a.pkg.contentEquals(pkg)) return a;
        return null;
    }

    /** Short name for a package, "" if unknown (History entries from before apps were stored). */
    static String shortName(String pkg) {
        App a = byPackage(pkg);
        return a == null ? "" : a.shortName;
    }
}
