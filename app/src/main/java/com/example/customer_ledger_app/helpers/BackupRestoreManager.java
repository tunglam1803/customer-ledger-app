package com.example.customer_ledger_app.helpers;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;

import com.example.customer_ledger_app.R;
import com.example.customer_ledger_app.ToastUtils;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.WriteBatch;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Sao lưu toàn bộ dữ liệu Firestore của người dùng (customers, debts, payments, warranties)
 * + cấu hình ngân hàng ra file JSON trên máy và khôi phục (upload ngược lại) từ file JSON.
 */
public class BackupRestoreManager {

    private static final String[] COLLECTIONS = {
            "customers", "debts", "payments", "warranties"
    };
    private static final int SCHEMA_VERSION = 1;
    private static final int BATCH_LIMIT = 400;
    private static final long MAX_BACKUP_FILE_BYTES = 50L * 1024L * 1024L;
    private static final String TIMESTAMP_TYPE_KEY = "__firestore_type";
    private static final String TIMESTAMP_TYPE_VAL = "timestamp";

    private final Context context;
    private final PreferencesHelper preferencesHelper;
    private final FirebaseFirestore db;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    public BackupRestoreManager(Context context) {
        this.context = context;
        this.preferencesHelper = new PreferencesHelper(context);
        this.db = FirebaseFirestore.getInstance();
    }

    private static class ProgressDialogHolder {
        final AlertDialog dialog;
        final TextView messageView;

        ProgressDialogHolder(AlertDialog dialog, TextView messageView) {
            this.dialog = dialog;
            this.messageView = messageView;
        }

        void setMessage(String message) {
            if (messageView != null) {
                messageView.setText(message);
            }
        }

        void dismissSafely() {
            if (dialog != null && dialog.isShowing()) {
                try {
                    dialog.dismiss();
                } catch (Exception ignored) {
                }
            }
        }
    }

    private static class WriteOp {
        final String collection;
        final String docId;
        final Map<String, Object> data;

        WriteOp(String collection, String docId, Map<String, Object> data) {
            this.collection = collection;
            this.docId = docId;
            this.data = data;
        }
    }

    private static class ParsedBackup {
        final long exportedAtSeconds;
        final String sourceUserId;
        final String bankId;
        final String accountNo;
        final String accountName;
        final List<WriteOp> writeOps;
        final Map<String, Integer> counts;

        ParsedBackup(
                long exportedAtSeconds,
                String sourceUserId,
                String bankId,
                String accountNo,
                String accountName,
                List<WriteOp> writeOps,
                Map<String, Integer> counts) {
            this.exportedAtSeconds = exportedAtSeconds;
            this.sourceUserId = sourceUserId;
            this.bankId = bankId;
            this.accountNo = accountNo;
            this.accountName = accountName;
            this.writeOps = writeOps;
            this.counts = counts;
        }
    }

    private boolean isActivityAlive() {
        if (context instanceof Activity) {
            Activity activity = (Activity) context;
            return !activity.isFinishing() && !activity.isDestroyed();
        }
        return true;
    }

    private ProgressDialogHolder showProgressDialog(String initialMessage) {
        AlertDialog.Builder builder = new AlertDialog.Builder(context);
        builder.setCancelable(false);
        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.HORIZONTAL);
        int pad = (int) (16 * context.getResources().getDisplayMetrics().density);
        layout.setPadding(pad, pad, pad, pad);
        layout.setGravity(android.view.Gravity.CENTER_VERTICAL);

        ProgressBar progressBar = new ProgressBar(context);
        TextView textView = new TextView(context);
        textView.setText(initialMessage);
        textView.setTextSize(15);
        textView.setPadding(pad, 0, 0, 0);

        layout.addView(progressBar);
        layout.addView(textView);
        builder.setView(layout);

