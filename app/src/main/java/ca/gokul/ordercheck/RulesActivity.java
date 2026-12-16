package ca.gokul.ordercheck;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;

/**
 * The accept / decline rules, from Settings. A $/km scale shows the three bands and lets the
 * driver drag to try a rate; each rule has - / + (hold to repeat) or can be typed. Saves as it changes.
 */
public class RulesActivity extends Activity {

    private NumberStepper minPerKm, goodPerKm, minPayout;
    private RuleScaleView scale;
    private TextView legendDecline, legendOk, legendAccept;
    private View warn;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_rules);
        ((TextView) findViewById(R.id.screenTitle)).setText("Rules");
        findViewById(R.id.backButton).setOnClickListener(v -> finish());

        scale = findViewById(R.id.scale);
        legendDecline = findViewById(R.id.legendDecline);
        legendOk = findViewById(R.id.legendOk);
        legendAccept = findViewById(R.id.legendAccept);
        warn = findViewById(R.id.rulesWarn);
        TextView error = findViewById(R.id.rulesError);

        minPerKm = stepper(R.id.minPerKm, R.id.minPerKmMinus, R.id.minPerKmPlus, error, 0.05, 0.05, 20);
        goodPerKm = stepper(R.id.goodPerKm, R.id.goodPerKmMinus, R.id.goodPerKmPlus, error, 0.05, 0.05, 20);
        minPayout = stepper(R.id.minPayout, R.id.minPayoutMinus, R.id.minPayoutPlus, error, 0.50, 0, 500);

        Rules r = Prefs.loadRules(this);
        minPerKm.set(r.minPerKm);
        goodPerKm.set(r.goodPerKm);
        minPayout.set(r.minPayout);
        scale.setProbe((r.minPerKm + r.goodPerKm) / 2);
        refresh(false);

        findViewById(R.id.rulesReset).setOnClickListener(v -> {
            minPerKm.pick(Rules.DEFAULT_MIN_PER_KM);
            goodPerKm.pick(Rules.DEFAULT_GOOD_PER_KM);
            minPayout.pick(Rules.DEFAULT_MIN_PAYOUT);
            Motion.pulse(findViewById(R.id.scaleCard));
        });

        Motion.riseIn(findViewById(R.id.scaleCard), findViewById(R.id.minPerKmCard),
                findViewById(R.id.goodPerKmCard), findViewById(R.id.minPayoutCard));
    }

    @Override
    protected void onPause() {
        minPerKm.commit();
        goodPerKm.commit();
        minPayout.commit();
        super.onPause();
    }

    private NumberStepper stepper(int box, int minus, int plus, TextView error, double step, double min, double max) {
        return new NumberStepper((EditText) findViewById(box), findViewById(minus), findViewById(plus), error,
                step, min, max, 2, (v, committed) -> refresh(committed));
    }

    /** Shows the rules as they stand on screen; saves them when a change is final. */
    private void refresh(boolean save) {
        // Reload first so the gas price and fuel use (set on their own screens) are never written back stale.
        Rules r = Prefs.loadRules(this);
        r.minPerKm = (float) minPerKm.value();
        r.goodPerKm = (float) goodPerKm.value();
        r.minPayout = (float) minPayout.value();
        if (save) Prefs.saveRules(this, r);

        scale.setRules(r);
        legendDecline.setText("Under " + Fmt.money(r.minPerKm));
        legendOk.setText("OK, barely");
        legendAccept.setText("From " + Fmt.money(r.goodPerKm));
        warn.setVisibility(r.goodPerKm <= r.minPerKm ? View.VISIBLE : View.GONE);
    }
}
