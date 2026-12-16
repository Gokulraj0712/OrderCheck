package ca.gokul.ordercheck;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.SeekBar;
import android.widget.Toast;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * First-run setup (welcome, name and optional photo, car, fuel use) and Edit car (car and fuel use). The car's city fuel use comes from
 * fueleconomy.gov, or from the built-in FuelTable when there's no connection.
 */
public class RegisterActivity extends Activity {

    /** Set when opened from the main screen to edit an existing profile. */
    static final String EXTRA_EDIT = "edit";

    private static final long LOOKUP_DELAY_MS = 600; // wait for typing to pause
    private static final int FIRST_API_YEAR = 1984;
    private static final int MAX_MODELS_TO_TRY = 4;
    private static final int PICK_PHOTO = 1;
    private static final int[] RATING_COLORS = {
            R.color.rating_0, R.color.rating_1, R.color.rating_2, R.color.rating_3, R.color.rating_4};

    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService net = Executors.newSingleThreadExecutor();
    private final Runnable lookupCar = this::lookupCar;

    private EditText name, year, litres;
    private AutoCompleteTextView make, model;
    private Spinner version;
    private LinearLayout versionBox;
    private TextView error, fuelHint, rating, mpg;
    private SeekBar slider;
    private ImageView avatar;
    private boolean editing, settingLitres, litresTyped;

