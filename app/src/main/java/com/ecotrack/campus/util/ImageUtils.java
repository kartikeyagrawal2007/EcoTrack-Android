package com.ecotrack.campus.util;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import androidx.exifinterface.media.ExifInterface;
import android.net.Uri;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/** Helpers for capturing, shrinking, JPEG-compressing and decoding proof photos. */
public final class ImageUtils {

    public static final int MAX_PROOF_DIMENSION_PX = 640;
    public static final int TARGET_PROOF_BYTES = 150 * 1024;
    public static final int MAX_PROOF_BYTES = 200 * 1024;
    private static final int[] QUALITY_STEPS = {85, 75, 65, 55, 45, 35, 25, 15};

    public interface JpegEncoder {
        byte[] encode(int quality);
    }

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

    /**
     * Pure-Java dimension scaling keeping aspect ratio so the longer side is at most
     * {@code maxLongSide}.
     */
    public static int[] scaleDimensions(int width, int height, int maxLongSide) {
        if (width <= 0 || height <= 0 || maxLongSide <= 0) {
            throw new IllegalArgumentException("Dimensions must be positive");
        }
        int longSide = Math.max(width, height);
        if (longSide <= maxLongSide) {
            return new int[]{width, height};
        }
        double ratio = (double) maxLongSide / longSide;
        int scaledW = Math.max(1, (int) Math.round(width * ratio));
        int scaledH = Math.max(1, (int) Math.round(height * ratio));
        return new int[]{scaledW, scaledH};
    }

    /**
     * Pure-Java quality stepping loop: tries decreasing JPEG qualities until output is at most
     * {@code targetBytes}. If even the lowest quality exceeds {@code targetBytes} but stays
     * within {@code maxBytes}, returns that result; otherwise returns {@code null}.
     */
    public static byte[] compressToTarget(JpegEncoder encoder, int targetBytes, int maxBytes) {
        byte[] last = null;
        for (int quality : QUALITY_STEPS) {
            byte[] candidate = encoder.encode(quality);
            if (candidate == null) continue;
            last = candidate;
            if (candidate.length <= targetBytes) {
                return candidate;
            }
        }
        return (last != null && last.length <= maxBytes) ? last : null;
    }

    /**
     * Shrinks the image at {@code path} to at most ~640 px on the long side, compresses it as
     * JPEG under 150 KB (never above 200 KB), overwrites {@code path} with the compressed JPEG,
     * and returns the compressed bytes.
     */
    public static byte[] compressProofToFile(String path) throws IOException {
        if (path == null) throw new IOException("Missing image path");
        File file = new File(path);
        if (!file.exists()) throw new IOException("Image file does not exist");

        Bitmap decoded = decodeSampled(path, MAX_PROOF_DIMENSION_PX, MAX_PROOF_DIMENSION_PX);
        if (decoded == null) throw new IOException("Cannot decode image");

        Bitmap oriented = applyExifOrientation(path, decoded);
        byte[] compressed = null;
        int[] maxSizes = {MAX_PROOF_DIMENSION_PX, 480, 320};
        try {
            for (int maxSide : maxSizes) {
                int[] dims = scaleDimensions(oriented.getWidth(), oriented.getHeight(), maxSide);
                Bitmap scaled = (dims[0] == oriented.getWidth() && dims[1] == oriented.getHeight())
                        ? oriented
                        : Bitmap.createScaledBitmap(oriented, dims[0], dims[1], true);
                try {
                    compressed = compressToTarget(
                            quality -> encodeJpeg(scaled, quality),
                            TARGET_PROOF_BYTES,
                            MAX_PROOF_BYTES);
                } finally {
                    if (scaled != oriented) scaled.recycle();
                }
                if (compressed != null) break;
            }
        } finally {
            oriented.recycle();
        }

        if (compressed == null || compressed.length > MAX_PROOF_BYTES) {
            throw new IOException("Image exceeds maximum 200 KB limit after compression");
        }

        try (FileOutputStream out = new FileOutputStream(file, false)) {
            out.write(compressed);
        }
        return compressed;
    }

    public static byte[] readFileBytes(String path) throws IOException {
        if (path == null) throw new IOException("Missing image path");
        File file = new File(path);
        if (!file.exists()) throw new IOException("Image file does not exist");
        byte[] data = java.nio.file.Files.readAllBytes(file.toPath());
        if (data.length > MAX_PROOF_BYTES) {
            return compressProofToFile(path);
        }
        return data;
    }

    private static byte[] encodeJpeg(Bitmap bitmap, int quality) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out);
        return out.toByteArray();
    }

    private static Bitmap applyExifOrientation(String path, Bitmap bitmap) {
        try {
            ExifInterface exif = new ExifInterface(path);
            int orientation = exif.getAttributeInt(
                    ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
            int degrees;
            switch (orientation) {
                case ExifInterface.ORIENTATION_ROTATE_90:
                    degrees = 90;
                    break;
                case ExifInterface.ORIENTATION_ROTATE_180:
                    degrees = 180;
                    break;
                case ExifInterface.ORIENTATION_ROTATE_270:
                    degrees = 270;
                    break;
                default:
                    return bitmap;
            }
            Matrix matrix = new Matrix();
            matrix.postRotate(degrees);
            Bitmap rotated = Bitmap.createBitmap(
                    bitmap, 0, 0, bitmap.getWidth(), bitmap.getHeight(), matrix, true);
            if (rotated != bitmap) {
                bitmap.recycle();
            }
            return rotated;
        } catch (IOException ignored) {
            return bitmap;
        }
    }

    /** Decodes a file scaled down to roughly the requested size. Returns null if it can't be read. */
    public static Bitmap decodeSampled(String path, int reqWidth, int reqHeight) {
        if (path == null || !new File(path).exists()) return null;
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(path, options);

        options.inSampleSize = calculateInSampleSize(options.outWidth, options.outHeight, reqWidth, reqHeight);
        options.inJustDecodeBounds = false;
        return BitmapFactory.decodeFile(path, options);
    }

    /** Decodes encoded JPEG bytes scaled down to roughly the requested dimensions. */
    public static Bitmap decodeSampledBytes(byte[] bytes, int reqWidth, int reqHeight) {
        if (bytes == null || bytes.length == 0) return null;
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(bytes, 0, bytes.length, options);

        options.inSampleSize = calculateInSampleSize(options.outWidth, options.outHeight, reqWidth, reqHeight);
        options.inJustDecodeBounds = false;
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.length, options);
    }

    private static int calculateInSampleSize(int width, int height, int reqWidth, int reqHeight) {
        int inSampleSize = 1;
        if (height > reqHeight || width > reqWidth) {
            int halfHeight = height / 2;
            int halfWidth = width / 2;
            while ((halfHeight / inSampleSize) >= reqHeight && (halfWidth / inSampleSize) >= reqWidth) {
                inSampleSize *= 2;
            }
        }
        return inSampleSize;
    }
}
