package ca.gokul.ordercheck;

/** Fuel use (L/100 km) on the Car screen: its limits, the slider and a plain-words rating. Pure Java. */
final class FuelUse {

    /** The same limits as setup: anything else is a typo. */
    static final double MIN = 2, MAX = 30;
    /** The slider covers ordinary cars, in steps of 0.1. */
    static final double SLIDER_MIN = 3, SLIDER_MAX = 20;
    static final int SLIDER_STEPS = (int) Math.round((SLIDER_MAX - SLIDER_MIN) * 10);

    static final String[] RATINGS = {"Very thrifty", "Thrifty", "Average", "Thirsty", "Very thirsty"};

    private FuelUse() { }

    /** 0 (very thrifty) .. 4 (very thirsty), for city driving. */
    static int rating(double litresPer100) {
        if (litresPer100 < 6) return 0;
        if (litresPer100 < 8.5) return 1;
        if (litresPer100 < 11) return 2;
        if (litresPer100 < 14) return 3;
        return 4;
    }

    /** US miles per gallon, for drivers who know their car that way. */
    static double mpgUs(double litresPer100) {
        return litresPer100 > 0 ? 235.215 / litresPer100 : 0;
    }

    static int toSlider(double litresPer100) {
        long s = Math.round((litresPer100 - SLIDER_MIN) * 10);
        return (int) Math.max(0, Math.min(SLIDER_STEPS, s));
    }

    static double fromSlider(int position) {
        return Math.round((SLIDER_MIN + position / 10.0) * 10) / 10.0;
    }
}
