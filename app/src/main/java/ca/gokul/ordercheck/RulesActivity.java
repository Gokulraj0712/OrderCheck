package ca.gokul.ordercheck;

import android.app.Activity;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.EditText;
import android.widget.TextView;

/** The accept / decline rules and gas price, opened from the side menu. Saves as you type. */
public class RulesActivity extends Activity {

    private EditText minPerKm, goodPerKm, minPayout, gasPrice;
    private Rules rules;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_rules);
        ((TextView) findViewById(R.id.screenTitle)).setText("Rules");
        findViewById(R.id.backButton).setOnClickListener(v -> finish());

        minPerKm = findViewById(R.id.minPerKm);
        goodPerKm = findViewById(R.id.goodPerKm);
        minPayout = findViewById(R.id.minPayout);
        gasPrice = findViewById(R.id.gasPrice);

        rules = Prefs.loadRules(this);
        minPerKm.setText(fmt(rules.minPerKm));
        goodPerKm.setText(fmt(rules.goodPerKm));
        minPayout.setText(fmt(rules.minPayout));
        gasPrice.setText(fmt(rules.gasPrice));

        TextWatcher save = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable s) { save(); }
        };
        minPerKm.addTextChangedListener(save);
        goodPerKm.addTextChangedListener(save);
        minPayout.addTextChangedListener(save);
        gasPrice.addTextChangedListener(save);
    }

    private void save() {
        rules.minPerKm = (float) or(num(minPerKm), Rules.DEFAULT_MIN_PER_KM);
        rules.goodPerKm = (float) or(num(goodPerKm), Rules.DEFAULT_GOOD_PER_KM);
        rules.minPayout = (float) or(num(minPayout), Rules.DEFAULT_MIN_PAYOUT);
        rules.gasPrice = (float) or(num(gasPrice), Rules.DEFAULT_GAS_PRICE);
        Prefs.saveRules(this, rules);
    }

    private static double num(EditText e) {
        try { return Double.parseDouble(e.getText().toString().trim().replace(',', '.')); }
        catch (NumberFormatException ex) { return 0; }
    }

    private static double or(double v, double fallback) { return v > 0 ? v : fallback; }

    private static String fmt(float f) { return Fmt.number(f, 2); }
}
