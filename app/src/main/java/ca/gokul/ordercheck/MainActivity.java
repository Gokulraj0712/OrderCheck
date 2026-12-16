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
    private TextView verdictTitle, verdictSubtitle, gasCostText, leftOverText, perHourText, autoStatus;
    private LinearLayout verdictEmpty;
    /** What the empty card shows now, so it only animates when that changes. */
    private String emptyState = "";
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

    // ---------- the card before there's a verdict ----------

    /**
     * Nothing typed: three example offers (one per verdict, worked out from your rules) to try.
     * Only km: the payouts that make it OK or an Accept. Only a payout: how far you can drive.
     * Each line is tappable and fills in the missing number.
     */
    private void showEmpty(double p, double k) {
        String state = k > 0 ? "km" : p > 0 ? "pay" : "none";
        boolean changed = !state.equals(emptyState);
        emptyState = state;
        verdictEmpty.removeAllViews();
        int green = getColor(R.color.verdict_accept_bg), amber = getColor(R.color.verdict_ok_bg),
                red = getColor(R.color.verdict_decline_bg);

        if (k > 0) {
            double ok = OfferTargets.okFrom(k, rules), accept = OfferTargets.acceptFrom(k, rules);
            emptyTitle("For " + Fmt.km(k), "Payouts and what they get. Tap one to try it.");
            if (ok > 0) targetRow(red, "Decline", "under " + Fmt.money(ok), null);
            if (OfferTargets.hasOk(rules) && accept > ok) {
                targetRow(amber, "OK, barely", Fmt.money(ok) + " to " + Fmt.money(accept - 0.01),
                        () -> pay.setText(Fmt.number(ok, 2)));
            }
            targetRow(green, "Accept", Fmt.money(accept) + " or more",
                    () -> pay.setText(Fmt.number(accept, 2)));
        } else if (p > 0) {
            double acceptKm = OfferTargets.acceptUpTo(p, rules), okKm = OfferTargets.okUpTo(p, rules);
            emptyTitle("For " + Fmt.money(p), "How far you can drive for it. Tap one to try it.");
            if (okKm == 0) {
                targetRow(red, "Decline", "under your " + Fmt.money(rules.minPayout) + " minimum payout", null);
            } else {
                if (acceptKm >= 0.1) {
                    targetRow(green, "Accept", "up to " + Fmt.km(acceptKm), () -> km.setText(Fmt.number(acceptKm, 1)));
                }
                if (okKm < 0) {
                    targetRow(amber, "OK, barely", "over " + Fmt.km(acceptKm), null);
                } else {
                    if (okKm > acceptKm) {
                        targetRow(amber, "OK, barely", Fmt.km(acceptKm + 0.1) + " to " + Fmt.km(okKm),
                                () -> km.setText(Fmt.number(okKm, 1)));
                    }
                    targetRow(red, "Decline", "over " + Fmt.km(okKm), null);
                }
            }
        } else {
            emptyTitle("What's it worth?", "Type the payout and km from the offer card, or try one of these:");
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            rlp.topMargin = dp(14);
            verdictEmpty.addView(row, rlp);
            double tripKm = 9.2;
            double accept = OfferTargets.acceptFrom(tripKm, rules), ok = OfferTargets.okFrom(tripKm, rules);
            example(row, Math.ceil(accept + 1.5), tripKm, 22);
            if (OfferTargets.hasOk(rules) && accept - ok >= 0.2) {
                example(row, Math.round((ok + accept) / 2 * 10) / 10.0, tripKm, 18);
            }
            if (ok >= 1) example(row, Math.floor(ok * 0.7 * 10) / 10.0, tripKm, 20);
        }
        if (changed) {
            verdictEmpty.setAlpha(0.35f);
            verdictEmpty.animate().alpha(1f).setDuration(220).start();
        }
    }

    private void emptyTitle(String title, String sub) {
        TextView t = new TextView(this);
        t.setText(title);
        t.setTextColor(getColor(R.color.text_primary));
        t.setTextSize(19f);
        t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        verdictEmpty.addView(t);
        TextView s = new TextView(this);
        s.setText(sub);
        s.setTextColor(getColor(R.color.text_secondary));
        s.setTextSize(13f);
        s.setPadding(0, dp(2), 0, dp(4));
        verdictEmpty.addView(s);
    }

    /** One target: a dot and verdict in its colour, the payout or distance on the right. */
    private void targetRow(int color, String label, String value, Runnable fill) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), dp(11), dp(12), dp(11));
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setCornerRadius(dp(12));
        bg.setColor((0x1A << 24) | (color & 0xFFFFFF));
        bg.setStroke(dp(1), (0x40 << 24) | (color & 0xFFFFFF));
        row.setBackground(bg);

        View dot = new View(this);
        android.graphics.drawable.GradientDrawable d = new android.graphics.drawable.GradientDrawable();
        d.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        d.setColor(color);
        dot.setBackground(d);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(dp(10), dp(10));
        dlp.setMarginEnd(dp(10));
        row.addView(dot, dlp);
        TextView l = new TextView(this);
        l.setText(label);
        l.setTextColor(color);
        l.setTextSize(15f);
        l.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        row.addView(l, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        TextView v = new TextView(this);
        v.setText(value);
        v.setTextColor(getColor(R.color.text_primary));
        v.setTextSize(15f);
        v.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        row.addView(v);
        if (fill != null) {
            TextView arrow = new TextView(this);
            arrow.setText("›");
            arrow.setTextColor(color);
            arrow.setTextSize(20f);
            arrow.setPadding(dp(8), 0, 0, 0);
            row.addView(arrow);
            ripple(row, color);
            row.setOnClickListener(x -> fill.run());
            row.setContentDescription(label + ", " + value + ". Tap to try it.");
        } else {
            row.setContentDescription(label + ", " + value);
        }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(8);
        verdictEmpty.addView(row, lp);
    }

    /** An example offer to try, coloured by the verdict it gets with your rules. */
    private void example(LinearLayout parent, double payout, double tripKm, int minutes) {
        Verdict v = Verdict.of(payout, tripKm, minutes, rules);
        if (v == null) return;
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setGravity(android.view.Gravity.CENTER_HORIZONTAL);
        c.setPadding(dp(6), dp(12), dp(6), dp(12));
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setCornerRadius(dp(14));
        bg.setColor((0x1A << 24) | (v.color() & 0xFFFFFF));
        bg.setStroke(dp(1), (0x4D << 24) | (v.color() & 0xFFFFFF));
        c.setBackground(bg);

        TextView label = new TextView(this);
        label.setText(v.call == Verdict.Call.OK ? "OK" : v.label());
        label.setTextColor(v.color());
        label.setTextSize(12f);
        label.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        c.addView(label);
        TextView money = new TextView(this);
        money.setText(Fmt.money(payout));
        money.setTextColor(getColor(R.color.text_primary));
        money.setTextSize(18f);
        money.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        c.addView(money);
        TextView trip = new TextView(this);
        trip.setText(Fmt.km(tripKm) + " · " + Fmt.minutes(minutes));
        trip.setTextColor(getColor(R.color.text_secondary));
        trip.setTextSize(12f);
        c.addView(trip);

        ripple(c, v.color());
        c.setContentDescription("Try " + Fmt.money(payout) + " for " + Fmt.km(tripKm) + ": " + v.label());
        c.setOnClickListener(x -> {
            pay.setText(Fmt.number(payout, 2));
            km.setText(Fmt.number(tripKm, 1));
            mins.setText(String.valueOf(minutes));
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        if (parent.getChildCount() > 0) lp.setMarginStart(dp(8));
        parent.addView(c, lp);
    }

    private void ripple(View v, int color) {
        android.graphics.drawable.GradientDrawable mask = new android.graphics.drawable.GradientDrawable();
        mask.setCornerRadius(dp(14));
        mask.setColor(0xFFFFFFFF);
        v.setForeground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf((0x40 << 24) | (color & 0xFFFFFF)), null, mask));
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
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
            showEmpty(p, k);
            placeCard.setVisibility(View.GONE);
            shownCall = null;
            return;
        }

        verdictCard.setVisibility(View.VISIBLE);
        verdictEmpty.setVisibility(View.GONE);
        emptyState = "";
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
