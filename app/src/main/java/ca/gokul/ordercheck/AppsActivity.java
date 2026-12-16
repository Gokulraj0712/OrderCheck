package ca.gokul.ordercheck;

import android.app.Activity;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

import java.util.Set;

/**
 * Apps, from Settings: the gig apps auto-read watches ({@link GigApps}), each with a switch,
 * and whether it's on this phone. Installed apps show their own icon, read from the phone. All are on by default; turned-off ones are kept in prefs.
 */
public class AppsActivity extends Activity {

    private LinearLayout list;
    private TextView summary;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_apps);
        ((TextView) findViewById(R.id.screenTitle)).setText("Apps");
        findViewById(R.id.backButton).setOnClickListener(v -> finish());
        list = findViewById(R.id.appsList);
        summary = findViewById(R.id.appsSummary);
        Motion.riseIn(list);
    }

    @Override
    protected void onResume() {
        super.onResume();
        show();
    }

    private void show() {
        list.removeAllViews();
        Set<String> off = Prefs.appsOff(this);
        int[] tints = {R.color.tile_profile, R.color.tile_car, R.color.tile_gas, R.color.tile_rules,
                R.color.tile_history, R.color.tile_lastread, R.color.tile_about, R.color.tile_apps};
        int i = 0;
        for (GigApps.App app : GigApps.ALL) {
            if (i > 0) {
                View line = new View(this);
                line.setBackgroundColor(0x14FFFFFF);
                LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1));
                llp.setMarginStart(dp(70));
                list.addView(line, llp);
            }
            list.addView(row(app, getColor(tints[i % tints.length]), !off.contains(app.pkg)));
            i++;
        }
        showSummary();
    }

    private void showSummary() {
        Set<String> off = Prefs.appsOff(this);
        int on = 0, here = 0;
        for (GigApps.App a : GigApps.ALL) {
            if (!off.contains(a.pkg)) on++;
            if (installed(a.pkg)) here++;
        }
        summary.setText("Auto-read watches " + on + " of " + GigApps.ALL.size() + " apps. "
                + (here == 0 ? "None of them are on this phone yet."
                : here == 1 ? "1 of them is on this phone." : here + " of them are on this phone."));
    }

    private View row(GigApps.App app, int tint, boolean on) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(14), dp(12), dp(10), dp(12));

        // The app's own icon, as the phone has it (Order Check ships no logos); the first
        // letter in a rounded square of its colour when the app isn't installed.
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(dp(44), dp(44));
        blp.setMarginEnd(dp(12));
        android.graphics.drawable.Drawable icon = icon(app.pkg);
        if (icon != null) {
            android.widget.ImageView logo = new android.widget.ImageView(this);
            logo.setImageDrawable(icon);
            logo.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
            GradientDrawable clip = new GradientDrawable();
            clip.setCornerRadius(dp(14));
            clip.setColor(0x14FFFFFF);
            logo.setBackground(clip);
            logo.setClipToOutline(true);
            logo.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            row.addView(logo, blp);
        } else {
            TextView badge = text(app.shortName.substring(0, 1), 20, tint, true);
            badge.setGravity(Gravity.CENTER);
            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(dp(14));
            bg.setColor((0x2E << 24) | (tint & 0xFFFFFF));
            badge.setBackground(bg);
            badge.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            row.addView(badge, blp);
        }

        LinearLayout mid = new LinearLayout(this);
        mid.setOrientation(LinearLayout.VERTICAL);
        mid.addView(text(app.name, 16, getColor(R.color.text_primary), true));
        boolean here = icon != null;
        mid.addView(text(here ? "● On this phone" : "Not on this phone", 12,
                here ? getColor(R.color.verdict_accept_bg) : getColor(R.color.text_secondary), false));
        row.addView(mid, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        Switch sw = new Switch(this);
        sw.setChecked(on);
        int mint = getColor(R.color.verdict_accept_bg);
        sw.setThumbTintList(new ColorStateList(new int[][] {{android.R.attr.state_checked}, {}},
                new int[] {mint, 0xFFB8C7C0}));
        sw.setTrackTintList(new ColorStateList(new int[][] {{android.R.attr.state_checked}, {}},
                new int[] {(0x66 << 24) | (mint & 0xFFFFFF), 0x33FFFFFF}));
        sw.setContentDescription("Read offers in " + app.name);
        sw.setOnCheckedChangeListener((b, checked) -> {
            Prefs.setAppOn(this, app.pkg, checked);
            row.setAlpha(checked ? 1f : 0.55f);
            showSummary();
        });
        row.addView(sw);
        row.setAlpha(on ? 1f : 0.55f);
        row.setOnClickListener(v -> sw.toggle());
        return row;
    }

    /** The installed app's icon, or null if it isn't on this phone. */
    private android.graphics.drawable.Drawable icon(String pkg) {
        try {
            return getPackageManager().getApplicationIcon(pkg);
        } catch (PackageManager.NameNotFoundException e) {
            return null;
        }
    }

    private boolean installed(String pkg) {
        try {
            getPackageManager().getPackageInfo(pkg, 0);
            return true;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    private TextView text(String s, float sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
