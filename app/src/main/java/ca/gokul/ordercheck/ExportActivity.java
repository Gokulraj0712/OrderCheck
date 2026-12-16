package ca.gokul.ordercheck;

import android.app.Activity;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.text.format.DateUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TimeZone;

/**
 * Export, from Settings: saves offers, settings and the profile photo as one zip file
 * ({@link Export}) to Downloads/OrderCheck, or wherever the driver picks. Never the last
 * screen read. More ways to export (Google Drive, email) are listed as coming later.
 */
public class ExportActivity extends Activity {

    private static final int REQ_CHOOSE = 41;
    private static final String FOLDER = Environment.DIRECTORY_DOWNLOADS + "/OrderCheck";

    private Switch offersSw, settingsSw, photoSw;
    private TextView lastText, fileText, result;
    private Button save, choose;
    private List<History.Entry> history;
    private Uri savedUri;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_export);
        ((TextView) findViewById(R.id.screenTitle)).setText("Export");
        findViewById(R.id.backButton).setOnClickListener(v -> finish());
        lastText = findViewById(R.id.exportLast);
        fileText = findViewById(R.id.exportFile);
        result = findViewById(R.id.exportResult);
        save = findViewById(R.id.exportSave);
        choose = findViewById(R.id.exportChoose);

        history = Prefs.loadHistory(this);
        LinearLayout parts = findViewById(R.id.exportParts);
        offersSw = part(parts, R.drawable.ic_history, R.color.tile_history, "Offers",
                history.isEmpty() ? "None yet" : history.size() + (history.size() == 1 ? " offer" : " offers") + " from History, as a spreadsheet (CSV)",
                !history.isEmpty(), !history.isEmpty());
        settingsSw = part(parts, R.drawable.ic_rules, R.color.tile_rules, "Settings",
                "Rules, car, fuel use, gas price and apps", true, true);
        boolean hasPhoto = ProfilePhoto.exists(this);
        photoSw = part(parts, R.drawable.ic_profile, R.color.tile_profile, "Profile photo",
                hasPhoto ? "Your photo, as a JPG" : "No photo set", false, hasPhoto);

        LinearLayout more = findViewById(R.id.exportMore);
        soon(more, R.drawable.ic_export, "Google Drive", true);
        soon(more, R.drawable.ic_export, "Other cloud storage", false);

        save.setOnClickListener(v -> run(null));
        choose.setOnClickListener(v -> {
            Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT)
                    .addCategory(Intent.CATEGORY_OPENABLE)
                    .setType("application/zip")
                    .putExtra(Intent.EXTRA_TITLE, Export.fileName(System.currentTimeMillis(), TimeZone.getDefault()));
            startActivityForResult(i, REQ_CHOOSE);
        });
        result.setOnClickListener(v -> share());
        showFile();
        showLast();
        Motion.riseIn(findViewById(R.id.exportHero), parts, save, choose, more);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_CHOOSE && resultCode == RESULT_OK && data != null && data.getData() != null) {
            run(data.getData());
        }
    }

    /** Builds the zip off the main thread; to Downloads/OrderCheck when {@code target} is null. */
    private void run(Uri target) {
        if (!offersSw.isChecked() && !settingsSw.isChecked() && !photoSw.isChecked()) {
            showResult(false, "Pick at least one thing to export.");
            return;
        }
        Export.Contents c = contents();
        setBusy(true);
        new Thread(() -> {
            Uri uri = null;
            String error = null;
            try {
                uri = target != null ? target : newDownload(Export.fileName(c.at, c.zone));
                ContentResolver cr = getContentResolver();
                try (OutputStream out = cr.openOutputStream(uri, "wt")) {
                    if (out == null) throw new IOException("can't open the file");
                    Export.write(out, c);
                }
                if (target == null) {
                    ContentValues done = new ContentValues();
                    done.put(MediaStore.MediaColumns.IS_PENDING, 0);
                    cr.update(uri, done, null, null);
                }
            } catch (IOException | RuntimeException e) {
                error = e.getMessage();
                if (target == null && uri != null) {
                    try { getContentResolver().delete(uri, null, null); } catch (RuntimeException ignored) { }
                }
            }
            Uri savedTo = uri;
            String err = error;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                setBusy(false);
                if (err != null) {
                    showResult(false, "Couldn't save the file" + (err.isEmpty() ? "." : ": " + err));
                    return;
                }
                savedUri = savedTo;
                String where = target == null ? "Downloads/OrderCheck" : name(target);
                Prefs.get(this).edit()
                        .putLong(Prefs.KEY_EXPORT_TIME, c.at)
                        .putString(Prefs.KEY_EXPORT_WHERE, where)
                        .apply();
                showResult(true, "Saved " + (target == null ? Export.fileName(c.at, c.zone) + " to " + where : where)
                        + ".\nTap here to share it.");
                showLast();
                Motion.pop(result);
            });
        }).start();
    }

    /** A new pending zip in Downloads/OrderCheck. No storage permission needed on Android 10+. */
    private Uri newDownload(String fileName) throws IOException {
        ContentValues v = new ContentValues();
        v.put(MediaStore.MediaColumns.DISPLAY_NAME, fileName);
        v.put(MediaStore.MediaColumns.MIME_TYPE, "application/zip");
        v.put(MediaStore.MediaColumns.RELATIVE_PATH, FOLDER);
        v.put(MediaStore.MediaColumns.IS_PENDING, 1);
        Uri uri = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
        if (uri == null) throw new IOException("Downloads isn't available");
        return uri;
    }

    private Export.Contents contents() {
        Export.Contents c = new Export.Contents();
        c.at = System.currentTimeMillis();
        c.zone = TimeZone.getDefault();
        if (offersSw.isChecked()) c.history = history;
        if (settingsSw.isChecked()) c.settings = settings();
        if (photoSw.isChecked()) c.photo = readPhoto();
        return c;
    }

    private Map<String, Object> settings() {
        Rules r = Prefs.loadRules(this);
        Profile p = Profile.load(this);
        Map<String, Object> rules = new LinkedHashMap<>();
        rules.put("decline_under_per_km", r.minPerKm);
        rules.put("accept_from_per_km", r.goodPerKm);
        rules.put("minimum_payout", r.minPayout);
        Map<String, Object> car = new LinkedHashMap<>();
        car.put("make", p.make);
        car.put("model", p.model);
        car.put("year", p.year);
        car.put("engine", p.trim);
        car.put("litres_per_100_km", r.litresPer100);
        List<String> off = new ArrayList<>(Prefs.appsOff(this));
        java.util.Collections.sort(off);
        List<String> on = new ArrayList<>();
        for (GigApps.App a : GigApps.ALL) if (!off.contains(a.pkg)) on.add(a.pkg);
        Map<String, Object> apps = new LinkedHashMap<>();
        apps.put("on", on);
        apps.put("off", off);
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("app", "Order Check");
        root.put("version", versionName());
        java.text.SimpleDateFormat iso = new java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", java.util.Locale.ROOT);
        root.put("exported_at", iso.format(new java.util.Date()));
        root.put("name", p.name);
        root.put("rules", rules);
        root.put("car", car);
        root.put("gas_price_per_litre", r.gasPrice);
        root.put("apps", apps);
        return root;
    }

    private byte[] readPhoto() {
        File f = ProfilePhoto.file(this);
        try (InputStream in = new FileInputStream(f)) {
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) b.write(buf, 0, n);
            return b.toByteArray();
        } catch (IOException e) {
            return null;
        }
    }

    private void share() {
        if (savedUri == null) return;
        Intent send = new Intent(Intent.ACTION_SEND)
                .setType("application/zip")
                .putExtra(Intent.EXTRA_STREAM, savedUri)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            startActivity(Intent.createChooser(send, "Share the export"));
        } catch (RuntimeException e) {
            showResult(false, "No app on this phone can share it.");
        }
    }

    private void setBusy(boolean busy) {
        save.setEnabled(!busy);
        choose.setEnabled(!busy);
        save.setText(busy ? "Saving…" : "Save to Downloads");
    }

    private void showFile() {
        fileText.setText("File: " + Export.fileName(System.currentTimeMillis(), TimeZone.getDefault())
                + ", saved in Downloads/OrderCheck");
    }

    private void showLast() {
        long at = Prefs.get(this).getLong(Prefs.KEY_EXPORT_TIME, 0);
        String where = Prefs.get(this).getString(Prefs.KEY_EXPORT_WHERE, "");
        lastText.setText(at == 0 ? "Not exported yet. Saved as a zip file on this phone."
                : "Last export " + (System.currentTimeMillis() - at < DateUtils.MINUTE_IN_MILLIS ? "just now"
                        : DateUtils.getRelativeTimeSpanString(at, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS))
                        + (where.isEmpty() ? "" : ", " + where));
    }

    private void showResult(boolean ok, String msg) {
        result.setVisibility(View.VISIBLE);
        result.setText(msg);
        result.setTextColor(getColor(ok ? R.color.verdict_accept_bg : R.color.verdict_ok_bg));
        result.setBackgroundResource(ok ? R.drawable.bg_input : R.drawable.bg_warn_card);
        result.setClickable(ok);
    }

    /** The picked file's name, for "Saved …". */
    private String name(Uri uri) {
        try (android.database.Cursor cur = getContentResolver().query(uri,
                new String[] {android.provider.OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (cur != null && cur.moveToFirst()) return cur.getString(0);
        } catch (RuntimeException ignored) { }
        return "the place you picked";
    }

    private String versionName() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "";
        }
    }

    /** One row of "What's in it": icon, name, detail and a switch. */
    private Switch part(LinearLayout parent, int icon, int colorRes, String title, String detail,
                        boolean on, boolean enabled) {
        if (parent.getChildCount() > 0) divider(parent);
        int tint = getColor(colorRes);
        LinearLayout row = row();
        row.addView(badge(icon, tint));
        row.addView(texts(title, detail), new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        Switch sw = new Switch(this);
        sw.setChecked(on);
        sw.setEnabled(enabled);
        int mint = getColor(R.color.verdict_accept_bg);
        sw.setThumbTintList(new ColorStateList(new int[][] {{android.R.attr.state_checked}, {}},
                new int[] {mint, 0xFFB8C7C0}));
        sw.setTrackTintList(new ColorStateList(new int[][] {{android.R.attr.state_checked}, {}},
                new int[] {(0x66 << 24) | (mint & 0xFFFFFF), 0x33FFFFFF}));
        sw.setContentDescription("Export " + title.toLowerCase(java.util.Locale.ROOT));
        sw.setOnCheckedChangeListener((b, checked) -> row.setAlpha(checked ? 1f : 0.55f));
        row.addView(sw);
        row.setAlpha(on ? 1f : 0.55f);
        if (enabled) row.setOnClickListener(v -> sw.toggle());
        parent.addView(row);
        return sw;
    }

    /** One row of "More ways to export", with a "Soon" pill. */
    private void soon(LinearLayout parent, int icon, String title, boolean drive) {
        if (parent.getChildCount() > 0) divider(parent);
        LinearLayout row = row();
        row.addView(badge(icon, getColor(drive ? R.color.tile_export : R.color.tile_about)));
        row.addView(texts(title, drive ? "Back up to your Google account" : "Dropbox, OneDrive and more"),
                new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        TextView pill = text("Soon", 12, getColor(R.color.text_secondary), true);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(12));
        bg.setStroke(dp(1), 0x33FFFFFF);
        pill.setBackground(bg);
        pill.setPadding(dp(10), dp(4), dp(10), dp(4));
        row.addView(pill);
        row.setAlpha(0.7f);
        parent.addView(row);
    }

    private LinearLayout row() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(14), dp(12), dp(10), dp(12));
        return row;
    }

    private View badge(int icon, int tint) {
        android.widget.ImageView v = new android.widget.ImageView(this);
        v.setImageResource(icon);
        v.setImageTintList(ColorStateList.valueOf(tint));
        v.setScaleType(android.widget.ImageView.ScaleType.CENTER);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(14));
        bg.setColor((0x2E << 24) | (tint & 0xFFFFFF));
        v.setBackground(bg);
        v.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(44), dp(44));
        lp.setMarginEnd(dp(12));
        v.setLayoutParams(lp);
        return v;
    }

    private LinearLayout texts(String title, String detail) {
        LinearLayout mid = new LinearLayout(this);
        mid.setOrientation(LinearLayout.VERTICAL);
        mid.addView(text(title, 16, getColor(R.color.text_primary), true));
        mid.addView(text(detail, 12, getColor(R.color.text_secondary), false));
        return mid;
    }

    private void divider(LinearLayout parent) {
        View line = new View(this);
        line.setBackgroundColor(0x14FFFFFF);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1));
        lp.setMarginStart(dp(70));
        parent.addView(line, lp);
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
