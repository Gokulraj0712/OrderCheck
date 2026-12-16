package ca.gokul.ordercheck;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.ImageDecoder;
import android.net.Uri;
import android.os.Build;
import android.provider.MediaStore;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;

/**
 * The driver's profile photo. A square copy (at most {@link #SIZE} px) is kept in the app's
 * own files, so it stays on the phone and needs no storage permission.
 */
final class ProfilePhoto {

    static final int SIZE = 512;
    private static final String FILE = "profile_photo.jpg";

    private ProfilePhoto() { }

    /** Opens the system photo picker (Android 13+), or the file picker before that. */
    static Intent pickIntent() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return new Intent(MediaStore.ACTION_PICK_IMAGES).setType("image/*");
        }
        return new Intent(Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE);
    }

    static File file(Context c) {
        return new File(c.getFilesDir(), FILE);
    }

    static boolean exists(Context c) {
        return file(c).isFile();
    }

    /** The saved photo, or null if there is none. */
    static Bitmap load(Context c) {
        File f = file(c);
        return f.isFile() ? BitmapFactory.decodeFile(f.getPath()) : null;
    }

    /** Reads the picked image, crops it to a centred square and saves it. Run off the main thread. */
    static Bitmap save(Context c, Uri uri) throws IOException {
        ImageDecoder.Source src = ImageDecoder.createSource(c.getContentResolver(), uri);
        Bitmap full = ImageDecoder.decodeBitmap(src, (decoder, info, s) -> {
            decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
            // Shrink big camera photos while decoding: the short side ends up near SIZE.
            int shortSide = Math.min(info.getSize().getWidth(), info.getSize().getHeight());
            if (shortSide > SIZE * 2) decoder.setTargetSampleSize(shortSide / SIZE / 2 * 2);
        });
        int side = Math.min(full.getWidth(), full.getHeight());
        Bitmap square = Bitmap.createBitmap(full,
                (full.getWidth() - side) / 2, (full.getHeight() - side) / 2, side, side);
        Bitmap out = side > SIZE ? Bitmap.createScaledBitmap(square, SIZE, SIZE, true) : square;

        File tmp = new File(c.getFilesDir(), FILE + ".tmp");
        try (FileOutputStream os = new FileOutputStream(tmp)) {
            if (!out.compress(Bitmap.CompressFormat.JPEG, 90, os)) throw new IOException("Could not save the photo");
        }
        if (!tmp.renameTo(file(c))) throw new IOException("Could not save the photo");
        return out;
    }

    static void delete(Context c) {
        //noinspection ResultOfMethodCallIgnored
        file(c).delete();
    }
}
