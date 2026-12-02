package ca.gokul.ordercheck;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Rough city fuel use (L/100 km) for common delivery cars, used to prefill the
 * registration screen. Ballpark figures across model years and engines; the
 * driver can always overwrite the number. Pure Java so it can be unit-tested.
 */
public final class FuelTable {

    private static final class Car {
        final String make, model, key; final boolean hybrid; final int from, to; final float litres;
        Car(String make, String model, boolean hybrid, int from, int to, float litres) {
            this.make = make; this.model = model; this.hybrid = hybrid;
            this.from = from; this.to = to; this.litres = litres;
            this.key = norm(model.replace(" Hybrid", ""));
        }
    }

    private static final List<Car> CARS = new ArrayList<>();
    private static void add(String make, String model, float litres) { add(make, model, 0, 9999, litres); }
    private static void add(String make, String model, int from, int to, float litres) {
        CARS.add(new Car(make, model, model.endsWith(" Hybrid"), from, to, litres));
    }

    static {
        add("Toyota", "Corolla Hybrid", 4.5f);
        add("Toyota", "Corolla", 8.0f);
        add("Toyota", "Camry Hybrid", 5.1f);
        add("Toyota", "Camry", 9.0f);
        add("Toyota", "Prius", 4.4f);
        add("Toyota", "RAV4 Hybrid", 6.0f);
        add("Toyota", "RAV4", 9.5f);
        add("Toyota", "Venza", 2021, 9999, 5.9f);
        add("Toyota", "Venza", 2009, 2015, 12.5f);
        add("Toyota", "Yaris", 7.4f);
        add("Toyota", "Highlander Hybrid", 7.5f);
        add("Toyota", "Highlander", 12.0f);
        add("Toyota", "Sienna", 12.5f);
        add("Honda", "Civic", 7.9f);
        add("Honda", "Accord Hybrid", 5.0f);
        add("Honda", "Accord", 9.0f);
        add("Honda", "CR-V Hybrid", 6.3f);
        add("Honda", "CR-V", 9.4f);
        add("Honda", "HR-V", 8.6f);
        add("Honda", "Fit", 7.2f);
        add("Honda", "Odyssey", 12.4f);
        add("Hyundai", "Elantra Hybrid", 4.5f);
        add("Hyundai", "Elantra", 8.0f);
        add("Hyundai", "Accent", 7.7f);
        add("Hyundai", "Sonata", 9.2f);
        add("Hyundai", "Kona", 8.2f);
        add("Hyundai", "Tucson", 10.2f);
        add("Hyundai", "Santa Fe", 11.2f);
        add("Hyundai", "Ioniq", 4.1f);
        add("Kia", "Forte", 8.0f);
        add("Kia", "Rio", 7.6f);
        add("Kia", "Soul", 8.4f);
        add("Kia", "Niro", 4.5f);
        add("Kia", "Sportage", 10.2f);
        add("Kia", "Sorento", 11.2f);
        add("Nissan", "Versa", 7.5f);
        add("Nissan", "Sentra", 8.0f);
        add("Nissan", "Altima", 9.0f);
        add("Nissan", "Qashqai", 8.9f);
        add("Nissan", "Rogue", 9.4f);
        add("Mazda", "Mazda3", 8.0f);
        add("Mazda", "Mazda6", 9.0f);
        add("Mazda", "CX-30", 8.6f); // before CX-3, which is a prefix of it
        add("Mazda", "CX-3", 7.9f);
        add("Mazda", "CX-5", 9.3f);
        add("Ford", "Focus", 8.6f);
        add("Ford", "Fusion", 9.6f);
        add("Ford", "Escape", 10.0f);
        add("Ford", "F-150", 14.0f);
        add("Chevrolet", "Cruze", 8.4f);
        add("Chevrolet", "Malibu", 9.2f);
        add("Chevrolet", "Trax", 8.9f);
        add("Chevrolet", "Equinox", 10.4f);
        add("Volkswagen", "Jetta", 8.2f);
        add("Volkswagen", "Golf", 8.6f);
        add("Volkswagen", "Tiguan", 10.6f);
        add("Subaru", "Impreza", 8.6f);
        add("Subaru", "Crosstrek", 8.8f);
        add("Subaru", "Forester", 9.4f);
        add("Subaru", "Outback", 9.6f);
        add("Dodge", "Grand Caravan", 13.0f);
    }

    private FuelTable() {}

    /** Litres per 100 km in the city, or 0 when the car isn't in the table. */
    public static float lookup(String make, String model, int year) {
        String mk = norm(make), md = norm(model);
        if (mk.isEmpty() || md.isEmpty()) return 0;
        boolean hybrid = md.contains("hybrid");
        float any = 0;
        for (Car c : CARS) {
            if (!norm(c.make).equals(mk)) continue;
            // "3" on a Mazda means "Mazda3"
            if (!md.startsWith(c.key) && !(mk + md).startsWith(c.key)) continue;
            if (year > 0 && (year < c.from || year > c.to)) continue;
            if (c.hybrid == hybrid) return c.litres;
            if (any == 0 && !c.hybrid) any = c.litres; // hybrid not listed: the regular car is the safe guess
        }
        return any;
    }

    public static List<String> makes() {
        Set<String> s = new LinkedHashSet<>();
        for (Car c : CARS) s.add(c.make);
        return new ArrayList<>(s);
    }

    public static List<String> models(String make) {
        Set<String> s = new LinkedHashSet<>();
        for (Car c : CARS) if (norm(c.make).equals(norm(make))) s.add(c.model);
        return new ArrayList<>(s);
    }

    private static String norm(String s) {
        return s == null ? "" : s.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
    }
}