    private List<FuelEconomyApi.Option> options = new ArrayList<>();
    private int selectedVersion = -1;
    private String chosenTrim = "";
    private int lookupGen; // bumped on every car change so late answers for an old car are dropped

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_register);
        editing = getIntent().getBooleanExtra(EXTRA_EDIT, false);

        name = findViewById(R.id.regName);
        make = findViewById(R.id.regMake);
        model = findViewById(R.id.regModel);
        year = findViewById(R.id.regYear);
        litres = findViewById(R.id.regLitres);
        version = findViewById(R.id.regVersion);
        versionBox = findViewById(R.id.regVersionBox);
        error = findViewById(R.id.regError);
        fuelHint = findViewById(R.id.regFuelHint);
        rating = findViewById(R.id.regRating);
        mpg = findViewById(R.id.regMpg);
        slider = findViewById(R.id.regLitresSlider);
        avatar = findViewById(R.id.regAvatar);
        avatar.setClipToOutline(true); // round, from the oval background

        // Offline suggestions until fueleconomy.gov answers.
        suggest(make, FuelTable.makes());
        suggest(model, FuelTable.models(""));

        TextView screenTitle = findViewById(R.id.screenTitle);
        screenTitle.setText("Set up Order Check");
        View back = findViewById(R.id.backButton);
        back.setVisibility(editing ? View.VISIBLE : View.GONE); // first run has nowhere to go back to
        back.setOnClickListener(v -> finish());

        if (editing) {
            // Edit car (from the Car screen): the car only. Name and photo are on the Profile screen.
            screenTitle.setText("Edit car");
            ((TextView) findViewById(R.id.regSubtitle)).setText("Your car sets the gas cost on every offer.");
            findViewById(R.id.regNameBox).setVisibility(View.GONE);
            findViewById(R.id.regWelcome).setVisibility(View.GONE);
            ((TextView) findViewById(R.id.regSave)).setText("Save");
            Profile p = Profile.load(this);
            name.setText(p.name);
            make.setText(p.make);
            model.setText(p.model);
            if (p.year > 0) year.setText(String.valueOf(p.year));
            chosenTrim = p.trim;
            setLitres(Prefs.loadRules(this).litresPer100);
            litresTyped = true; // keep their saved number unless they change the car
        }

        TextWatcher carWatcher = new SimpleWatcher(() -> { litresTyped = false; scheduleLookup(); });
        make.addTextChangedListener(carWatcher);
        model.addTextChangedListener(carWatcher);
        year.addTextChangedListener(carWatcher);
        litres.addTextChangedListener(new SimpleWatcher(() -> {
            if (!settingLitres) litresTyped = true;
            showFuel();
        }));

        // Fuel use: - / + by 0.1 (hold to repeat) and a slider. Both count as the driver's own number.
        NumberStepper.holdToRepeat(findViewById(R.id.regLitresMinus), () -> nudgeLitres(-0.1));
        NumberStepper.holdToRepeat(findViewById(R.id.regLitresPlus), () -> nudgeLitres(+0.1));
        slider.setMax(FuelUse.SLIDER_STEPS);
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int progress, boolean fromUser) {
                if (!fromUser) return;
                s.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                litres.setText(Fmt.number(FuelUse.fromSlider(progress), 1));
            }
            @Override public void onStartTrackingTouch(SeekBar s) { }
            @Override public void onStopTrackingTouch(SeekBar s) { }
        });
        showFuel();

        // Optional photo, first run only (Profile changes it later).
        findViewById(R.id.regAvatarBox).setOnClickListener(v -> {
            try {
                startActivityForResult(ProfilePhoto.pickIntent(), PICK_PHOTO);
            } catch (android.content.ActivityNotFoundException e) {
                Toast.makeText(this, "No photo picker on this phone.", Toast.LENGTH_SHORT).show();
            }
        });
        showAvatar(ProfilePhoto.load(this));

        version.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View v, int pos, long id) {
                if (pos == selectedVersion || pos >= options.size()) return; // ours, not a tap
                selectedVersion = pos;
                litresTyped = false;
                fetchLitres(options.get(pos));
            }
            @Override public void onNothingSelected(AdapterView<?> parent) { }
        });

        findViewById(R.id.regSave).setOnClickListener(v -> save());
        if (editing) scheduleLookup();

        Motion.riseIn(findViewById(R.id.regWelcome), findViewById(R.id.regNameBox),
                findViewById(R.id.regCarHeader), findViewById(R.id.regFuelHeader), findViewById(R.id.regFuelCard));
    }

    // ---------- photo ----------

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != PICK_PHOTO || resultCode != RESULT_OK || data == null || data.getData() == null) return;
        android.net.Uri uri = data.getData();
        net.execute(() -> {
            android.graphics.Bitmap b;
            try { b = ProfilePhoto.save(getApplicationContext(), uri); }
            catch (Exception e) { b = null; }
            android.graphics.Bitmap result = b;
            main.post(() -> {
                if (isDestroyed()) return;
                if (result == null) {
                    Toast.makeText(this, "Couldn't open that photo. Try another one.", Toast.LENGTH_SHORT).show();
                } else {
                    showAvatar(result);
                    Motion.pop(findViewById(R.id.regAvatarBox));
                }
            });
        });
    }

    private void showAvatar(android.graphics.Bitmap b) {
        if (b == null) return; // keeps the person icon from the layout
        avatar.setImageBitmap(b);
        avatar.setImageTintList(null);
        avatar.setPadding(0, 0, 0, 0);
        avatar.setScaleType(ImageView.ScaleType.CENTER_CROP);
    }

    // ---------- fuel use ----------

    private void nudgeLitres(double by) {
        double l = num(litres);
        if (l <= 0) l = 8.0; // empty: start from a typical car
        double next = Math.round(Math.max(FuelUse.MIN, Math.min(FuelUse.MAX, l + by)) * 10) / 10.0;
        litres.setText(Fmt.number(next, 1)); // the driver's own number now
        litres.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
        Motion.pulse(litres);
    }

    /** The slider, rating and mpg follow the number in the box. */
    private void showFuel() {
        double l = num(litres);
        if (l < FuelUse.MIN || l > FuelUse.MAX) {
            rating.setVisibility(View.INVISIBLE);
            mpg.setText("");
            return;
        }
        slider.setProgress(FuelUse.toSlider(l));
        int level = FuelUse.rating(l);
        rating.setVisibility(View.VISIBLE);
        rating.setText(FuelUse.RATINGS[level]);
        rating.setTextColor(getColor(RATING_COLORS[level]));
        mpg.setText("≈ " + Fmt.number(FuelUse.mpgUs(l), 0) + " mpg (US)");
    }

    @Override
    protected void onDestroy() {
        main.removeCallbacksAndMessages(null);
        net.shutdownNow();
        super.onDestroy();
    }

    // ---------- lookup ----------

    private void scheduleLookup() {
        lookupGen++;
        main.removeCallbacks(lookupCar);
        main.postDelayed(lookupCar, LOOKUP_DELAY_MS);
    }

    /** Finds the car on fueleconomy.gov: makes for the year, models for the make, versions for the model. */
    private void lookupCar() {
        final int gen = lookupGen;
        final int y = yearValue();
        final String mk = make.getText().toString().trim();
        final String md = model.getText().toString().trim();
        if (y < FIRST_API_YEAR || y > maxYear()) { useTable(null); return; }
        if (!mk.isEmpty() && !md.isEmpty()) fuelHint.setText("Looking up your car on fueleconomy.gov…");

        net.execute(() -> {
            try {
                List<String> makes = FuelEconomyApi.makes(y);
                String apiMake = find(makes, mk);
                List<String> models = apiMake == null ? new ArrayList<>() : FuelEconomyApi.models(y, apiMake);
                List<FuelEconomyApi.Option> found = new ArrayList<>();
                if (apiMake != null && !md.isEmpty()) {
                    String exact = find(models, md);
                    if (exact != null) {
                        found.addAll(FuelEconomyApi.options(y, apiMake, exact));
                    } else {
                        // "CR-V" is listed as "CR-V 2WD" / "CR-V 4WD" in some years: try models that start with it.
                        int tried = 0;
                        for (String m : models) {
                            if (!norm(m).startsWith(norm(md)) || tried++ >= MAX_MODELS_TO_TRY) continue;
                            for (FuelEconomyApi.Option o : FuelEconomyApi.options(y, apiMake, m)) {
                                found.add(new FuelEconomyApi.Option(m + " · " + o.label, o.id));
                            }
                        }
                    }
                }
                main.post(() -> {
                    if (gen != lookupGen) return;
                    suggest(make, makes);
                    if (apiMake != null) suggest(model, models);
                    showOptions(found, !mk.isEmpty() && !md.isEmpty());
                });
            } catch (IOException e) {
                main.post(() -> { if (gen == lookupGen) useTable(e); });
            }
        });
    }

    private void showOptions(List<FuelEconomyApi.Option> found, boolean carTyped) {
        options = found;
        if (found.isEmpty()) {
            if (carTyped) {
                useTable(null);
                if (FuelTable.lookup(make.getText().toString(), model.getText().toString(), yearValue()) <= 0) {
                    fuelHint.setText("Couldn't find this car on fueleconomy.gov. Check the spelling, or type your own L/100 km.");
                }
            } else {
                versionBox.setVisibility(View.GONE);
            }
            return;
        }
        int pick = 0;
        for (int i = 0; i < found.size(); i++) if (found.get(i).label.equals(chosenTrim)) pick = i;
        ArrayAdapter<FuelEconomyApi.Option> a = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, found);
        a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        selectedVersion = pick;
        version.setAdapter(a);
        version.setSelection(pick);
        versionBox.setVisibility(View.VISIBLE);
        fetchLitres(found.get(pick));
    }

    private void fetchLitres(FuelEconomyApi.Option o) {
        final int gen = lookupGen;
        chosenTrim = o.label;
        fuelHint.setText("Looking up fuel use…");
        net.execute(() -> {
            try {
                float l = FuelEconomyApi.cityLitres(o.id);
                main.post(() -> {
                    if (gen != lookupGen) return;
                    if (l < 0) {
                        fuelHint.setText("This is an electric car, so there's no gas figure. Type your own L/100 km.");
                    } else if (l == 0) {
                        fuelHint.setText("fueleconomy.gov has no city figure for this version. Type your own L/100 km.");
                    } else if (litresTyped) {
                        fuelHint.setText("fueleconomy.gov says " + Fmt.number(l, 1) + " L/100 km city. Keeping your number.");
                    } else {
                        setLitres(l);
                        fuelHint.setText("City fuel use from fueleconomy.gov (US EPA). Change it if you know your real number.");
                    }
                });
            } catch (IOException e) {
                main.post(() -> { if (gen == lookupGen) useTable(e); });
            }
        });
    }

    /**
     * Falls back to the built-in estimates.
     * @param failure why fueleconomy.gov gave no answer, or null when it simply doesn't know the car
     */
    private void useTable(IOException failure) {
        boolean failed = failure != null;
        versionBox.setVisibility(View.GONE);
        options = new ArrayList<>();
        chosenTrim = "";
        if (failed) suggest(model, FuelTable.models(make.getText().toString()));
        String prefix = failure == null ? ""
                : failure instanceof FuelEconomyApi.ServiceException
                ? "fueleconomy.gov isn't answering right now. "
                : "Couldn't reach fueleconomy.gov. Check your connection. ";
        float l = FuelTable.lookup(make.getText().toString(), model.getText().toString(), yearValue());
        if (l > 0) {
            if (!litresTyped) setLitres(l);
            fuelHint.setText(prefix + "Built-in estimate for this car. Change it if you know your real number.");
        } else {
            if (!litresTyped) {
                settingLitres = true;
                litres.setText("");
                settingLitres = false;
            }
            fuelHint.setText(prefix + "Fuel use fills in once your car is found. Type your own if you know it.");
        }
    }

    private void setLitres(float l) {
        settingLitres = true;
        litres.setText(Fmt.number(l, 1));
        settingLitres = false;
    }

    // ---------- save ----------

    private void save() {
        String n = name.getText().toString().trim();
        String mk = make.getText().toString().trim();
        String md = model.getText().toString().trim();
        int y = yearValue();
        int maxYear = maxYear();
        float l = (float) num(litres);

        String problem = null;
        if (n.isEmpty()) problem = "Enter your name.";
        else if (mk.isEmpty()) problem = "Enter your vehicle make.";
        else if (md.isEmpty()) problem = "Enter your vehicle model.";
        else if (y < 1980 || y > maxYear) problem = "Enter a year between 1980 and " + maxYear + ".";
        else if (l < 2 || l > 30) problem = "Enter your car's fuel use in L/100 km (for example 8.5).";
        if (problem != null) {
            error.setText(problem);
            error.setVisibility(View.VISIBLE);
            return;
        }

        Profile p = Profile.load(this); // keeps the name when only the car is edited
        p.name = n; p.make = mk; p.model = md; p.year = y;
        p.trim = versionBox.getVisibility() == View.VISIBLE ? chosenTrim : "";
        p.save(this);
        Rules r = Prefs.loadRules(this);
        r.litresPer100 = l;
        Prefs.saveRules(this, r);

        if (!editing) startActivity(new Intent(this, MainActivity.class));
        finish();
    }

    // ---------- helpers ----------

    private void suggest(AutoCompleteTextView field, List<String> items) {
        field.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_dropdown_item_1line, items));
    }

    /** The list entry that matches what was typed, ignoring case, spaces and dashes. */
    private static String find(List<String> list, String typed) {
        String t = norm(typed);
        if (t.isEmpty()) return null;
        for (String s : list) if (norm(s).equals(t)) return s;
        return null;
    }

    private static String norm(String s) {
        return s.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
    }

    private static int maxYear() {
        return Calendar.getInstance().get(Calendar.YEAR) + 1;
    }

    private int yearValue() {
        try { return Integer.parseInt(year.getText().toString().trim()); }
        catch (NumberFormatException e) { return 0; }
    }

    private static double num(EditText e) {
        try { return Double.parseDouble(e.getText().toString().trim().replace(',', '.')); }
        catch (NumberFormatException ex) { return 0; }
    }
}
