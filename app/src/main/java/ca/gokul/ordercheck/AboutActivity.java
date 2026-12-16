package ca.gokul.ordercheck;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.net.Uri;
import android.os.Bundle;
import android.widget.TextView;
import android.widget.Toast;

/** About, from Settings: the app and its version, what it does, who made it, and a link to GitHub. */
public class AboutActivity extends Activity {

    static final String GITHUB_URL = "https://github.com/Gokulraj0712/OrderCheck";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_about);
        ((TextView) findViewById(R.id.screenTitle)).setText("About");
        findViewById(R.id.backButton).setOnClickListener(v -> finish());

        ((TextView) findViewById(R.id.aboutVersion)).setText(version());
        ((TextView) findViewById(R.id.aboutGithubUrl)).setText(GITHUB_URL.replace("https://", ""));
        findViewById(R.id.aboutGithub).setOnClickListener(v -> openGithub());

        Motion.riseIn(findViewById(R.id.aboutCard), findViewById(R.id.aboutSummary),
                findViewById(R.id.aboutDeveloper), findViewById(R.id.aboutGithub));
    }

    /** "Version 0.0.2 (build 11)", from the build, never typed in. */
    private String version() {
        try {
            PackageInfo info = getPackageManager().getPackageInfo(getPackageName(), 0);
            return "Version " + info.versionName + " (build " + info.getLongVersionCode() + ")";
        } catch (Exception e) {
            return "Version unknown";
        }
    }

    private void openGithub() {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(GITHUB_URL)));
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, "No web browser on this phone.", Toast.LENGTH_SHORT).show();
        }
    }
}
