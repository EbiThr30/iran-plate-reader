package com.example.iranplatereader.app.media;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.res.AssetFileDescriptor;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.provider.OpenableColumns;
import android.net.Uri;
import java.io.FileNotFoundException;
import java.io.IOException;

public class TestVideoProvider extends ContentProvider {
    @Override public boolean onCreate() { return true; }

    @Override public AssetFileDescriptor openAssetFile(Uri uri, String mode) throws FileNotFoundException {
        try {
            return getContext().getAssets().openFd("synthetic-video.mp4");
        } catch (IOException error) {
            FileNotFoundException failure = new FileNotFoundException("Synthetic video unavailable");
            failure.initCause(error);
            throw failure;
        }
    }

    @Override public Cursor query(Uri uri, String[] projection, String selection, String[] args, String order) {
        String segment = uri.getLastPathSegment();
        String name;
        if ("display-name-test.mp4".equals(segment)) name = "synthetic-provider-name.mp4";
        else if ("display-name-invalid.mp4".equals(segment)) name = "/untrusted/path.mp4";
        else return null;
        MatrixCursor cursor = new MatrixCursor(new String[] { OpenableColumns.DISPLAY_NAME });
        cursor.addRow(new Object[] { name });
        return cursor;
    }
    @Override public String getType(Uri uri) { return "video/mp4"; }
    @Override public Uri insert(Uri uri, ContentValues values) { return null; }
    @Override public int delete(Uri uri, String selection, String[] args) { return 0; }
    @Override public int update(Uri uri, ContentValues values, String selection, String[] args) { return 0; }
}
