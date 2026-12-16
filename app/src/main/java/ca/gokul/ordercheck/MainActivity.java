package ca.gokul.ordercheck;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;
import android.text.TextWatcher;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

public class MainActivity extends Activity {

    private EditText pay, km, mins;
    private TextView verdictTitle, verdictSubtitle, gasCostText, leftOverText, perHourText, autoStatus, verdictEmpty;
    private LinearLayout verdictCard, autoCard, verdictInner1, verdictInner2, verdictInner3;
    private Button autoButton;
    private TextView autoPill;
    private ImageView verdictIcon;
    private Rules rules;
    private ImageView avatarPhoto;
    private LinearLayout chipRow;
    private View placeCard;
    private TextView placeHint;
    private RuleScaleView placeScale;
    private TextView avatarLetter;
    /** The verdict last shown, so the card pops only when it changes. */
    private Verdict.Call shownCall;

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
        autoPill = findViewById(R.id.autoPill);
        verdictIcon = findViewById(R.id.verdictIcon);

        // The gear opens Settings: profile, rules, car, auto-read, last screen read, about.
        findViewById(R.id.settingsButton).setOnClickListener(v ->
                startActivity(new Intent(this, SettingsActivity.class)));
        avatarPhoto = findViewById(R.id.avatarPhoto);
        avatarPhoto.setClipToOutline(true); // round, from the oval background
        avatarLetter = findViewById(R.id.avatarLetter);
        chipRow = findViewById(R.id.chipRow);
        placeCard = findViewById(R.id.placeCard);
        placeHint = findViewById(R.id.placeHint);
        placeScale = findViewById(R.id.placeScale);
        placeScale.setInteractive(false);
        placeCard.setOnClickListener(v -> startActivity(new Intent(this, RulesActivity.class)));
        findViewById(R.id.avatar).setOnClickListener(v ->
                startActivity(new Intent(this, ProfileActivity.class)));

        rules = Prefs.loadRules(this);

        TextWatcher offerWatcher = new SimpleWatcher(this::update);
        pay.addTextChangedListener(offerWatcher);
        km.addTextChangedListener(offerWatcher);
        mins.addTextChangedListener(offerWatcher);

        findViewById(R.id.clear).setOnClickListener(v -> {
            pay.setText(""); km.setText(""); mins.setText("");
            pay.requestFocus();
        });
        View.OnClickListener openAccessibility = v ->
                startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
        autoButton.setOnClickListener(openAccessibility);
        autoPill.setOnClickListener(openAccessibility); // tap the pill to turn it off

        // Version number
        TextView versionText = new TextView(this);
        versionText.setText("Version " + appVersion());
        versionText.setTextColor(getColor(R.color.text_secondary));
        versionText.setTextSize(12f);
        versionText.setGravity(android.view.Gravity.CENTER);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Math.round(20 * getResources().getDisplayMetrics().density);
        ((LinearLayout) findViewById(R.id.homeContent)).addView(versionText, lp);

        // Cards rise in, one after another.
        LinearLayout content = findViewById(R.id.homeContent);
        View[] parts = new View[content.getChildCount()];
        for (int i = 0; i < parts.length; i++) parts[i] = content.getChildAt(i);
        Motion.riseIn(parts);

