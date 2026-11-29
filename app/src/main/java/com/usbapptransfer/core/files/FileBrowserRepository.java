package com.usbapptransfer.core.files;

import android.Manifest;
import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.provider.DocumentsContract;
import android.provider.MediaStore;
import android.provider.OpenableColumns;

import androidx.core.content.ContextCompat;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class FileBrowserRepository {

    private static final int MAX_ITEMS_PER_QUERY = 250;

    private FileBrowserRepository() {}

    public static boolean hasAnyMediaPermission(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            boolean img = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_IMAGES) == PackageManager.PERMISSION_GRANTED;
            boolean vid = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED;
            boolean aud = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_AUDIO) == PackageManager.PERMISSION_GRANTED;
            boolean partial = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE
                    && ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) == PackageManager.PERMISSION_GRANTED;
            return img || vid || aud || partial;
        }
        return ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED;
    }

    public static String[] getRequiredMediaPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            return new String[]{Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO, Manifest.permission.READ_MEDIA_AUDIO, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED};
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return new String[]{Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO, Manifest.permission.READ_MEDIA_AUDIO};
        }
        return new String[]{Manifest.permission.READ_EXTERNAL_STORAGE};
    }

    public static List<BrowsableFileItem> loadMediaStoreFiles(Context context) {
        Map<String, BrowsableFileItem> dedup = new LinkedHashMap<>();
        ContentResolver cr = context.getContentResolver();
        boolean legacyAll = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED;

        boolean canImages = legacyAll || (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_IMAGES) == PackageManager.PERMISSION_GRANTED
                || (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) == PackageManager.PERMISSION_GRANTED)));
        boolean canVideos = legacyAll || (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED
                || (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) == PackageManager.PERMISSION_GRANTED)));
        boolean canAudio = legacyAll || (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_AUDIO) == PackageManager.PERMISSION_GRANTED);

        if (canImages) queryMediaCollection(cr, MediaStore.Images.Media.EXTERNAL_CONTENT_URI, "MediaStore", dedup);
        if (canVideos) queryMediaCollection(cr, MediaStore.Video.Media.EXTERNAL_CONTENT_URI, "MediaStore", dedup);
        if (canAudio) queryMediaCollection(cr, MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, "MediaStore", dedup);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            queryMediaCollection(cr, MediaStore.Downloads.EXTERNAL_CONTENT_URI, "Downloads", dedup);
        }
        List<BrowsableFileItem> result = new ArrayList<>(dedup.values());
        Collections.sort(result, Comparator.comparingLong(BrowsableFileItem::getLastModifiedMs).reversed());
        return result;
    }

    private static void queryMediaCollection(ContentResolver cr, Uri collectionUri, String sourceLabel, Map<String, BrowsableFileItem> out) {
        String[] projection = {
                MediaStore.MediaColumns._ID,
                MediaStore.MediaColumns.DISPLAY_NAME,
                MediaStore.MediaColumns.MIME_TYPE,
                MediaStore.MediaColumns.SIZE,
                MediaStore.MediaColumns.DATE_MODIFIED
        };
        try (Cursor cursor = cr.query(collectionUri, projection, null, null, MediaStore.MediaColumns.DATE_MODIFIED + " DESC")) {
            if (cursor == null) return;
            int idCol = cursor.getColumnIndex(MediaStore.MediaColumns._ID);
            int nameCol = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME);
            int mimeCol = cursor.getColumnIndex(MediaStore.MediaColumns.MIME_TYPE);
            int sizeCol = cursor.getColumnIndex(MediaStore.MediaColumns.SIZE);
            int dateCol = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_MODIFIED);
            int count = 0;
            while (cursor.moveToNext() && count < MAX_ITEMS_PER_QUERY) {
                long id = idCol >= 0 ? cursor.getLong(idCol) : -1L;
                if (id < 0) continue;
                String name = nameCol >= 0 ? cursor.getString(nameCol) : "file";
                String mime = mimeCol >= 0 ? cursor.getString(mimeCol) : "";
                long size = sizeCol >= 0 ? cursor.getLong(sizeCol) : 0L;
                long modMs = (dateCol >= 0 ? cursor.getLong(dateCol) : 0L) * 1000L;
                if (size <= 0) continue;
                Uri itemUri = ContentUris.withAppendedId(collectionUri, id);
                FileCategory cat = FileCategory.classify(name, mime);
                out.put(itemUri.toString(), new BrowsableFileItem(itemUri.toString(), name, mime, size, modMs, cat, sourceLabel));
                count++;
            }
        } catch (SecurityException | IllegalArgumentException ignored) {
        }
    }

    public static List<BrowsableFileItem> loadSafTreeChildren(Context context, Uri treeUri) {
        List<BrowsableFileItem> items = new ArrayList<>();
        ContentResolver cr = context.getContentResolver();
        String rootDocId = DocumentsContract.getTreeDocumentId(treeUri);
        Uri childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, rootDocId);
        String[] projection = {
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
                DocumentsContract.Document.COLUMN_SIZE,
                DocumentsContract.Document.COLUMN_LAST_MODIFIED
        };
        try (Cursor cursor = cr.query(childrenUri, projection, null, null, null)) {
            if (cursor == null) return items;
            int idCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID);
            int nameCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME);
            int mimeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE);
            int sizeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE);
            int modCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED);
            while (cursor.moveToNext()) {
                String docId = idCol >= 0 ? cursor.getString(idCol) : null;
                String mime = mimeCol >= 0 ? cursor.getString(mimeCol) : "";
                if (docId == null || DocumentsContract.Document.MIME_TYPE_DIR.equals(mime)) continue;
                String name = nameCol >= 0 ? cursor.getString(nameCol) : "document";
                long size = (sizeCol >= 0 && !cursor.isNull(sizeCol)) ? cursor.getLong(sizeCol) : 0L;
                long modMs = (modCol >= 0 && !cursor.isNull(modCol)) ? cursor.getLong(modCol) : 0L;
                Uri docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId);
                items.add(new BrowsableFileItem(docUri.toString(), name, mime, size, modMs, FileCategory.classify(name, mime), "SAF Folder"));
            }
        } catch (SecurityException | IllegalArgumentException ignored) {
        }
        Collections.sort(items, Comparator.comparingLong(BrowsableFileItem::getLastModifiedMs).reversed());
        return items;
    }

    public static BrowsableFileItem fromPickedDocumentUri(Context context, Uri uri) {
        ContentResolver cr = context.getContentResolver();
        String name = "document.bin";
        long size = 0L;
        String mime = cr.getType(uri);
        try (Cursor cursor = cr.query(uri, null, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                int sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE);
                if (nameIdx >= 0) name = cursor.getString(nameIdx);
                if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) size = cursor.getLong(sizeIdx);
            }
        }
        return new BrowsableFileItem(uri.toString(), name, mime, size, System.currentTimeMillis(), FileCategory.classify(name, mime), "SAF Picker");
    }
}
