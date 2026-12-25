package com.example.customer_ledger_app.helpers;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;

import androidx.core.content.FileProvider;

import com.example.customer_ledger_app.R;
import com.example.customer_ledger_app.ToastUtils;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class ExportFileHelper {

    public static final String MIME_EXCEL =
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
    public static final String MIME_PDF = "application/pdf";
    public static final String MIME_JSON = "application/json";
    public static final String EXPORT_SUBFOLDER = "SoNoKhachHang";

    private static final long CACHE_MAX_AGE_MS = 24L * 60L * 60L * 1000L;

    public static class SavedExport {
        public final File cacheFile;
        public final String finalFileName;
        public final String displayPath;

        public SavedExport(File cacheFile, String finalFileName, String displayPath) {
            this.cacheFile = cacheFile;
            this.finalFileName = finalFileName;
            this.displayPath = displayPath;
        }
    }

    public static String buildTimestamp() {
        return new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(new Date());
    }

    public static String sanitizeNamePart(String raw) {
        if (raw == null) {
            return "KhachHang";
        }
        String cleaned = raw.trim().replaceAll("[\\\\/:*?\"<>|\\s]+", "_");
        return cleaned.isEmpty() ? "KhachHang" : cleaned;
    }

    /**
     * Tạo file tạm trong cache/exports với đúng tên file để ghi dữ liệu và chia sẻ qua FileProvider.
     */
    public static File createTempExportFile(Context context, String fileName) throws IOException {
        File cacheExportsDir = new File(context.getCacheDir(), "exports");
        if (!cacheExportsDir.exists() && !cacheExportsDir.mkdirs()) {
            throw new IOException("Không thể tạo thư mục tạm");
        }
        cleanupOldCacheFiles(cacheExportsDir);
        return new File(cacheExportsDir, fileName);
    }

    private static void cleanupOldCacheFiles(File dir) {
        File[] files = dir.listFiles();
        if (files == null) {
            return;
        }
        long now = System.currentTimeMillis();
        for (File f : files) {
            if (f.isFile() && (now - f.lastModified() > CACHE_MAX_AGE_MS)) {
                //noinspection ResultOfMethodCallIgnored
                f.delete();
            }
        }
    }

    /**
     * Lưu bản sao file vào thư mục công khai Download/SoNoKhachHang qua MediaStore (Android 10+)
     * hoặc trực tiếp + MediaScanner (Android 8-9) để Zalo và trình quản lý file nhận diện ngay lập tức.
     */
    public static SavedExport publishToDownloads(
            Context context, File tempFile, String fileName, String mimeType) throws IOException {
        Context appContext = context.getApplicationContext();

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ContentResolver resolver = appContext.getContentResolver();
            String relativePath = Environment.DIRECTORY_DOWNLOADS + "/" + EXPORT_SUBFOLDER;

            ContentValues values = new ContentValues();
            values.put(MediaStore.Downloads.DISPLAY_NAME, fileName);
            values.put(MediaStore.Downloads.MIME_TYPE, mimeType);
            values.put(MediaStore.Downloads.RELATIVE_PATH, relativePath);
            values.put(MediaStore.Downloads.IS_PENDING, 1);

            Uri collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY);
            Uri itemUri = resolver.insert(collection, values);
            if (itemUri == null) {
                throw new IOException("Không thể tạo mục lưu trong MediaStore Downloads");
            }

            try (InputStream in = new FileInputStream(tempFile);
                 OutputStream out = resolver.openOutputStream(itemUri)) {
                if (out == null) {
                    throw new IOException("Không thể mở luồng ghi MediaStore");
                }
                copyStream(in, out);
            } catch (IOException e) {
                resolver.delete(itemUri, null, null);
                throw e;
            }

            ContentValues completeValues = new ContentValues();
            completeValues.put(MediaStore.Downloads.IS_PENDING, 0);
            resolver.update(itemUri, completeValues, null, null);

            String resolvedName = fileName;
            String realPath = null;
            try (Cursor cursor = resolver.query(
                    itemUri,
                    new String[]{MediaStore.MediaColumns.DISPLAY_NAME, MediaStore.MediaColumns.DATA},
                    null,
                    null,
                    null)) {
                if (cursor != null && cursor.moveToFirst()) {
                    String nameCol = cursor.getString(0);
                    if (nameCol != null && !nameCol.isEmpty()) {
                        resolvedName = nameCol;
                    }
                    realPath = cursor.getString(1);
                }
            } catch (Exception ignored) {
            }

            if (realPath != null && !realPath.isEmpty()) {
                MediaScannerConnection.scanFile(
                        appContext,
                        new String[]{realPath},
                        new String[]{mimeType},
                        null);
            }

            String displayPath = "Download/" + EXPORT_SUBFOLDER + "/" + resolvedName;
            return new SavedExport(tempFile, resolvedName, displayPath);
        } else {
            File targetDir = new File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                    EXPORT_SUBFOLDER);
            String displayPrefix = "Download/" + EXPORT_SUBFOLDER + "/";
            if (!targetDir.exists() && !targetDir.mkdirs()) {
                File appExternal = appContext.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
                if (appExternal != null) {
                    targetDir = new File(appExternal, EXPORT_SUBFOLDER);
                    //noinspection ResultOfMethodCallIgnored
                    targetDir.mkdirs();
                    displayPrefix = targetDir.getAbsolutePath() + "/";
                }
            }

            File outFile = new File(targetDir, fileName);
            try (InputStream in = new FileInputStream(tempFile);
                 OutputStream out = new FileOutputStream(outFile)) {
                copyStream(in, out);
            } catch (IOException e) {
                File appExternal = appContext.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
                if (appExternal == null) {
                    throw e;
                }
                File fallbackDir = new File(appExternal, EXPORT_SUBFOLDER);
                //noinspection ResultOfMethodCallIgnored
                fallbackDir.mkdirs();
                outFile = new File(fallbackDir, fileName);
                displayPrefix = fallbackDir.getAbsolutePath() + "/";
                try (InputStream in = new FileInputStream(tempFile);
                     OutputStream out = new FileOutputStream(outFile)) {
                    copyStream(in, out);
                }
            }

            MediaScannerConnection.scanFile(
                    appContext,
                    new String[]{outFile.getAbsolutePath()},
                    new String[]{mimeType},
                    null);

            return new SavedExport(tempFile, outFile.getName(), displayPrefix + outFile.getName());
        }
    }

    private static void copyStream(InputStream in, OutputStream out) throws IOException {
        byte[] buffer = new byte[8192];
        int len;
        while ((len = in.read(buffer)) != -1) {
            out.write(buffer, 0, len);
        }
        out.flush();
    }

    /**
     * Hiển thị hộp thoại thông báo đã lưu file kèm nút Gửi/Chia sẻ nhanh (Zalo...) hoặc Xem file.
     */
    public static void showExportSuccessDialog(
            Context context, SavedExport saved, String mimeType) {
        if (context instanceof Activity) {
            Activity activity = (Activity) context;
            if (activity.isFinishing() || activity.isDestroyed()) {
                return;
            }
        }

        AlertDialog dialog = new AlertDialog.Builder(context)
                .setTitle(R.string.export_success_title)
                .setMessage(context.getString(
                        R.string.export_success_message,
                        saved.finalFileName,
                        saved.displayPath))
                .setPositiveButton(R.string.share_file_action, (d, which) ->
                        shareFile(context, saved.cacheFile, mimeType))
                .setNeutralButton(R.string.open_file_action, null)
                .setNegativeButton(R.string.close, null)
                .create();

        dialog.show();

        // Giữ hộp thoại không tự đóng khi bấm "Xem file" để người dùng xem xong quay lại vẫn bấm "Chia sẻ" ngay được
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v ->
                openFile(context, saved.cacheFile, mimeType));
    }

    public static void shareFile(Context context, File file, String mimeType) {
        Uri uri = FileProvider.getUriForFile(
                context, context.getPackageName() + ".provider", file);
        Intent shareIntent = new Intent(Intent.ACTION_SEND);
        shareIntent.setType(mimeType);
        shareIntent.putExtra(Intent.EXTRA_STREAM, uri);
        shareIntent.setClipData(ClipData.newRawUri(file.getName(), uri));
        shareIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);

        Intent chooser = Intent.createChooser(
                shareIntent, context.getString(R.string.share_exported_file_chooser));
        chooser.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        context.startActivity(chooser);
    }

    public static void openFile(Context context, File file, String mimeType) {
        Uri uri = FileProvider.getUriForFile(
                context, context.getPackageName() + ".provider", file);
        Intent viewIntent = new Intent(Intent.ACTION_VIEW);
        viewIntent.setDataAndType(uri, mimeType);
        viewIntent.setClipData(ClipData.newRawUri(file.getName(), uri));
        viewIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            context.startActivity(viewIntent);
        } catch (ActivityNotFoundException e) {
            ToastUtils.showLong(context, MIME_EXCEL.equals(mimeType)
                    ? context.getString(R.string.no_app_for_excel)
                    : context.getString(R.string.no_app_for_pdf));
        }
    }
}
