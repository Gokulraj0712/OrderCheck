package ca.gokul.ordercheck;

import android.content.Context;
import android.content.SharedPreferences;

/** The driver's name and car, filled in on the registration screen. */
public final class Profile {
    public String name = "", make = "", model = "";
    /** Engine / transmission picked from fueleconomy.gov, e.g. "Auto 4-spd, 4 cyl, 1.8 L"; may be empty. */
    public String trim = "";
    public int year;

    public static Profile load(Context c) {
        SharedPreferences p = c.getSharedPreferences(Rules.PREFS, Context.MODE_PRIVATE);
        Profile r = new Profile();
        r.name = p.getString("name", "");
        r.make = p.getString("make", "");
        r.model = p.getString("model", "");
        r.year = p.getInt("year", 0);
        r.trim = p.getString("trim", "");
        return r;
    }

    public void save(Context c) {
        c.getSharedPreferences(Rules.PREFS, Context.MODE_PRIVATE).edit()
                .putString("name", name)
                .putString("make", make)
                .putString("model", model)
                .putInt("year", year)
                .putString("trim", trim)
                .apply();
    }

    public boolean isComplete() {
        return !name.isEmpty() && !make.isEmpty() && !model.isEmpty() && year > 0;
    }

    /** e.g. "Toyota Corolla 2013" */
    public String car() {
        return make + " " + model + " " + year;
    }
}
