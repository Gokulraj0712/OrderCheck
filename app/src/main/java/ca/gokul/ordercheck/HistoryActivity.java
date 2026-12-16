package ca.gokul.ordercheck;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.format.DateFormat;
import android.text.format.DateUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;

/**
 * History, from Settings: every offer the bubble showed, newest first, grouped by day, with
 * a summary (how many, the Accept / OK / Decline split, average $/km) for the chosen period.
 * Read-only apart from Clear history; the offer reader fills it in (see {@link History}).
 */
public class HistoryActivity extends Activity {

    private static final String[] PERIODS = {"Today", "7 days", "30 days", "All"};
    private static final String[] PERIOD_LABELS = {"Today", "Last 7 days", "Last 30 days", "All saved offers"};

    private int period = 0;
    private LinearLayout periods, bar, legend, stats, list;
    private TextView count, periodLabel, empty;
    private boolean animateIn = true;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_history);
        ((TextView) findViewById(R.id.screenTitle)).setText("History");
        findViewById(R.id.backButton).setOnClickListener(v -> finish());
        periods = findViewById(R.id.histPeriods);
        bar = findViewById(R.id.histBar);
        legend = findViewById(R.id.histLegend);
        stats = findViewById(R.id.histStats);
        list = findViewById(R.id.histList);
        count = findViewById(R.id.histCount);
        periodLabel = findViewById(R.id.histPeriodLabel);
        empty = findViewById(R.id.histEmpty);
        findViewById(R.id.histClear).setOnClickListener(v -> confirmClear());

        GradientDrawable barBg = new GradientDrawable();
        barBg.setCornerRadius(dp(5));
        barBg.setColor(0x14FFFFFF);
        bar.setBackground(barBg);
        bar.setClipToOutline(true);
    }

    @Override
    protected void onResume() {
        super.onResume();
        show();
    }

    private void show() {
        List<History.Entry> all = Prefs.loadHistory(this);
        List<History.Entry> shown = History.since(all, periodStart(period));
        History.Summary s = History.summarize(shown);

        showPeriods();
        count.setText(s.count == 0 ? "No offers" : s.count + (s.count == 1 ? " offer" : " offers"));
        periodLabel.setText(PERIOD_LABELS[period]);
        showBar(s);
        stats.removeAllViews();
        stat("Avg $/km", s.count == 0 ? "—" : Fmt.perKm(s.avgPerKm));
        stat("Avg payout", s.count == 0 ? "—" : Fmt.money(s.avgPayout));
        stat("Total km", s.count == 0 ? "—" : Fmt.km(s.totalKm));

        if (all.isEmpty()) {
            empty.setText("No offers yet. Turn on auto-read and go online in your gig app: every offer the bubble shows is listed here.");
            empty.setVisibility(View.VISIBLE);
        } else if (shown.isEmpty()) {
            empty.setText("No offers in this period. Try 7 days or All.");
            empty.setVisibility(View.VISIBLE);
        } else {
            empty.setVisibility(View.GONE);
        }
        showList(shown);

        if (animateIn) {
            Motion.riseIn(findViewById(R.id.histHero), list);
            animateIn = false;
        }
    }

    private void showPeriods() {
        periods.removeAllViews();
        int tint = getColor(R.color.tile_history);
        for (int i = 0; i < PERIODS.length; i++) {
            final int p = i;
            TextView c = text(PERIODS[i], 13, i == period ? tint : getColor(R.color.text_secondary), i == period);
            c.setGravity(Gravity.CENTER);
            c.setPadding(0, dp(8), 0, dp(8));
            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(dp(99));
            bg.setColor(i == period ? (0x26 << 24) | (tint & 0xFFFFFF) : 0x0FFFFFFF);
            bg.setStroke(dp(1), i == period ? (0x66 << 24) | (tint & 0xFFFFFF) : 0x1AFFFFFF);
            c.setBackground(bg);
            c.setOnClickListener(v -> {
                if (period == p) return;
                period = p;
                show();
                Motion.pulse(count);
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) lp.setMarginStart(dp(8));
            periods.addView(c, lp);
        }
    }

    /** The Accept / OK / Decline split as one bar, with counts under it. */
    private void showBar(History.Summary s) {
        bar.removeAllViews();
        legend.removeAllViews();
        int[] n = {s.accept, s.ok, s.decline};
        int[] colors = {getColor(R.color.verdict_accept_bg), getColor(R.color.verdict_ok_bg),
                getColor(R.color.verdict_decline_bg)};
        String[] names = {"Accept", "OK", "Decline"};
        for (int i = 0; i < 3; i++) {
            if (n[i] > 0) {
                View seg = new View(this);
                seg.setBackgroundColor(colors[i]);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, n[i]);
                if (bar.getChildCount() > 0) lp.setMarginStart(dp(2));
                bar.addView(seg, lp);
            }
            TextView l = text("●  " + n[i] + " " + names[i], 13, getColor(R.color.text_secondary), false);
            android.text.SpannableString t = new android.text.SpannableString(l.getText());
            t.setSpan(new android.text.style.ForegroundColorSpan(colors[i]), 0, 1, 0);
            l.setText(t);
            legend.addView(l, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        }
    }

    private void stat(String label, String value) {
        LinearLayout cell = new LinearLayout(this);
        cell.setOrientation(LinearLayout.VERTICAL);
        cell.addView(text(label, 12, getColor(R.color.text_secondary), false));
        cell.addView(text(value, 17, getColor(R.color.text_primary), true));
        stats.addView(cell, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
    }

    /** One glass card per day, with a row per offer. */
    private void showList(List<History.Entry> shown) {
        list.removeAllViews();
        int i = 0;
        while (i < shown.size()) {
            long day = dayStart(shown.get(i).at);
            List<History.Entry> sameDay = new ArrayList<>();
            while (i < shown.size() && dayStart(shown.get(i).at) == day) sameDay.add(shown.get(i++));

            TextView label = text(dayLabel(day) + " · " + sameDay.size() + (sameDay.size() == 1 ? " offer" : " offers"),
                    13, getColor(R.color.text_secondary), true);
            label.setPadding(dp(4), dp(18), 0, dp(8));
            list.addView(label);

            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackgroundResource(R.drawable.bg_input);
            for (int j = 0; j < sameDay.size(); j++) {
                if (j > 0) {
                    View line = new View(this);
                    line.setBackgroundColor(0x14FFFFFF);
                    LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1));
                    llp.setMarginStart(dp(38));
                    card.addView(line, llp);
                }
                card.addView(row(sameDay.get(j)));
            }
            list.addView(card);
        }
    }

    private View row(History.Entry e) {
        Verdict.Call call = e.call;
        int color = getColor(call == Verdict.Call.ACCEPT ? R.color.verdict_accept_bg
                : call == Verdict.Call.OK ? R.color.verdict_ok_bg : R.color.verdict_decline_bg);
        String name = call == Verdict.Call.ACCEPT ? "Accept" : call == Verdict.Call.OK ? "OK, barely" : "Decline";

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(14), dp(12), dp(14), dp(12));

        View dot = new View(this);
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(color);
        dot.setBackground(d);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(dp(10), dp(10));
        dlp.setMarginEnd(dp(14));
        row.addView(dot, dlp);

        LinearLayout mid = new LinearLayout(this);
        mid.setOrientation(LinearLayout.VERTICAL);
        mid.addView(text(Fmt.money(e.payout) + " · " + Fmt.km(e.km)
                + (e.minutes > 0 ? " · " + Fmt.minutes(e.minutes) : ""), 15, getColor(R.color.text_primary), true));
        String time = DateFormat.getTimeFormat(this).format(new Date(e.at));
        String app = GigApps.shortName(e.app);
        mid.addView(text((app.isEmpty() ? "" : app + " · ") + time + " · left " + Fmt.money(e.profit)
                + (e.perHour >= 0 ? " · " + Fmt.perHour(e.perHour) + "/h" : ""), 12, getColor(R.color.text_secondary), false));
        row.addView(mid, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout right = new LinearLayout(this);
        right.setOrientation(LinearLayout.VERTICAL);
        right.setGravity(Gravity.END);
        right.addView(text(Fmt.perKm(e.perKm), 16, color, true));
        right.addView(text(name, 11, color, false));
        row.addView(right);

        row.setContentDescription(name + ", " + Fmt.money(e.payout) + " for " + Fmt.km(e.km) + ", "
                + Fmt.perKm(e.perKm) + ", at " + time);
        return row;
    }

    private void confirmClear() {
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("Clear history?")
                .setMessage("All saved offers are removed from this phone. This can't be undone.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Clear", (dlg, w) -> {
                    Prefs.get(this).edit().remove(Prefs.KEY_HISTORY).apply();
                    show();
                })
                .show();
    }

    /** Where the period starts (ms): midnight today, 7 or 30 days back, or 0 for all. */
    private static long periodStart(int period) {
        long now = System.currentTimeMillis();
        switch (period) {
            case 0: return dayStart(now);
            case 1: return now - 7 * DateUtils.DAY_IN_MILLIS;
            case 2: return now - 30 * DateUtils.DAY_IN_MILLIS;
            default: return 0;
        }
    }

    private static long dayStart(long at) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(at);
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    private String dayLabel(long day) {
        long today = dayStart(System.currentTimeMillis());
        if (day == today) return "Today";
        if (day == dayStart(today - 1)) return "Yesterday";
        return DateUtils.formatDateTime(this, day,
                DateUtils.FORMAT_SHOW_WEEKDAY | DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_ABBREV_ALL);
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
