package ca.gokul.ordercheck;

import android.annotation.TargetApi;
import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.KeyEvent;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.window.OnBackInvokedCallback;
import android.window.OnBackInvokedDispatcher;

public class MainActivity extends Activity {

    private static final long MENU_ANIM_MS = 200;

    private EditText pay, km, mins;
    private TextView verdictTitle, verdictSubtitle, gasCostText, leftOverText, perHourText, autoStatus, verdictEmpty;
    private LinearLayout verdictCard, autoCard, verdictInner1, verdictInner2, verdictInner3;
    private TextView menuName, menuCar;
    private View menuDrawer, menuScrim;
    private Button autoButton;
    private Rules rules;
    /** Android 13+: closes the side menu on Back while it is open (an OnBackInvokedCallback). */
    private Object menuBackCallback;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!Profile.load(this).isComplete()) {
            startActivity(new Intent(this, RegisterActivity.class));
            finish();
            return;
        }
        setContentView(R.layout.activity_main);

        pay = findViewById(R.id.pay);
        km = findViewById(R.id.km);
        mins = findViewById(R.id.mins);
        verdictTitle = findViewById(R.id.verdictTitle);
        verdictSubtitle = findViewById(R.id.verdictSubtitle);
        gasCostText = findViewById(R.id.gasCostText);
        leftOverText = findViewById(R.id.leftOverText);
        perHourText = findViewById(R.id.perHourText);
        verdictCard = findViewById(R.id.verdictCard);
        verdictInner1 = findViewById(R.id.verdictInner1);
        verdictInner2 = findViewById(R.id.verdictInner2);
        verdictInner3 = findViewById(R.id.verdictInner3);
        verdictEmpty = findViewById(R.id.verdictEmpty);
        autoCard = findViewById(R.id.autoCard);
        autoStatus = findViewById(R.id.autoStatus);
        autoButton = findViewById(R.id.autoButton);
        menuDrawer = findViewById(R.id.menuDrawer);
        menuScrim = findViewById(R.id.menuScrim);
        menuName = findViewById(R.id.menuName);
        menuCar = findViewById(R.id.menuCar);

        // Left side menu
        findViewById(R.id.menuButton).setOnClickListener(v -> openMenu());
        menuScrim.setOnClickListener(v -> closeMenu());
        findViewById(R.id.menuEditCar).setOnClickListener(v -> openFromMenu(
                new Intent(this, RegisterActivity.class).putExtra(RegisterActivity.EXTRA_EDIT, true)));
        findViewById(R.id.menuRules).setOnClickListener(v -> openFromMenu(new Intent(this, RulesActivity.class)));
        findViewById(R.id.menuCarItem).setOnClickListener(v -> openFromMenu(new Intent(this, CarActivity.class)));
        findViewById(R.id.menuLastRead).setOnClickListener(v -> openFromMenu(new Intent(this, LastReadActivity.class)));

        rules = Prefs.loadRules(this);

        TextWatcher offerWatcher = new SimpleWatcher(this::update);
        pay.addTextChangedListener(offerWatcher);
        km.addTextChangedListener(offerWatcher);
        mins.addTextChangedListener(offerWatcher);

        findViewById(R.id.clear).setOnClickListener(v -> {
            pay.setText(""); km.setText(""); mins.setText("");
            pay.requestFocus();
        });
        autoButton.setOnClickListener(v ->
                startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));

        // Version number
        TextView versionText = new TextView(this);
        versionText.setText("Version " + appVersion());
        versionText.setTextColor(getColor(R.color.text_secondary));
        versionText.setTextSize(10f);
        versionText.setGravity(android.view.Gravity.CENTER);
        
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 
                LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 16, 0, 0);
        
        // Find the root LinearLayout and add the version text at the end
        LinearLayout root = (LinearLayout) findViewById(R.id.autoCard).getParent();
        root.addView(versionText, lp);

        update();
    }

    @Override
    protected void onResume() {
        super.onResume();

        // Pick up changes from the Rules, Car and profile screens.
        Profile profile = Profile.load(this);
        ((TextView) findViewById(R.id.title)).setText(profile.name + ", is this order worth it?");
        menuName.setText(profile.name);
        menuCar.setText(profile.car());
        rules = Prefs.loadRules(this);
        update();

        boolean on = isServiceOn();
        autoStatus.setText(on
                ? "Auto-read is ON. Open Uber Driver and offers will get a bubble."
                : "Auto-read is OFF.");
        autoButton.setText(on ? "Accessibility settings" : "Turn on auto-read");
        
        // Hide the card if it's on, otherwise show it so they can turn it on
        autoCard.setVisibility(on ? android.view.View.GONE : android.view.View.VISIBLE);
    }

    /** versionName from app/build.gradle, so the screen always matches the release. */
    private String appVersion() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "?";
        }
    }

    // ---------- back closes the side menu ----------
    // Android 13+ uses OnBackInvokedCallback (android:enableOnBackInvokedCallback in the
    // manifest); Android 10-12 still send the Back key.

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK && isMenuOpen()) {
            closeMenu();
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    private boolean isMenuOpen() {
        return menuDrawer != null && menuDrawer.getVisibility() == View.VISIBLE;
    }

    private void listenForBack(boolean on) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) listenForBack33(on);
    }

    @TargetApi(Build.VERSION_CODES.TIRAMISU)
    private void listenForBack33(boolean on) {
        OnBackInvokedDispatcher d = getOnBackInvokedDispatcher();
        if (on && menuBackCallback == null) {
            OnBackInvokedCallback cb = this::closeMenu;
            menuBackCallback = cb;
            d.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, cb);
        } else if (!on && menuBackCallback != null) {
            d.unregisterOnBackInvokedCallback((OnBackInvokedCallback) menuBackCallback);
            menuBackCallback = null;
        }
    }

    // ---------- side menu ----------

    private void openMenu() {
        if (menuDrawer.getVisibility() == View.VISIBLE) return;
        listenForBack(true);
        menuDrawer.setVisibility(View.VISIBLE);
        menuScrim.setVisibility(View.VISIBLE);
        menuDrawer.post(() -> {
            menuDrawer.setTranslationX(-menuDrawer.getWidth());
            menuDrawer.animate().translationX(0).setDuration(MENU_ANIM_MS).start();
        });
        menuScrim.setAlpha(0f);
        menuScrim.animate().alpha(1f).setDuration(MENU_ANIM_MS).start();
    }

    private void closeMenu() {
        listenForBack(false);
        menuScrim.animate().alpha(0f).setDuration(MENU_ANIM_MS)
                .withEndAction(() -> menuScrim.setVisibility(View.GONE)).start();
        menuDrawer.animate().translationX(-menuDrawer.getWidth()).setDuration(MENU_ANIM_MS)
                .withEndAction(() -> menuDrawer.setVisibility(View.GONE)).start();
    }

    private void openFromMenu(Intent screen) {
        startActivity(screen);
        // Close it behind the new screen so it's shut when they come back.
        listenForBack(false);
        menuDrawer.animate().cancel();
        menuScrim.animate().cancel();
        menuDrawer.setVisibility(View.GONE);
        menuScrim.setVisibility(View.GONE);
    }

    private void setVerdictInnerBg(int resId) {
        int pL = verdictInner1.getPaddingLeft();
        int pT = verdictInner1.getPaddingTop();
        int pR = verdictInner1.getPaddingRight();
        int pB = verdictInner1.getPaddingBottom();
        verdictInner1.setBackgroundResource(resId);
        verdictInner2.setBackgroundResource(resId);
        verdictInner3.setBackgroundResource(resId);
        verdictInner1.setPadding(pL, pT, pR, pB);
        verdictInner2.setPadding(pL, pT, pR, pB);
        verdictInner3.setPadding(pL, pT, pR, pB);
    }

    private void update() {
        double p = num(pay), k = num(km), m = num(mins);
        Verdict v = Verdict.of(p, k, m, rules);
        if (v == null) {
            verdictCard.setVisibility(android.view.View.GONE);
            verdictEmpty.setVisibility(android.view.View.VISIBLE);
            return;
        }
        
        verdictCard.setVisibility(android.view.View.VISIBLE);
        verdictEmpty.setVisibility(android.view.View.GONE);
        
        verdictTitle.setText(v.label());
        verdictSubtitle.setText(Fmt.money(v.perKm) + " per km");

        gasCostText.setText(Fmt.money(v.gas));
        leftOverText.setText(Fmt.money(v.profit));
        perHourText.setText(Fmt.perHour(v.perHour));

        switch (v.call) {
            case ACCEPT:
                verdictCard.setBackgroundResource(R.drawable.bg_verdict_accept);
                verdictTitle.setTextColor(getColor(R.color.verdict_accept_text));
                verdictSubtitle.setTextColor(getColor(R.color.verdict_accept_text));
                setVerdictInnerBg(R.drawable.bg_verdict_accept_inner);
                break;
            case OK:
                verdictCard.setBackgroundResource(R.drawable.bg_verdict_ok);
                verdictTitle.setTextColor(getColor(R.color.verdict_ok_text));
                verdictSubtitle.setTextColor(getColor(R.color.verdict_ok_text));
                setVerdictInnerBg(R.drawable.bg_verdict_ok_inner);
                break;
            case DECLINE:
            default:
                verdictCard.setBackgroundResource(R.drawable.bg_verdict_decline);
                verdictTitle.setTextColor(getColor(R.color.verdict_decline_text));
                verdictSubtitle.setTextColor(getColor(R.color.verdict_decline_text));
                setVerdictInnerBg(R.drawable.bg_verdict_decline_inner);
                break;
        }
    }

    private boolean isServiceOn() {
        String enabled = Settings.Secure.getString(getContentResolver(),
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        if (TextUtils.isEmpty(enabled)) return false;
        String me = new ComponentName(this, OfferReaderService.class).flattenToString();
        for (String s : enabled.split(":")) if (s.equalsIgnoreCase(me)) return true;
        return false;
    }

    private static double num(EditText e) {
        try { return Double.parseDouble(e.getText().toString().trim().replace(',', '.')); }
        catch (NumberFormatException ex) { return 0; }
    }

    private static final class SimpleWatcher implements TextWatcher {
        private final Runnable r;
        SimpleWatcher(Runnable r) { this.r = r; }
        @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
        @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
        @Override public void afterTextChanged(Editable s) { r.run(); }
    }
}
