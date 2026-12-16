package ca.gokul.ordercheck;

import android.app.Activity;
import android.os.Bundle;
import android.text.format.DateUtils;
import android.view.HapticFeedbackConstants;
import android.widget.EditText;
import android.widget.SeekBar;
import android.widget.TextView;

/**
 * Gas price, from Settings. Type the price, nudge it by a cent with - / + (hold to repeat),
 * or slide it; the cost per km with the driver's car updates as it changes.
 */
public class GasPriceActivity extends Activity {

    private static final long STALE_MS = 7 * DateUtils.DAY_IN_MILLIS;

    private NumberStepper price;
    private SeekBar slider;
    private TextView cents, updated, perKm, per10, per100;
    private float litresPer100;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_gas_price);
        ((TextView) findViewById(R.id.screenTitle)).setText("Gas price");
        findViewById(R.id.backButton).setOnClickListener(v -> finish());

        slider = findViewById(R.id.gasSlider);
        cents = findViewById(R.id.gasCents);
        updated = findViewById(R.id.gasUpdated);
        perKm = findViewById(R.id.costPerKm);
        per10 = findViewById(R.id.cost10);
        per100 = findViewById(R.id.cost100);

        Rules r = Prefs.loadRules(this);
        litresPer100 = r.litresPer100;
        ((TextView) findViewById(R.id.gasCar)).setText(
                "With your " + Profile.load(this).car() + " at " + Fmt.number(litresPer100, 1) + " L/100 km");

        price = new NumberStepper((EditText) findViewById(R.id.gasPrice),
                findViewById(R.id.gasMinus), findViewById(R.id.gasPlus), findViewById(R.id.gasError),
                0.01, GasPrice.MIN, GasPrice.MAX, 3, this::onPrice)
                .check(p -> p > GasPrice.MAX && p / 100 <= GasPrice.MAX
                        ? "That looks like cents. Enter dollars, like " + Fmt.number(p / 100, 3) + "." : null);
        price.set(r.gasPrice);

        slider.setMax(GasPrice.SLIDER_STEPS);
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int progress, boolean fromUser) {
                if (!fromUser) return;
                s.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                price.pick(GasPrice.fromSlider(progress));
            }
            @Override public void onStartTrackingTouch(SeekBar s) { }
            @Override public void onStopTrackingTouch(SeekBar s) { }
        });

        showDetails(r.gasPrice);
        showUpdated();
        Motion.riseIn(findViewById(R.id.gasCard), findViewById(R.id.gasCostCard));
    }

    @Override
    protected void onPause() {
        price.commit(); // keep what was typed when they leave
        super.onPause();
    }

    private void onPrice(double p, boolean committed) {
        showDetails(p);
        if (!committed) return;
        Rules r = Prefs.loadRules(this);
        r.gasPrice = (float) p;
        Prefs.saveRules(this, r);
        Prefs.get(this).edit().putLong(Prefs.KEY_GAS_TIME, System.currentTimeMillis()).apply();
        showUpdated();
    }

    /** The slider, the pump-sign price and what gas costs with this price. */
    private void showDetails(double p) {
        slider.setProgress(GasPrice.toSlider(p));
        cents.setText(Fmt.number(p * 100, 1) + " ¢/L on the pump sign");
        double gasPerKm = litresPer100 / 100.0 * p;
        perKm.setText(Fmt.money(gasPerKm));
        per10.setText(Fmt.money(gasPerKm * 10));
        per100.setText(Fmt.money(gasPerKm * 100));
    }

    private void showUpdated() {
        long at = Prefs.get(this).getLong(Prefs.KEY_GAS_TIME, 0);
        long now = System.currentTimeMillis();
        if (at <= 0) {
            updated.setText("Check it's current");
            updated.setTextColor(getColor(R.color.tile_gas));
        } else if (now - at < DateUtils.MINUTE_IN_MILLIS) {
            updated.setText("Updated just now");
            updated.setTextColor(getColor(R.color.text_primary));
        } else {
            boolean stale = now - at > STALE_MS;
            updated.setText("Updated " + DateUtils.getRelativeTimeSpanString(at, now, DateUtils.MINUTE_IN_MILLIS)
                    + (stale ? " · check it" : ""));
            updated.setTextColor(getColor(stale ? R.color.tile_gas : R.color.text_primary));
        }
    }
}
