package ca.gokul.ordercheck;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Bundle;
import android.text.format.DateUtils;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

/**
 * "Last screen read", from Settings (the gear): the text the offer reader last got from
 * Uber Driver and what it made of it. Lets a driver see why a bubble was wrong or
 * missing, and copy the text into a problem report. Read-only; it only shows prefs.
 */
public class LastReadActivity extends Activity {

    private TextView result, time, text, status;
    private View copy;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_last_read);
        ((TextView) findViewById(R.id.screenTitle)).setText("Last screen read");
        findViewById(R.id.backButton).setOnClickListener(v -> finish());

        result = findViewById(R.id.lastResult);
        time = findViewById(R.id.lastTime);
        text = findViewById(R.id.lastText);
        copy = findViewById(R.id.copyLast);
        status = findViewById(R.id.lastStatus);

        copy.setOnClickListener(v -> copyText());
        Motion.riseIn(findViewById(R.id.lastCard), text);
        findViewById(R.id.clearLast).setOnClickListener(v -> {
            Prefs.get(this).edit()
                    .remove(Prefs.KEY_LAST_TEXT)
                    .remove(Prefs.KEY_LAST_RESULT)
                    .remove(Prefs.KEY_LAST_TIME)
                    .apply();
            show();
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        show();
    }

    private void show() {
        SharedPreferences p = Prefs.get(this);
        String screen = p.getString(Prefs.KEY_LAST_TEXT, "");
        long at = p.getLong(Prefs.KEY_LAST_TIME, 0);
        if (screen.isEmpty()) {
            result.setText("Nothing read yet");
            time.setText("Turn on auto-read, then open Uber Driver. This fills in as soon as Order Check reads a screen.");
            text.setVisibility(View.GONE);
            copy.setEnabled(false);
            copy.setAlpha(0.4f);
            status(getColor(R.color.text_secondary), "Waiting");
            return;
        }
        String what = p.getString(Prefs.KEY_LAST_RESULT, "");
        result.setText(what);
        if (what.startsWith("Read:")) status(getColor(R.color.verdict_accept_bg), "Offer read");
        else status(getColor(R.color.tile_lastread), "Not an offer");
        time.setText(at > 0
                ? "Read " + DateUtils.getRelativeTimeSpanString(at, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS)
                : "");
        text.setText(screen);
        text.setVisibility(View.VISIBLE);
        copy.setEnabled(true);
        copy.setAlpha(1f);
    }

    private void status(int color, String label) {
        status.setText(label);
        status.setTextColor(color);
    }

    private void copyText() {
        String body = result.getText() + "\n" + time.getText() + "\n---\n" + text.getText();
        ClipboardManager cm = getSystemService(ClipboardManager.class);
        if (cm == null) return;
        cm.setPrimaryClip(ClipData.newPlainText("Order Check: last screen read", body));
        // Android 13+ shows its own "Copied" message.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            Toast.makeText(this, "Copied", Toast.LENGTH_SHORT).show();
        }
    }
}
