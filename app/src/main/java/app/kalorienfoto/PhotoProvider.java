package app.kalorienfoto;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;

import java.io.File;
import java.io.FileNotFoundException;

/**
 * Minimaler Provider, damit die Kamera-App das Foto in voller Auflösung
 * direkt in den App-Cache schreiben kann (ohne AndroidX FileProvider).
 */
public class PhotoProvider extends ContentProvider {

    public static final String AUTHORITY = "app.kalorienfoto.photos";

    public static File captureDir(Context c) {
        File d = new File(c.getCacheDir(), "capture");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    public static Uri uriFor(String fileName) {
        return Uri.parse("content://" + AUTHORITY + "/" + fileName);
    }

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        String name = uri.getLastPathSegment();
        if (name == null || !name.matches("[A-Za-z0-9_.-]+") || name.contains("..")) {
            throw new FileNotFoundException("Ungültiger Pfad");
        }
        File f = new File(captureDir(getContext()), name);
        return ParcelFileDescriptor.open(f, ParcelFileDescriptor.parseMode(mode));
    }

    @Override
    public String getType(Uri uri) {
        return "image/jpeg";
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection, String[] selectionArgs, String sortOrder) {
        return null;
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        return null;
    }

    @Override
    public int delete(Uri uri, String selection, String[] selectionArgs) {
        return 0;
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) {
        return 0;
    }
}