        update();
    }

    @Override
    protected void onResume() {
        super.onResume();

        // Pick up changes from the Rules, Car and profile screens.
        Profile profile = Profile.load(this);
        ((TextView) findViewById(R.id.title)).setText("Hi " + profile.name + ",");
        android.graphics.Bitmap photo = ProfilePhoto.load(this);
        avatarPhoto.setImageBitmap(photo);
        avatarLetter.setText(photo == null && !profile.name.isEmpty()
                ? profile.name.substring(0, 1).toUpperCase(java.util.Locale.ROOT) : "");
        rules = Prefs.loadRules(this);
        showChips();
        update();

        boolean on = OfferReaderService.isOn(this);
        // On: a small pill at the top. Off: a card asking to turn it on.
        autoStatus.setText("Auto-read is off");
        autoPill.setVisibility(on ? View.VISIBLE : View.GONE);
        autoCard.setVisibility(on ? View.GONE : View.VISIBLE);
    }

    /** versionName from app/build.gradle, so the screen always matches the release. */
    private String appVersion() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "?";
        }
    }

    /** Rules, gas and car at a glance under the greeting, in two rows; each opens the screen that changes it. */
    private void showChips() {
        chipRow.removeAllViews();
        LinearLayout rules1 = chipLine(false), rest = chipLine(true);
        chip(rules1, getColor(R.color.verdict_decline_bg), "Decline < " + Fmt.perKm(rules.minPerKm), RulesActivity.class);
        chip(rules1, getColor(R.color.verdict_accept_bg), "Accept ≥ " + Fmt.perKm(rules.goodPerKm), RulesActivity.class);
        chip(rest, getColor(R.color.tile_gas), "Gas $" + Fmt.number(rules.gasPrice, 3) + "/L", GasPriceActivity.class);
        chip(rest, getColor(R.color.tile_car), Fmt.number(rules.litresPer100, 1) + " L/100 km", CarActivity.class);
        if (rules.minPayout > 0) chip(rest, getColor(R.color.verdict_ok_bg), "Min " + Fmt.money(rules.minPayout), RulesActivity.class);
    }

    private LinearLayout chipLine(boolean second) {
        LinearLayout line = new LinearLayout(this);
        line.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        if (second) lp.topMargin = Math.round(8 * getResources().getDisplayMetrics().density);
        chipRow.addView(line, lp);
        return line;
    }

    private void chip(LinearLayout line, int tint, String text, Class<?> screen) {
        float d = getResources().getDisplayMetrics().density;
        TextView c = new TextView(this);
        android.text.SpannableString t = new android.text.SpannableString("●  " + text);
        t.setSpan(new android.text.style.ForegroundColorSpan(tint), 0, 1, 0);
        c.setText(t);
        c.setTextColor(getColor(R.color.text_primary));
        c.setTextSize(13f);
        c.setSingleLine(true);
        c.setEllipsize(android.text.TextUtils.TruncateAt.END);
        c.setGravity(android.view.Gravity.CENTER);
        int h = Math.round(10 * d), v = Math.round(8 * d);
        c.setPadding(h, v, h, v);
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setCornerRadius(99 * d);
        bg.setColor((0x1F << 24) | (tint & 0xFFFFFF));
        bg.setStroke(Math.round(d), (0x59 << 24) | (tint & 0xFFFFFF));
        c.setBackground(bg);
        android.graphics.drawable.GradientDrawable mask = new android.graphics.drawable.GradientDrawable();
        mask.setCornerRadius(99 * d);
        mask.setColor(0xFFFFFFFF);
        c.setForeground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf((0x40 << 24) | (tint & 0xFFFFFF)), null, mask));
        c.setOnClickListener(x -> startActivity(new Intent(this, screen)));
        c.setContentDescription(text + ". Tap to change.");
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        if (line.getChildCount() > 0) lp.setMarginStart(Math.round(8 * d));
        line.addView(c, lp);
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
            verdictCard.setVisibility(View.GONE);
            verdictEmpty.setVisibility(View.VISIBLE);
            placeCard.setVisibility(View.GONE);
            shownCall = null;
            return;
        }

        verdictCard.setVisibility(View.VISIBLE);
        verdictEmpty.setVisibility(View.GONE);
        // A new verdict pops in; the same one just updates its numbers.
        if (v.call != shownCall) {
            Motion.pop(verdictCard);
            if (placeCard.getVisibility() != View.VISIBLE) Motion.riseIn(placeCard);
        }
        shownCall = v.call;

        // Where it sits on the $/km scale, and how far it is from the next verdict.
        placeCard.setVisibility(View.VISIBLE);
        placeScale.setRules(rules);
        placeScale.setProbe(v.perKm);
        placeHint.setText(OfferHint.of(v, rules));
        placeHint.setTextColor(v.color());

        verdictTitle.setText(v.label());
        verdictSubtitle.setText(Fmt.money(v.perKm) + " per km");

        gasCostText.setText(Fmt.money(v.gas));
        leftOverText.setText(Fmt.money(v.profit));
        perHourText.setText(Fmt.perHour(v.perHour));

        switch (v.call) {
            case ACCEPT:
                verdictCard.setBackgroundResource(R.drawable.bg_verdict_accept);
                verdictIcon.setImageResource(R.drawable.ic_verdict_accept);
                verdictTitle.setTextColor(getColor(R.color.verdict_accept_text));
                verdictSubtitle.setTextColor(getColor(R.color.verdict_accept_text));
                setVerdictInnerBg(R.drawable.bg_verdict_accept_inner);
                break;
            case OK:
                verdictCard.setBackgroundResource(R.drawable.bg_verdict_ok);
                verdictIcon.setImageResource(R.drawable.ic_verdict_ok);
                verdictTitle.setTextColor(getColor(R.color.verdict_ok_text));
                verdictSubtitle.setTextColor(getColor(R.color.verdict_ok_text));
                setVerdictInnerBg(R.drawable.bg_verdict_ok_inner);
                break;
            case DECLINE:
            default:
                verdictCard.setBackgroundResource(R.drawable.bg_verdict_decline);
                verdictIcon.setImageResource(R.drawable.ic_verdict_decline);
                verdictTitle.setTextColor(getColor(R.color.verdict_decline_text));
                verdictSubtitle.setTextColor(getColor(R.color.verdict_decline_text));
                setVerdictInnerBg(R.drawable.bg_verdict_decline_inner);
                break;
        }
    }


    private static double num(EditText e) {
        try { return Double.parseDouble(e.getText().toString().trim().replace(',', '.')); }
        catch (NumberFormatException ex) { return 0; }
    }
}
