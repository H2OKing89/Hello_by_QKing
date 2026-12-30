package com.kingpaging.qwelcome.testutil;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

public final class ImportFixtureProvider extends ContentProvider {
    /** Named after the test APK, so debug and smoke tests can be installed side by side. */
    public static Uri contentUri(Context testContext) {
        return Uri.parse("content://" + testContext.getPackageName() + ".importfixture/template-pack.json");
    }

    public static Uri profileBackupUri(Context testContext) {
        return Uri.parse("content://" + testContext.getPackageName() + ".importfixture/profile-only.json");
    }

    private static final String PROFILE_ONLY_BACKUP =
            "{\"schemaVersion\":1,\"kind\":\"full-backup\","
                    + "\"techProfile\":{\"name\":\"Jordan Example\"},\"templates\":[]}";

    private static final String TEMPLATE_PACK_JSON =
                "{"
                        + "\"schemaVersion\":1,"
                        + "\"kind\":\"template-pack\","
                        + "\"exportedAt\":\"2026-08-12T00:00:00Z\","
                        + "\"appVersion\":\"1.0.0\","
                        + "\"templates\":[{"
                        + "\"id\":\"fixture-template\","
                        + "\"name\":\"Fixture Template\","
                        + "\"content\":\"Welcome {{ customer_name }} to {{ ssid }}\","
                        + "\"createdAt\":\"2026-08-12T00:00:00Z\","
                        + "\"modifiedAt\":\"2026-08-12T00:00:00Z\","
                        + "\"slug\":\"fixture-template\","
                        + "\"sortOrder\":0,"
                        + "\"tags\":[]}],"
                        + "\"defaults\":{}}";

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public String getType(Uri uri) {
        return "application/json";
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) {
        final String content;
        if (contentUri(getContext()).equals(uri)) {
            content = TEMPLATE_PACK_JSON;
        } else if (profileBackupUri(getContext()).equals(uri)) {
            content = PROFILE_ONLY_BACKUP;
        } else {
            throw new IllegalArgumentException("Unexpected URI: " + uri);
        }
        if (!"r".equals(mode)) {
            // How a storage app refuses a mode it does not support, see DocumentsProvider.openDocument.
            throw new UnsupportedOperationException("Unsupported mode: " + mode);
        }

        try {
            ParcelFileDescriptor[] pipe = ParcelFileDescriptor.createPipe();
            try (OutputStream outputStream = new ParcelFileDescriptor.AutoCloseOutputStream(pipe[1])) {
                outputStream.write(content.getBytes(StandardCharsets.UTF_8));
            }
            return pipe[0];
        } catch (IOException exception) {
            throw new IllegalStateException("Could not write import fixture", exception);
        }
    }

    @Override
    public Cursor query(
        Uri uri,
        String[] projection,
        String selection,
        String[] selectionArgs,
        String sortOrder
    ) {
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
    public int update(
        Uri uri,
        ContentValues values,
        String selection,
        String[] selectionArgs
    ) {
        return 0;
    }
}