        AlertDialog dialog = builder.create();
        if (isActivityAlive()) {
            dialog.show();
        }
        return new ProgressDialogHolder(dialog, textView);
    }

    /**
     * Tải toàn bộ dữ liệu Firestore của tài khoản hiện tại và lưu ra file JSON trong Download/SoNoKhachHang.
     */
    public void backupToDevice() {
        String userId = preferencesHelper.getUserId();
        if (userId == null || userId.trim().isEmpty()) {
            ToastUtils.showLong(context, context.getString(R.string.backup_not_logged_in));
            return;
        }

        ProgressDialogHolder progress = showProgressDialog(context.getString(R.string.backup_in_progress));

        Task<QuerySnapshot> customersTask = db.collection("customers").whereEqualTo("user_id", userId).get();
        Task<QuerySnapshot> debtsTask = db.collection("debts").whereEqualTo("user_id", userId).get();
        Task<QuerySnapshot> paymentsTask = db.collection("payments").whereEqualTo("user_id", userId).get();
        Task<QuerySnapshot> warrantiesTask = db.collection("warranties").whereEqualTo("user_id", userId).get();

        Tasks.whenAllComplete(customersTask, debtsTask, paymentsTask, warrantiesTask)
                .addOnCompleteListener(allTask -> {
                    if (!customersTask.isSuccessful()
                            || !debtsTask.isSuccessful()
                            || !paymentsTask.isSuccessful()
                            || !warrantiesTask.isSuccessful()) {
                        progress.dismissSafely();
                        Exception err = firstException(customersTask, debtsTask, paymentsTask, warrantiesTask);
                        String msg = err != null ? err.getMessage() : "Unknown error";
                        ToastUtils.showLong(context, context.getString(R.string.backup_error) + msg);
                        return;
                    }

                    QuerySnapshot customersSnap = customersTask.getResult();
                    QuerySnapshot debtsSnap = debtsTask.getResult();
                    QuerySnapshot paymentsSnap = paymentsTask.getResult();
                    QuerySnapshot warrantiesSnap = warrantiesTask.getResult();

                    progress.setMessage(context.getString(R.string.backup_saving_file));

                    new Thread(() -> {
                        try {
                            JSONObject root = new JSONObject();
                            root.put("schemaVersion", SCHEMA_VERSION);
                            root.put("appId", context.getPackageName());
                            root.put("exportedAt", System.currentTimeMillis() / 1000L);
                            root.put("sourceUserId", userId);

                            JSONObject bankConfig = new JSONObject();
                            bankConfig.put("bankId", preferencesHelper.getBankId());
                            bankConfig.put("accountNo", preferencesHelper.getAccountNo());
                            bankConfig.put("accountName", preferencesHelper.getAccountName());
                            root.put("bankConfig", bankConfig);

                            JSONObject collectionsObj = new JSONObject();
                            JSONArray customersArr = snapshotToJsonArray(customersSnap);
                            JSONArray debtsArr = snapshotToJsonArray(debtsSnap);
                            JSONArray paymentsArr = snapshotToJsonArray(paymentsSnap);
                            JSONArray warrantiesArr = snapshotToJsonArray(warrantiesSnap);

                            collectionsObj.put("customers", customersArr);
                            collectionsObj.put("debts", debtsArr);
                            collectionsObj.put("payments", paymentsArr);
                            collectionsObj.put("warranties", warrantiesArr);
                            root.put("collections", collectionsObj);

                            JSONObject countsObj = new JSONObject();
                            countsObj.put("customers", customersArr.length());
                            countsObj.put("debts", debtsArr.length());
                            countsObj.put("payments", paymentsArr.length());
                            countsObj.put("warranties", warrantiesArr.length());
                            root.put("counts", countsObj);

                            String fileName = "Backup_SoNoKhachHang_" + ExportFileHelper.buildTimestamp() + ".json";
                            File tempFile = ExportFileHelper.createTempExportFile(context, fileName);
                            byte[] jsonBytes = root.toString(2).getBytes(StandardCharsets.UTF_8);
                            try (FileOutputStream fos = new FileOutputStream(tempFile)) {
                                fos.write(jsonBytes);
                                fos.flush();
                            }

                            ExportFileHelper.SavedExport saved = ExportFileHelper.publishToDownloads(
                                    context, tempFile, fileName, ExportFileHelper.MIME_JSON);

                            int cCount = customersArr.length();
                            int dCount = debtsArr.length();
                            int pCount = paymentsArr.length();
                            int wCount = warrantiesArr.length();

                            mainHandler.post(() -> {
                                progress.dismissSafely();
                                showBackupSuccessDialog(saved, cCount, dCount, pCount, wCount);
                            });
                        } catch (Exception e) {
                            mainHandler.post(() -> {
                                progress.dismissSafely();
                                ToastUtils.showLong(context, context.getString(R.string.backup_error) + e.getMessage());
                            });
                        }
                    }).start();
                });
    }

    private void showBackupSuccessDialog(
            ExportFileHelper.SavedExport saved,
            int customersCount,
            int debtsCount,
            int paymentsCount,
            int warrantiesCount) {
        if (!isActivityAlive()) {
            return;
        }
        String message = context.getString(
                R.string.backup_success_message,
                saved.finalFileName,
                saved.displayPath,
                customersCount,
                debtsCount,
                paymentsCount,
                warrantiesCount);

        new AlertDialog.Builder(context)
                .setTitle(R.string.backup_success_title)
                .setMessage(message)
                .setPositiveButton(R.string.share_file_action, (d, which) ->
                        ExportFileHelper.shareFile(context, saved.cacheFile, ExportFileHelper.MIME_JSON))
                .setNegativeButton(R.string.close, null)
                .show();
    }

    /**
     * Đọc file JSON backup người dùng chọn, kiểm tra hợp lệ, hiển thị tóm tắt và cho chọn chế độ khôi phục.
     */
    public void restoreFromUri(Uri uri) {
        if (uri == null) {
            return;
        }
        String userId = preferencesHelper.getUserId();
        if (userId == null || userId.trim().isEmpty()) {
            ToastUtils.showLong(context, context.getString(R.string.backup_not_logged_in));
            return;
        }

        ProgressDialogHolder progress = showProgressDialog(context.getString(R.string.restore_reading_file));

        new Thread(() -> {
            try {
                String jsonText = readUriText(uri);
                ParsedBackup parsed = parseBackupJson(jsonText);

                mainHandler.post(() -> {
                    progress.dismissSafely();
                    showRestoreConfirmDialog(parsed, userId);
                });
            } catch (Exception e) {
                mainHandler.post(() -> {
                    progress.dismissSafely();
                    ToastUtils.showLong(context,
                            context.getString(R.string.restore_invalid_file) + e.getMessage());
                });
            }
        }).start();
    }

    private void showRestoreConfirmDialog(ParsedBackup parsed, String currentUserId) {
        if (!isActivityAlive()) {
            return;
        }

        int cCount = parsed.counts.getOrDefault("customers", 0);
        int dCount = parsed.counts.getOrDefault("debts", 0);
        int pCount = parsed.counts.getOrDefault("payments", 0);
        int wCount = parsed.counts.getOrDefault("warranties", 0);

        String dateText = parsed.exportedAtSeconds > 0
                ? new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
                .format(new Date(parsed.exportedAtSeconds * 1000L))
                : "Không rõ";

        StringBuilder summary = new StringBuilder();
        summary.append(context.getString(
                R.string.restore_preview_summary,
                dateText, cCount, dCount, pCount, wCount));
        if (parsed.sourceUserId != null
                && !parsed.sourceUserId.isEmpty()
                && !parsed.sourceUserId.equals(currentUserId)) {
            summary.append("\n\n").append(context.getString(R.string.restore_different_account_note));
        }

        int pad = (int) (20 * context.getResources().getDisplayMetrics().density);
        int smallPad = (int) (10 * context.getResources().getDisplayMetrics().density);

        LinearLayout container = new LinearLayout(context);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(pad, smallPad, pad, smallPad);

        TextView tvSummary = new TextView(context);
        tvSummary.setText(summary.toString());
        tvSummary.setTextSize(14);
        container.addView(tvSummary);

        TextView tvModeLabel = new TextView(context);
        tvModeLabel.setText(R.string.restore_choose_mode);
        tvModeLabel.setTextSize(14);
        tvModeLabel.setTypeface(null, android.graphics.Typeface.BOLD);
        tvModeLabel.setPadding(0, pad, 0, smallPad / 2);
        container.addView(tvModeLabel);

        RadioGroup radioGroup = new RadioGroup(context);
        radioGroup.setOrientation(RadioGroup.VERTICAL);

        RadioButton rbMerge = new RadioButton(context);
        rbMerge.setId(android.view.View.generateViewId());
        rbMerge.setText(R.string.restore_mode_merge);
        rbMerge.setChecked(true);
        radioGroup.addView(rbMerge);

        RadioButton rbReplace = new RadioButton(context);
        rbReplace.setId(android.view.View.generateViewId());
        rbReplace.setText(R.string.restore_mode_replace);
        radioGroup.addView(rbReplace);

        container.addView(radioGroup);

        new AlertDialog.Builder(context)
                .setTitle(R.string.restore_confirm_title)
                .setView(container)
                .setPositiveButton(R.string.restore_start_action, (d, which) -> {
                    boolean replaceAll = radioGroup.getCheckedRadioButtonId() == rbReplace.getId();
                    if (replaceAll) {
                        new AlertDialog.Builder(context)
                                .setTitle(R.string.restore_replace_warning_title)
                                .setMessage(R.string.restore_replace_warning_message)
                                .setPositiveButton(R.string.restore_replace_confirm_action, (d2, w2) ->
                                        executeRestore(parsed, currentUserId, true))
                                .setNegativeButton(R.string.cancel_action_j, null)
                                .show();
                    } else {
                        executeRestore(parsed, currentUserId, false);
                    }
                })
                .setNegativeButton(R.string.cancel_action_j, null)
                .show();
    }

    private void executeRestore(ParsedBackup parsed, String currentUserId, boolean replaceAll) {
        ProgressDialogHolder progress = showProgressDialog(context.getString(R.string.restore_uploading_progress));

        // Chuẩn bị danh sách ghi (gắn user_id = tài khoản hiện tại) và tập key để tránh xóa nhầm khi replaceAll
        List<WriteOp> opsToWrite = new ArrayList<>(parsed.writeOps.size());
        Set<String> restoredKeys = new HashSet<>(parsed.writeOps.size());
        for (WriteOp op : parsed.writeOps) {
            Map<String, Object> copy = new HashMap<>(op.data);
            copy.put("user_id", currentUserId);
            opsToWrite.add(new WriteOp(op.collection, op.docId, copy));
            restoredKeys.add(op.collection + "/" + op.docId);
        }

        if (replaceAll) {
            // Lấy trước danh sách document cũ của tài khoản hiện tại để xóa phần dư SAU khi ghi thành công
            Task<QuerySnapshot> customersTask = db.collection("customers").whereEqualTo("user_id", currentUserId).get();
            Task<QuerySnapshot> debtsTask = db.collection("debts").whereEqualTo("user_id", currentUserId).get();
            Task<QuerySnapshot> paymentsTask = db.collection("payments").whereEqualTo("user_id", currentUserId).get();
            Task<QuerySnapshot> warrantiesTask = db.collection("warranties").whereEqualTo("user_id", currentUserId).get();

            Tasks.whenAllComplete(customersTask, debtsTask, paymentsTask, warrantiesTask)
                    .addOnCompleteListener(allTask -> {
                        if (!customersTask.isSuccessful()
                                || !debtsTask.isSuccessful()
                                || !paymentsTask.isSuccessful()
                                || !warrantiesTask.isSuccessful()) {
                            progress.dismissSafely();
                            Exception err = firstException(customersTask, debtsTask, paymentsTask, warrantiesTask);
                            ToastUtils.showLong(context, context.getString(R.string.restore_error)
                                    + (err != null ? err.getMessage() : "Unknown error"));
                            return;
                        }

                        List<DocumentReference> staleRefsToDelete = new ArrayList<>();
                        collectStaleRefs("customers", customersTask.getResult(), restoredKeys, staleRefsToDelete);
                        collectStaleRefs("debts", debtsTask.getResult(), restoredKeys, staleRefsToDelete);
                        collectStaleRefs("payments", paymentsTask.getResult(), restoredKeys, staleRefsToDelete);
                        collectStaleRefs("warranties", warrantiesTask.getResult(), restoredKeys, staleRefsToDelete);

                        commitWriteBatches(opsToWrite, 0, progress, () ->
                                commitDeleteBatches(staleRefsToDelete, 0, progress, () ->
                                        onRestoreSuccess(parsed, progress)));
                    });
        } else {
            commitWriteBatches(opsToWrite, 0, progress, () -> onRestoreSuccess(parsed, progress));
        }
    }

    private void collectStaleRefs(
            String collection,
            QuerySnapshot snapshot,
            Set<String> restoredKeys,
            List<DocumentReference> outRefs) {
        if (snapshot == null) {
            return;
        }
        for (DocumentSnapshot doc : snapshot.getDocuments()) {
            String key = collection + "/" + doc.getId();
            if (!restoredKeys.contains(key)) {
                outRefs.add(doc.getReference());
            }
        }
    }

    private void commitWriteBatches(
            List<WriteOp> ops,
            int startIndex,
            ProgressDialogHolder progress,
            Runnable onComplete) {
        if (startIndex >= ops.size()) {
            onComplete.run();
            return;
        }

        int endIndex = Math.min(startIndex + BATCH_LIMIT, ops.size());
        int totalBatches = (int) Math.ceil(ops.size() / (double) BATCH_LIMIT);
        int currentBatch = (startIndex / BATCH_LIMIT) + 1;
        progress.setMessage(context.getString(
                R.string.restore_uploading_batch, currentBatch, totalBatches));

        WriteBatch batch = db.batch();
        for (int i = startIndex; i < endIndex; i++) {
            WriteOp op = ops.get(i);
            DocumentReference ref = db.collection(op.collection).document(op.docId);
            batch.set(ref, op.data);
        }

        batch.commit()
                .addOnSuccessListener(unused ->
                        commitWriteBatches(ops, endIndex, progress, onComplete))
                .addOnFailureListener(e -> {
                    progress.dismissSafely();
                    ToastUtils.showLong(context, context.getString(R.string.restore_error) + e.getMessage());
                });
    }

    private void commitDeleteBatches(
            List<DocumentReference> refs,
            int startIndex,
            ProgressDialogHolder progress,
            Runnable onComplete) {
        if (startIndex >= refs.size()) {
            onComplete.run();
            return;
        }

        int endIndex = Math.min(startIndex + BATCH_LIMIT, refs.size());
        progress.setMessage(context.getString(R.string.restore_cleaning_old_data));

        WriteBatch batch = db.batch();
        for (int i = startIndex; i < endIndex; i++) {
            batch.delete(refs.get(i));
        }

        batch.commit()
                .addOnSuccessListener(unused ->
                        commitDeleteBatches(refs, endIndex, progress, onComplete))
                .addOnFailureListener(e -> {
                    progress.dismissSafely();
                    ToastUtils.showLong(context, context.getString(R.string.restore_error) + e.getMessage());
                });
    }

    private void onRestoreSuccess(ParsedBackup parsed, ProgressDialogHolder progress) {
        // Khôi phục thông tin ngân hàng nếu file backup có lưu
        if (parsed.bankId != null && !parsed.bankId.isEmpty()
                && parsed.accountNo != null && !parsed.accountNo.isEmpty()) {
            preferencesHelper.saveBankInfo(
                    parsed.bankId,
                    parsed.accountNo,
                    parsed.accountName != null ? parsed.accountName : "");
        }

        progress.dismissSafely();

        int cCount = parsed.counts.getOrDefault("customers", 0);
        int dCount = parsed.counts.getOrDefault("debts", 0);
        int pCount = parsed.counts.getOrDefault("payments", 0);
        int wCount = parsed.counts.getOrDefault("warranties", 0);

        if (isActivityAlive()) {
            new AlertDialog.Builder(context)
                    .setTitle(R.string.restore_success_title)
                    .setMessage(context.getString(
                            R.string.restore_success_message,
                            cCount, dCount, pCount, wCount))
                    .setPositiveButton(android.R.string.ok, null)
                    .show();
        } else {
            ToastUtils.showLong(context, context.getString(R.string.restore_success_title));
        }
    }

    private String readUriText(Uri uri) throws IOException {
        try (InputStream in = context.getContentResolver().openInputStream(uri)) {
            if (in == null) {
                throw new IOException("Không thể mở file đã chọn");
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            long totalRead = 0;
            int len;
            while ((len = in.read(buffer)) != -1) {
                totalRead += len;
                if (totalRead > MAX_BACKUP_FILE_BYTES) {
                    throw new IOException("File quá lớn (vượt quá 50MB)");
                }
                out.write(buffer, 0, len);
            }
            return out.toString(StandardCharsets.UTF_8.name());
        }
    }

    private ParsedBackup parseBackupJson(String jsonText) throws JSONException {
        JSONObject root = new JSONObject(jsonText);
        if (!root.has("collections") || !(root.get("collections") instanceof JSONObject)) {
            throw new JSONException("Không đúng định dạng file sao lưu Sổ Nợ Khách Hàng");
        }

        long exportedAt = root.optLong("exportedAt", 0L);
        String sourceUserId = root.optString("sourceUserId", "");

        String bankId = "";
        String accountNo = "";
        String accountName = "";
        JSONObject bankObj = root.optJSONObject("bankConfig");
        if (bankObj != null) {
            bankId = bankObj.optString("bankId", "");
            accountNo = bankObj.optString("accountNo", "");
            accountName = bankObj.optString("accountName", "");
        }

        JSONObject collectionsObj = root.getJSONObject("collections");
        List<WriteOp> writeOps = new ArrayList<>();
        Map<String, Integer> counts = new HashMap<>();

        for (String col : COLLECTIONS) {
            JSONArray arr = collectionsObj.optJSONArray(col);
            int count = 0;
            if (arr != null) {
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject item = arr.getJSONObject(i);
                    String docId = item.optString("id", "").trim();
                    JSONObject dataObj = item.optJSONObject("data");
                    if (docId.isEmpty() || dataObj == null) {
                        continue;
                    }
                    Map<String, Object> dataMap = jsonObjectToMap(dataObj);
                    writeOps.add(new WriteOp(col, docId, dataMap));
                    count++;
                }
            }
            counts.put(col, count);
        }

        if (writeOps.isEmpty()) {
            throw new JSONException("File sao lưu không có dữ liệu nào để khôi phục");
        }

        return new ParsedBackup(exportedAt, sourceUserId, bankId, accountNo, accountName, writeOps, counts);
    }

    private JSONArray snapshotToJsonArray(QuerySnapshot snapshot) throws JSONException {
        JSONArray array = new JSONArray();
        if (snapshot == null) {
            return array;
        }
        for (DocumentSnapshot doc : snapshot.getDocuments()) {
            Map<String, Object> rawData = doc.getData();
            if (rawData == null) {
                continue;
            }
            JSONObject item = new JSONObject();
            item.put("id", doc.getId());
            item.put("data", mapToJsonObject(rawData));
            array.put(item);
        }
        return array;
    }

    private JSONObject mapToJsonObject(Map<?, ?> map) throws JSONException {
        JSONObject obj = new JSONObject();
        for (Map.Entry<?, ?> entry : map.entrySet()) {
            if (entry.getKey() == null) {
                continue;
            }
            obj.put(String.valueOf(entry.getKey()), toJsonValue(entry.getValue()));
        }
        return obj;
    }

    private Object toJsonValue(Object value) throws JSONException {
        if (value == null) {
            return JSONObject.NULL;
        }
        if (value instanceof Timestamp) {
            Timestamp ts = (Timestamp) value;
            JSONObject tsObj = new JSONObject();
            tsObj.put(TIMESTAMP_TYPE_KEY, TIMESTAMP_TYPE_VAL);
            tsObj.put("seconds", ts.getSeconds());
            tsObj.put("nanoseconds", ts.getNanoseconds());
            return tsObj;
        }
        if (value instanceof Date) {
            Timestamp ts = new Timestamp((Date) value);
            JSONObject tsObj = new JSONObject();
            tsObj.put(TIMESTAMP_TYPE_KEY, TIMESTAMP_TYPE_VAL);
            tsObj.put("seconds", ts.getSeconds());
            tsObj.put("nanoseconds", ts.getNanoseconds());
            return tsObj;
        }
        if (value instanceof Map<?, ?>) {
            return mapToJsonObject((Map<?, ?>) value);
        }
        if (value instanceof List<?>) {
            JSONArray arr = new JSONArray();
            for (Object elem : (List<?>) value) {
                arr.put(toJsonValue(elem));
            }
            return arr;
        }
        if (value instanceof Number || value instanceof Boolean || value instanceof String) {
            return value;
        }
        return String.valueOf(value);
    }

    private Map<String, Object> jsonObjectToMap(JSONObject obj) throws JSONException {
        Map<String, Object> map = new HashMap<>();
        Iterator<String> keys = obj.keys();
        while (keys.hasNext()) {
            String key = keys.next();
            map.put(key, fromJsonValue(obj.get(key)));
        }
        return map;
    }

    private Object fromJsonValue(Object value) throws JSONException {
        if (value == null || value == JSONObject.NULL) {
            return null;
        }
        if (value instanceof JSONObject) {
            JSONObject obj = (JSONObject) value;
            if (TIMESTAMP_TYPE_VAL.equals(obj.optString(TIMESTAMP_TYPE_KEY))) {
                long seconds = obj.optLong("seconds", 0L);
                int nanos = obj.optInt("nanoseconds", 0);
                return new Timestamp(seconds, nanos);
            }
            return jsonObjectToMap(obj);
        }
        if (value instanceof JSONArray) {
            JSONArray arr = (JSONArray) value;
            List<Object> list = new ArrayList<>(arr.length());
            for (int i = 0; i < arr.length(); i++) {
                list.add(fromJsonValue(arr.get(i)));
            }
            return list;
        }
        if (value instanceof Integer) {
            return ((Integer) value).longValue();
        }
        return value;
    }

    private Exception firstException(Task<?>... tasks) {
        for (Task<?> t : tasks) {
            if (!t.isSuccessful() && t.getException() != null) {
                return t.getException();
            }
        }
        return null;
    }
}
