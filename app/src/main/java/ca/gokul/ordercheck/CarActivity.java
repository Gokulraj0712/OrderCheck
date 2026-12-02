package ca.gokul.ordercheck;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;

import java.util.Locale;

/** The registered car and its fuel use, opened from the side menu. */
public class CarActivity extends Activity {

    private TextView carName, carTrim;
    private EditText litres;
    private boolean loading;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_car);
        ((TextView) findViewById(R.id.screenTitle)).setText("Car");
        findViewById(R.id.backButton).setOnClickListener(v -> finish());

        carName = findViewById(R.id.carName);
        carTrim = findViewById(R.id.carTrim);
        litres = findViewById(R.id.litres);

        litres.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable s) { saveLitres(); }
        });
        findViewById(R.id.editCar).setOnClickListener(v -> startActivity(
                new Intent(this, RegisterActivity.class).putExtra(RegisterActivity.EXTRA_EDIT, true)));
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Refresh after "Edit car" changes the car or its fuel use.
        Profile p = Profile.load(this);
        carName.setText(p.car());
        carTrim.setText(p.trim);
        carTrim.setVisibility(p.trim.isEmpty() ? View.GONE : View.VISIBLE);
        loading = true;
        litres.setText(String.format(Locale.ROOT, "%.1f", Rules.load(this).litresPer100));
        loading = false;
    }

    private void saveLitres() {
        if (loading) return;
        double l;
        try { l = Double.parseDouble(litres.getText().toString().trim().replace(',', '.')); }
        catch (NumberFormatException e) { return; }
        if (l <= 0) return;
        Rules r = Rules.load(this);
        r.litresPer100 = (float) l;
        r.save(this);
    }
}
