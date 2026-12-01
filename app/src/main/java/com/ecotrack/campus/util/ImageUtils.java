package com.ecotrack.campus.util;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/** Helpers for storing proof photos in app storage and loading them without running out of memory. */
public final class ImageUtils {

    private ImageUtils() { }

    public static File proofDir(Context context) {
        File dir = new File(context.getFilesDir(), "proofs");
        if (!dir.exists()) {
            //noinspection ResultOfMethodCallIgnored
            dir.mkdirs();
        }
        return dir;
    }

    public static File newProofFile(Context context) {
        return new File(proofDir(context), "proof_" + System.currentTimeMillis() + ".jpg");
    }

    /** Copies a picked image (content:// uri) into private storage so it stays available. */
    public static File copyToProofs(Context context, Uri source) throws IOException {
        File target = newProofFile(context);
        try (InputStream in = context.getContentResolver().openInputStream(source);
             OutputStream out = new FileOutputStream(target)) {
            if (in == null) throw new IOException("Cannot open " + source);
            byte[] buffer = new byte[8192];
            int read;
            while ((read = in.read(buffer)) != -1) {
                out.write(buffer, 0, read);
            }
        }
        return target;
    }

    /** Decodes a file scaled down to roughly the requested size. Returns null if it can't be read. */
    public static Bitmap decodeSampled(String path, int reqWidth, int reqHeight) {
        if (path == null || !new File(path).exists()) return null;
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(path, options);

        int inSampleSize = 1;
        int halfHeight = options.outHeight / 2;
        int halfWidth = options.outWidth / 2;
        while ((halfHeight / inSampleSize) >= reqHeight && (halfWidth / inSampleSize) >= reqWidth) {
            inSampleSize *= 2;
        }
        options.inSampleSize = inSampleSize;
        options.inJustDecodeBounds = false;
        return BitmapFactory.decodeFile(path, options);
    }
}
