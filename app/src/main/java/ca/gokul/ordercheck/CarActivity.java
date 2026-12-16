package ca.gokul.ordercheck;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.widget.EditText;
import android.widget.SeekBar;
import android.widget.TextView;

/**
 * The car and its fuel use, from Settings. Fuel use has - / + (hold to repeat), a slider and a
 * plain-words rating; the gas cost card opens Gas price. Edit car changes the car itself.
 */
public class CarActivity extends Activity {

    private static final int[] RATING_COLORS = {
            R.color.rating_0, R.color.rating_1, R.color.rating_2, R.color.rating_3, R.color.rating_4};

    private TextView carName, carTrim, rating, mpg, cost, gas;
    private SeekBar slider;
    private NumberStepper litres;
    private int lastRating = -1;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_car);
        ((TextView) findViewById(R.id.screenTitle)).setText("Car");
        findViewById(R.id.backButton).setOnClickListener(v -> finish());

        carName = findViewById(R.id.carName);
        carTrim = findViewById(R.id.carTrim);
        rating = findViewById(R.id.fuelRating);
        mpg = findViewById(R.id.mpg);
        cost = findViewById(R.id.carCost);
        gas = findViewById(R.id.carGas);
        slider = findViewById(R.id.litresSlider);

        litres = new NumberStepper((EditText) findViewById(R.id.litres),
                findViewById(R.id.litresMinus), findViewById(R.id.litresPlus), findViewById(R.id.carError),
                0.1, FuelUse.MIN, FuelUse.MAX, 1, this::onLitres);

        slider.setMax(FuelUse.SLIDER_STEPS);
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int progress, boolean fromUser) {
                if (!fromUser) return;
                s.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                litres.pick(FuelUse.fromSlider(progress));
            }
            @Override public void onStartTrackingTouch(SeekBar s) { }
            @Override public void onStopTrackingTouch(SeekBar s) { }
        });

        findViewById(R.id.carCostCard).setOnClickListener(v ->
                startActivity(new Intent(this, GasPriceActivity.class)));
        findViewById(R.id.editCar).setOnClickListener(v -> startActivity(
                new Intent(this, RegisterActivity.class).putExtra(RegisterActivity.EXTRA_EDIT, true)));

        Motion.riseIn(findViewById(R.id.carCard), findViewById(R.id.fuelCard), findViewById(R.id.carCostCard));
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Refresh after Edit car or Gas price.
        Profile p = Profile.load(this);
        carName.setText(p.car());
        carTrim.setText(p.trim);
        carTrim.setVisibility(p.trim.isEmpty() ? View.GONE : View.VISIBLE);
        double l = Prefs.loadRules(this).litresPer100;
        litres.set(l);
        showDetails(l);
    }

    @Override
    protected void onPause() {
        litres.commit();
        super.onPause();
    }

    private void onLitres(double l, boolean committed) {
        showDetails(l);
        if (!committed) return;
        Rules r = Prefs.loadRules(this);
        r.litresPer100 = (float) l;
        Prefs.saveRules(this, r);
    }

    private void showDetails(double l) {
        slider.setProgress(FuelUse.toSlider(l));
        int level = FuelUse.rating(l);
        int color = getColor(RATING_COLORS[level]);
        rating.setText(FuelUse.RATINGS[level]);
        rating.setTextColor(color);
        if (lastRating >= 0 && level != lastRating) Motion.pulse(rating);
        lastRating = level;
        mpg.setText("≈ " + Fmt.number(FuelUse.mpgUs(l), 0) + " mpg (US)");

        double price = Prefs.loadRules(this).gasPrice;
        double perKm = l / 100.0 * price;
        cost.setText("Gas: " + Fmt.money(perKm) + " a km · " + Fmt.money(perKm * 100) + " per 100 km");
        gas.setText("At $" + Fmt.number(price, 3) + "/L. Tap to change the gas price.");
    }
}
