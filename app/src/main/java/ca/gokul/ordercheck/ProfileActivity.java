package ca.gokul.ordercheck;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Profile, from Settings: the driver's name and an optional photo. The car is edited on the Car screen. */
public class ProfileActivity extends Activity {

    private static final int PICK_PHOTO = 1;

    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private ImageView photo;
    private TextView photoName, removePhoto, error;
    private EditText name;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_profile);
        ((TextView) findViewById(R.id.screenTitle)).setText("Profile");
        findViewById(R.id.backButton).setOnClickListener(v -> finish());

        photo = findViewById(R.id.photo);
        photo.setClipToOutline(true); // round, from the oval background
        photoName = findViewById(R.id.photoName);
        removePhoto = findViewById(R.id.removePhoto);
        error = findViewById(R.id.profileError);
        name = findViewById(R.id.profileName);

        Profile p = Profile.load(this);
        name.setText(p.name);
        photoName.setText(p.name);
        name.addTextChangedListener(new SimpleWatcher(() -> {
            photoName.setText(name.getText().toString().trim());
            error.setVisibility(View.GONE);
        }));

        findViewById(R.id.photoBox).setOnClickListener(v -> pickPhoto());
        removePhoto.setOnClickListener(v -> {
            ProfilePhoto.delete(this);
            showPhoto(null);
            Motion.pop(findViewById(R.id.photoBox));
        });
        findViewById(R.id.profileSave).setOnClickListener(v -> save());

        showPhoto(ProfilePhoto.load(this));
        Motion.riseIn(findViewById(R.id.photoBox), photoName, findViewById(R.id.profileNameCard));
    }

    @Override
    protected void onDestroy() {
        worker.shutdownNow();
        super.onDestroy();
    }

    private void pickPhoto() {
        try {
            startActivityForResult(ProfilePhoto.pickIntent(), PICK_PHOTO);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, "No photo picker on this phone.", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != PICK_PHOTO || resultCode != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        worker.execute(() -> {
            Bitmap saved;
            try {
                saved = ProfilePhoto.save(getApplicationContext(), uri);
            } catch (Exception e) {
                saved = null;
            }
            Bitmap result = saved;
            runOnUiThread(() -> {
                if (isDestroyed()) return;
                if (result == null) {
                    Toast.makeText(this, "Couldn't open that photo. Try another one.", Toast.LENGTH_SHORT).show();
                } else {
                    showPhoto(result);
                    Motion.pop(findViewById(R.id.photoBox));
                }
            });
        });
    }

    /** The photo filling the circle, or a person icon when there is none. */
    private void showPhoto(Bitmap bitmap) {
        if (bitmap != null) {
            photo.setImageBitmap(bitmap);
            photo.setImageTintList(null);
            photo.setScaleType(ImageView.ScaleType.CENTER_CROP);
            photo.setPadding(0, 0, 0, 0);
        } else {
            photo.setImageResource(R.drawable.ic_profile);
            photo.setImageTintList(ColorStateList.valueOf(getColor(R.color.tile_profile)));
            photo.setScaleType(ImageView.ScaleType.FIT_CENTER);
            int pad = Math.round(34 * getResources().getDisplayMetrics().density);
            photo.setPadding(pad, pad, pad, pad);
        }
        removePhoto.setVisibility(bitmap != null ? View.VISIBLE : View.INVISIBLE);
    }

    private void save() {
        String n = name.getText().toString().trim();
        if (n.isEmpty()) {
            error.setText("Enter your name.");
            error.setVisibility(View.VISIBLE);
            return;
        }
        Profile p = Profile.load(this);
        p.name = n;
        p.save(this);
        finish();
    }
}
