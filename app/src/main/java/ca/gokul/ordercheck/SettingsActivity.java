package ca.gokul.ordercheck;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Bundle;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Settings, opened from the gear on the home screen (the same pattern as FuelRange):
 * a grid of colourful tiles, two per row, each with its own icon and name.
 */
public class SettingsActivity extends Activity {

    private LinearLayout grid;
    private boolean animateIn = true;

    /** One tile: its colour, icon, name and what a tap opens. */
    private static final class Tile {
        final int tint, icon;
        final String title;
        final Runnable open;
        /** Shown in place of the icon, if set (the driver's profile photo). */
        Bitmap photo;
        Tile(int tint, int icon, String title, Runnable open) {
            this.tint = tint; this.icon = icon; this.title = title; this.open = open;
        }
        Tile withPhoto(Bitmap b) { photo = b; return this; }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);
        ((TextView) findViewById(R.id.screenTitle)).setText("Settings");
        findViewById(R.id.backButton).setOnClickListener(v -> finish());
        grid = findViewById(R.id.tileGrid);
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Rebuilt each time so a new profile photo shows.
        build(tiles());
        animateIn = false;
    }

    private Tile[] tiles() {
        Bitmap photo = ProfilePhoto.load(this);
        return new Tile[] {
                new Tile(getColor(R.color.tile_profile), R.drawable.ic_profile, "Profile",
                        () -> startActivity(new Intent(this, ProfileActivity.class))).withPhoto(photo),
                new Tile(getColor(R.color.tile_car), R.drawable.ic_car, "Car",
                        () -> startActivity(new Intent(this, CarActivity.class))),
                new Tile(getColor(R.color.tile_gas), R.drawable.ic_fuel, "Gas price",
                        () -> startActivity(new Intent(this, GasPriceActivity.class))),
                new Tile(getColor(R.color.tile_rules), R.drawable.ic_rules, "Rules",
                        () -> startActivity(new Intent(this, RulesActivity.class))),
                new Tile(getColor(R.color.tile_history), R.drawable.ic_history, "History",
                        () -> startActivity(new Intent(this, HistoryActivity.class))),
                new Tile(getColor(R.color.tile_apps), R.drawable.ic_apps, "Apps",
                        () -> startActivity(new Intent(this, AppsActivity.class))),
                new Tile(getColor(R.color.tile_export), R.drawable.ic_export, "Export",
                        () -> startActivity(new Intent(this, ExportActivity.class))),
                new Tile(getColor(R.color.tile_autoread), R.drawable.ic_eye, "Auto-read",
                        () -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))),
                new Tile(getColor(R.color.tile_lastread), R.drawable.ic_document, "Last screen read",
                        () -> startActivity(new Intent(this, LastReadActivity.class))),
                new Tile(getColor(R.color.tile_about), R.drawable.ic_info, "About",
                        () -> startActivity(new Intent(this, AboutActivity.class))),
        };
    }

    /** Two tiles per row; the rows share the screen height, and scroll on a short screen. */
    private void build(Tile[] tiles) {
        grid.removeAllViews();
        int gap = dp(12);
        for (int i = 0; i < tiles.length; i += 2) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setMinimumHeight(dp(150));
            LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
            if (i > 0) rowLp.topMargin = gap;
            grid.addView(row, rowLp);
            for (int j = i; j < i + 2; j++) {
                LinearLayout.LayoutParams cellLp = new LinearLayout.LayoutParams(
                        0, LinearLayout.LayoutParams.MATCH_PARENT, 1f);
                if (j > i) cellLp.setMarginStart(gap);
                View cell = j < tiles.length ? tileView(tiles[j], j) : new View(this);
                row.addView(cell, cellLp);
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private View tileView(Tile t, int index) {
        FrameLayout tile = new FrameLayout(this);
        float radius = dp(24);

        // Background: the tile's colour fading into glass, with a faint border in the same colour.
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[] {withAlpha(t.tint, 0.16f), 0x0FFFFFFF});
        bg.setCornerRadius(radius);
        bg.setStroke(dp(1), withAlpha(t.tint, 0.24f));
        tile.setBackground(bg);
        GradientDrawable mask = new GradientDrawable();
        mask.setCornerRadius(radius);
        mask.setColor(0xFFFFFFFF);
        tile.setForeground(new RippleDrawable(ColorStateList.valueOf(withAlpha(t.tint, 0.22f)), null, mask));
        tile.setClipToOutline(true);

        // A big faint copy of the icon fills the top right corner.
        ImageView ghost = new ImageView(this);
        ghost.setImageResource(t.icon);
        ghost.setImageTintList(ColorStateList.valueOf(withAlpha(t.tint, 0.06f)));
        ghost.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        FrameLayout.LayoutParams ghostLp = new FrameLayout.LayoutParams(dp(96), dp(96), Gravity.TOP | Gravity.END);
        ghostLp.topMargin = dp(6);
        ghostLp.setMarginEnd(dp(6));
        tile.addView(ghost, ghostLp);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(16), dp(16), dp(14), dp(14));
        tile.addView(col, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        // The icon in a rounded square of its colour.
        FrameLayout badge = new FrameLayout(this);
        GradientDrawable badgeBg = new GradientDrawable();
        badgeBg.setCornerRadius(dp(18));
        badgeBg.setColor(withAlpha(t.tint, 0.18f));
        badge.setBackground(badgeBg);
        ImageView icon = new ImageView(this);
        icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        if (t.photo != null) {
            // The profile photo fills the rounded square.
            icon.setImageBitmap(t.photo);
            icon.setScaleType(ImageView.ScaleType.CENTER_CROP);
            badge.setClipToOutline(true);
            badge.addView(icon, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        } else {
            icon.setImageResource(t.icon);
            icon.setImageTintList(ColorStateList.valueOf(t.tint));
            badge.addView(icon, new FrameLayout.LayoutParams(dp(34), dp(34), Gravity.CENTER));
        }
        col.addView(badge, new LinearLayout.LayoutParams(dp(58), dp(58)));

        View spacer = new View(this);
        col.addView(spacer, new LinearLayout.LayoutParams(1, 0, 1f));

        // The name only, with a chevron in the tile's colour.
        LinearLayout titleRow = new LinearLayout(this);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = new TextView(this);
        title.setText(t.title);
        title.setTextColor(getColor(R.color.text_primary));
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setMaxLines(2);
        titleRow.addView(title, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        TextView chevron = new TextView(this);
        chevron.setText("›");
        chevron.setTextColor(t.tint);
        chevron.setTextSize(TypedValue.COMPLEX_UNIT_SP, 26);
        chevron.setPadding(dp(6), 0, 0, 0);
        titleRow.addView(chevron);
        col.addView(titleRow);

        tile.setContentDescription(t.title);
        tile.setOnClickListener(v -> t.open.run());
        // Press effect: the tile sinks a little under the finger.
        tile.setOnTouchListener((v, e) -> {
            int a = e.getActionMasked();
            if (a == MotionEvent.ACTION_DOWN) v.animate().scaleX(0.97f).scaleY(0.97f).setDuration(90).start();
            else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL)
                v.animate().scaleX(1f).scaleY(1f).setDuration(140).start();
            return false; // let the click and ripple happen as usual
        });

        // Entrance: tiles rise and fade in one after another when Settings opens.
        if (animateIn) {
            tile.setAlpha(0f);
            tile.setTranslationY(dp(18));
            tile.animate().alpha(1f).translationY(0).setStartDelay(40L * index).setDuration(260)
                    .setInterpolator(new DecelerateInterpolator()).start();
        }
        return tile;
    }


    private static int withAlpha(int color, float alpha) {
        return (Math.round(alpha * 255) << 24) | (color & 0x00FFFFFF);
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
