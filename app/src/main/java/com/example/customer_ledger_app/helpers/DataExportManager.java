package com.example.customer_ledger_app.helpers;

import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.drawable.ColorDrawable;
import android.graphics.pdf.PdfDocument;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import com.bumptech.glide.Glide;
import com.example.customer_ledger_app.R;
import com.example.customer_ledger_app.ToastUtils;
import com.example.customer_ledger_app.models.Customer;
import com.example.customer_ledger_app.models.Debt;
import com.example.customer_ledger_app.models.Payment;
import com.google.firebase.firestore.DocumentSnapshot;

import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.File;
import java.io.FileOutputStream;
import java.net.URLEncoder;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class DataExportManager {
    private final Context context;
    private final FirebaseHelper firebaseHelper;
    private final PreferencesHelper preferencesHelper;

    public DataExportManager(Context context) {
        this.context = context;
        this.preferencesHelper = new PreferencesHelper(context);
        this.firebaseHelper = new FirebaseHelper(preferencesHelper.getUserId());
    }

    private String formatMoney(long amount) {
        return String.format(Locale.getDefault(), "%,d", amount).replace(',', '.');
    }

    private String formatDate(Long timestamp) {
        if (timestamp == null || timestamp == 0)
            return "";
        SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
        return sdf.format(new Date(timestamp * 1000L));
    }

    private AlertDialog showProgressDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(context);
        builder.setCancelable(false);
        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.HORIZONTAL);
        int pad = (int) (16 * context.getResources().getDisplayMetrics().density);
        layout.setPadding(pad, pad, pad, pad);
        ProgressBar progressBar = new ProgressBar(context);
        TextView textView = new TextView(context);
        textView.setText(context.getString(R.string.exporting_file_please_wait));
        textView.setTextSize(16);
        textView.setPadding(pad, 0, 0, 0);
        layout.addView(progressBar);
        layout.addView(textView);
        builder.setView(layout);
        AlertDialog dialog = builder.create();
        dialog.show();
        return dialog;
    }

    private void showExportScopeDialog(boolean isPdf) {
        String[] options = new String[] {
                context.getString(R.string.export_scope_only_owing),
                context.getString(R.string.export_scope_all)
        };
        new AlertDialog.Builder(context)
                .setTitle(R.string.export_scope_title)
                .setItems(options, (dialog, which) -> {
                    boolean onlyOwing = (which == 0);
                    if (isPdf) {
                        exportPDF(onlyOwing);
                    } else {
                        exportExcel(onlyOwing);
                    }
                })
                .setNegativeButton(R.string.cancel_action_j, null)
                .show();
    }

    public void exportExcel() {
        showExportScopeDialog(false);
    }

    public void exportExcel(boolean onlyOwing) {
        AlertDialog progressDialog = showProgressDialog();
        firebaseHelper.getCustomers(customersSnapshot -> {
            firebaseHelper.getAllDebts(debtsSnapshot -> {
                firebaseHelper.getAllPayments(paymentsSnapshot -> {
                    try {
                        Workbook workbook = new XSSFWorkbook();
                        Sheet sheet = workbook.createSheet(context.getString(R.string.customer_list_j));
                        Row header = sheet.createRow(0);
                        String[] headers = {
                                "STT", context.getString(R.string.customer_name_label_j),
                                context.getString(R.string.phone_label_j),
                                context.getString(R.string.customer_created_date),
                                context.getString(R.string.customer_updated_date),
                                context.getString(R.string.debt_receipt_note),
                                context.getString(R.string.total_debt_label_j),
                                context.getString(R.string.receipt_created_date),
                                context.getString(R.string.total_paid_amount),
                                context.getString(R.string.pay_date_label),
                                context.getString(R.string.remaining_missing),
                                context.getString(R.string.pay_deadline_j)
                        };

                        for (int i = 0; i < headers.length; i++) {
                            header.createCell(i).setCellValue(headers[i]);
                        }

                        int rowIdx = 1;
                        int stt = 1;
                        for (DocumentSnapshot customerDoc : customersSnapshot) {
                            Customer customer = customerDoc.toObject(Customer.class);
                            if (customer != null) {
                                customer.setId(customerDoc.getId());
                            } else {
                                continue;
                            }
                            String customerId = customer.getId();
                            long tongNo = 0;
                            long tongDaTra = 0;
                            long conThieu = 0;
                            StringBuilder ghiChu = new StringBuilder();
                            Long ngayTaoPhieuNoMoiNhat = null;
                            Long ngayTraMoiNhat = null;
                            Long hanTraLauNhat = null;

                            for (DocumentSnapshot debtDoc : debtsSnapshot) {
                                Debt debt = debtDoc.toObject(Debt.class);
                                if (debt == null || debt.getCustomer_id() == null
                                        || !debt.getCustomer_id().equals(customerId))
                                    continue;
                                if (ghiChu.length() > 0)
                                    ghiChu.append(", ");
                                ghiChu.append(debt.getDescription() != null ? debt.getDescription() : "");
                                tongNo += debt.getAmount();
                                if (ngayTaoPhieuNoMoiNhat == null || debt.getCreated_at() > ngayTaoPhieuNoMoiNhat) {
                                    ngayTaoPhieuNoMoiNhat = debt.getCreated_at();
                                }
                                if (hanTraLauNhat == null || debt.getDue_date() > hanTraLauNhat) {
                                    hanTraLauNhat = debt.getDue_date();
                                }
                            }
                            for (DocumentSnapshot payDoc : paymentsSnapshot) {
                                Payment payment = payDoc.toObject(Payment.class);
                                if (payment != null && payment.getCustomerId() != null
                                        && payment.getCustomerId().equals(customerId)) {
                                    tongDaTra += payment.getAmount();
                                    if (ngayTraMoiNhat == null || payment.getPaidDate() > ngayTraMoiNhat) {
                                        ngayTraMoiNhat = payment.getPaidDate();
                                    }
                                }
                            }
                            conThieu = tongNo - tongDaTra;
                            if (tongNo == 0 && tongDaTra == 0)
                                continue;
                            if (onlyOwing && conThieu <= 0)
                                continue;
                            Row row = sheet.createRow(rowIdx++);
                            int col = 0;
                            row.createCell(col++).setCellValue(stt++);
                            row.createCell(col++).setCellValue(customer.getName());
                            row.createCell(col++).setCellValue(customer.getPhone());
                            row.createCell(col++).setCellValue(formatDate(customer.getCreated_at()));
                            row.createCell(col++).setCellValue(formatDate(customer.getUpdated_at()));
                            row.createCell(col++).setCellValue(ghiChu.toString());
                            row.createCell(col++).setCellValue(formatMoney(tongNo));
                            row.createCell(col++).setCellValue(formatDate(ngayTaoPhieuNoMoiNhat));
                            row.createCell(col++).setCellValue(formatMoney(tongDaTra));
                            row.createCell(col++).setCellValue(formatDate(ngayTraMoiNhat));
                            row.createCell(col++).setCellValue(formatMoney(conThieu));
                            row.createCell(col++).setCellValue(formatDate(hanTraLauNhat));
                        }
                        if (rowIdx == 1) {
                            workbook.close();
                            if (progressDialog.isShowing())
                                progressDialog.dismiss();
                            ToastUtils.showLong(context, context.getString(
                                    onlyOwing ? R.string.export_no_owing_customers : R.string.export_no_data));
                            return;
                        }
                        String prefix = onlyOwing ? "DanhSachKhachConNo_" : "DanhSachCongNo_";
                        String fileName = prefix + ExportFileHelper.buildTimestamp() + ".xlsx";
                        File tempFile = ExportFileHelper.createTempExportFile(context, fileName);
                        try (FileOutputStream fos = new FileOutputStream(tempFile)) {
                            workbook.write(fos);
                        } finally {
                            workbook.close();
                        }
                        ExportFileHelper.SavedExport saved = ExportFileHelper.publishToDownloads(
                                context, tempFile, fileName, ExportFileHelper.MIME_EXCEL);
                        if (progressDialog.isShowing())
                            progressDialog.dismiss();
                        ToastUtils.showLong(context,
                                context.getString(R.string.export_excel_success) + saved.displayPath);
                        ExportFileHelper.showExportSuccessDialog(context, saved, ExportFileHelper.MIME_EXCEL);
                    } catch (Exception e) {
                        if (progressDialog.isShowing())
                            progressDialog.dismiss();
                        ToastUtils.showLong(context, context.getString(R.string.export_excel_error) + e.getMessage());
                    }
                }, err -> {
                    if (progressDialog.isShowing())
                        progressDialog.dismiss();
                    ToastUtils.showShort(context, context.getString(R.string.fetch_payments_error) + err);
                });
            }, err -> {
                if (progressDialog.isShowing())
                    progressDialog.dismiss();
                ToastUtils.showShort(context, context.getString(R.string.fetch_debts_error) + err);
            });
        }, err -> {
            if (progressDialog.isShowing())
                progressDialog.dismiss();
            ToastUtils.showShort(context, context.getString(R.string.fetch_customers_error_j) + err);
        });
    }

    public void exportPDF() {
        showExportScopeDialog(true);
    }

    public void exportPDF(boolean onlyOwing) {
        AlertDialog progressDialog = showProgressDialog();
        firebaseHelper.getCustomers(customersSnapshot -> {
            firebaseHelper.getAllDebts(debtsSnapshot -> {
                firebaseHelper.getAllPayments(paymentsSnapshot -> {
                    try {
                        String[] headers = {
                                "STT", context.getString(R.string.customer_name_label_j),
                                context.getString(R.string.phone_label_j),
                                context.getString(R.string.customer_created_date),
                                context.getString(R.string.customer_updated_date),
                                context.getString(R.string.debt_receipt_note),
                                context.getString(R.string.total_debt_label_j),
                                context.getString(R.string.receipt_created_date),
                                context.getString(R.string.total_paid_amount),
                                context.getString(R.string.pay_date_label),
                                context.getString(R.string.remaining_missing),
                                context.getString(R.string.pay_deadline_j)
                        };
                        class RowData {
                            final String[] values;

                            RowData(String[] v) {
                                values = v;
                            }
                        }
                        List<RowData> rows = new ArrayList<>();
                        int stt = 1;
                        for (DocumentSnapshot customerDoc : customersSnapshot) {
                            Customer customer = customerDoc.toObject(Customer.class);
                            if (customer != null) {
                                customer.setId(customerDoc.getId());
                            } else {
                                continue;
                            }
                            String customerId = customer.getId();
                            long tongNo = 0;
                            long tongDaTra = 0;
                            long conThieu = 0;
                            StringBuilder ghiChu = new StringBuilder();
                            Long ngayTaoPhieuNoMoiNhat = null;
                            Long ngayTraMoiNhat = null;
                            Long hanTraLauNhat = null;
                            for (DocumentSnapshot debtDoc : debtsSnapshot) {
                                Debt debt = debtDoc.toObject(Debt.class);
                                if (debt == null || debt.getCustomer_id() == null
                                        || !debt.getCustomer_id().equals(customerId))
                                    continue;
                                if (ghiChu.length() > 0)
                                    ghiChu.append(", ");
                                ghiChu.append(debt.getDescription() != null ? debt.getDescription() : "");
                                tongNo += debt.getAmount();
                                if (ngayTaoPhieuNoMoiNhat == null || debt.getCreated_at() > ngayTaoPhieuNoMoiNhat) {
                                    ngayTaoPhieuNoMoiNhat = debt.getCreated_at();
                                }
                                if (hanTraLauNhat == null || debt.getDue_date() > hanTraLauNhat) {
                                    hanTraLauNhat = debt.getDue_date();
                                }
                            }
                            for (DocumentSnapshot payDoc : paymentsSnapshot) {
                                Payment payment = payDoc.toObject(Payment.class);
                                if (payment != null && payment.getCustomerId() != null
                                        && payment.getCustomerId().equals(customerId)) {
                                    tongDaTra += payment.getAmount();
                                    if (ngayTraMoiNhat == null || payment.getPaidDate() > ngayTraMoiNhat) {
                                        ngayTraMoiNhat = payment.getPaidDate();
                                    }
                                }
                            }
                            conThieu = tongNo - tongDaTra;
                            if (tongNo == 0 && tongDaTra == 0)
                                continue;
                            if (onlyOwing && conThieu <= 0)
                                continue;
                            rows.add(new RowData(new String[] {
                                    String.valueOf(stt++),
                                    customer.getName(),
                                    customer.getPhone(),
                                    formatDate(customer.getCreated_at()),
                                    formatDate(customer.getUpdated_at()),
                                    ghiChu.toString(),
                                    formatMoney(tongNo),
                                    formatDate(ngayTaoPhieuNoMoiNhat),
                                    formatMoney(tongDaTra),
                                    formatDate(ngayTraMoiNhat),
                                    formatMoney(conThieu),
                                    formatDate(hanTraLauNhat)
                            }));
                        }

                        if (rows.isEmpty()) {
                            if (progressDialog.isShowing())
                                progressDialog.dismiss();
                            ToastUtils.showLong(context, context.getString(
                                    onlyOwing ? R.string.export_no_owing_customers : R.string.export_no_data));
                            return;
                        }

                        // PDF rendering logic
                        int pageWidth = 2400;
                        int pageHeight = 1600;
                        int margin = 40;
                        int textSize = 28;
                        int cellPaddingX = 12;
                        int cellPaddingY = 14;
                        int minRowHeight = 64;

                        PdfDocument pdfDocument = new PdfDocument();

                        Paint paint = new Paint();
                        paint.setTextSize(textSize);
                        paint.setTextAlign(Paint.Align.LEFT);
                        paint.setColor(Color.BLACK);
                        paint.setAntiAlias(true);

                        Paint paintCenter = new Paint(paint);
                        paintCenter.setTextAlign(Paint.Align.CENTER);

                        Paint paintHeader = new Paint();
                        paintHeader.setTextSize(textSize);
                        paintHeader.setFakeBoldText(true);
                        paintHeader.setTextAlign(Paint.Align.CENTER);
                        paintHeader.setColor(Color.BLACK);
                        paintHeader.setAntiAlias(true);

                        Paint paintLine = new Paint();
                        paintLine.setColor(Color.BLACK);
                        paintLine.setStrokeWidth(2);

                        Paint paintHeaderBorder = new Paint();
                        paintHeaderBorder.setColor(Color.BLACK);
                        paintHeaderBorder.setStrokeWidth(4);

                        Paint paintHeaderBg = new Paint();
                        paintHeaderBg.setARGB(255, 220, 220, 220);

                        Paint paintZebra = new Paint();
                        paintZebra.setARGB(255, 245, 245, 245);

                        Paint.FontMetrics bodyFm = paint.getFontMetrics();
                        float bodyLineHeight = (bodyFm.descent - bodyFm.ascent) + 8f;

                        Paint.FontMetrics headerFm = paintHeader.getFontMetrics();
                        float headerLineHeight = (headerFm.descent - headerFm.ascent) + 6f;

                        int colCount = headers.length;
                        // Tổng độ rộng = 2320 = pageWidth (2400) - 2 * margin (80)
                        int[] colWidths = new int[] {
                                65, 275, 195, 170, 170, 425, 170, 170, 170, 170, 170, 170
                        };
                        int tableWidth = 0;
                        for (int w : colWidths)
                            tableWidth += w;

                        List<List<String>> wrappedHeaders = new ArrayList<>(colCount);
                        int maxHeaderLines = 1;
                        for (int i = 0; i < colCount; i++) {
                            List<String> hLines = wrapText(headers[i], paintHeader, colWidths[i] - cellPaddingX * 2);
                            wrappedHeaders.add(hLines);
                            if (hLines.size() > maxHeaderLines) {
                                maxHeaderLines = hLines.size();
                            }
                        }
                        int headerHeight = Math.max(100,
                                (int) Math.ceil(maxHeaderLines * headerLineHeight + cellPaddingY * 2));

                        PdfDocument.PageInfo pageInfo = new PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1)
                                .create();
                        PdfDocument.Page page = pdfDocument.startPage(pageInfo);
                        Canvas canvas = page.getCanvas();
                        drawPdfTableHeader(canvas, margin, tableWidth, headerHeight, colWidths,
                                wrappedHeaders, headerLineHeight, headerFm,
                                paintHeader, paintHeaderBg, paintLine, paintHeaderBorder);
                        int y = margin + headerHeight;

                        for (int rowIdx = 0; rowIdx < rows.size(); rowIdx++) {
                            RowData row = rows.get(rowIdx);
                            List<List<String>> cellLines = new ArrayList<>(colCount);
                            int maxLines = 1;
                            for (int i = 0; i < colCount; i++) {
                                String value = row.values[i] != null ? row.values[i] : "";
                                Paint cellPaint = (i == 0) ? paintCenter : paint;
                                List<String> lines = wrapText(value, cellPaint, colWidths[i] - cellPaddingX * 2);
                                cellLines.add(lines);
                                if (lines.size() > maxLines) {
                                    maxLines = lines.size();
                                }
                            }

                            int actualRowHeight = Math.max(minRowHeight,
                                    (int) Math.ceil(maxLines * bodyLineHeight + cellPaddingY * 2));

                            // Kiểm tra ngắt trang TRƯỚC khi vẽ để không bị tràn đáy trang
                            if (y + actualRowHeight > pageHeight - margin && y > margin + headerHeight) {
                                pdfDocument.finishPage(page);
                                pageInfo = new PdfDocument.PageInfo.Builder(pageWidth, pageHeight,
                                        pdfDocument.getPages().size() + 1).create();
                                page = pdfDocument.startPage(pageInfo);
                                canvas = page.getCanvas();
                                drawPdfTableHeader(canvas, margin, tableWidth, headerHeight, colWidths,
                                        wrappedHeaders, headerLineHeight, headerFm,
                                        paintHeader, paintHeaderBg, paintLine, paintHeaderBorder);
                                y = margin + headerHeight;
                            }

                            if (rowIdx % 2 == 1) {
                                canvas.drawRect(margin, y, margin + tableWidth, y + actualRowHeight, paintZebra);
                            }

                            int x = margin;
                            for (int i = 0; i < colCount; i++) {
                                List<String> lines = cellLines.get(i);
                                Paint cellPaint = (i == 0) ? paintCenter : paint;

                                canvas.save();
                                canvas.clipRect(x + 2, y + 2, x + colWidths[i] - 2, y + actualRowHeight - 2);
                                float textX = (i == 0) ? (x + colWidths[i] / 2f) : (x + cellPaddingX);
                                float firstBaseline = y + cellPaddingY - bodyFm.ascent;
                                for (int l = 0; l < lines.size(); l++) {
                                    canvas.drawText(lines.get(l), textX, firstBaseline + l * bodyLineHeight, cellPaint);
                                }
                                canvas.restore();

                                canvas.drawLine(x, y, x, y + actualRowHeight, paintLine);
                                x += colWidths[i];
                            }
                            canvas.drawLine(x, y, x, y + actualRowHeight, paintLine);
                            canvas.drawLine(margin, y + actualRowHeight, margin + tableWidth,
                                    y + actualRowHeight, paintLine);
                            y += actualRowHeight;
                        }
                        pdfDocument.finishPage(page);
                        String prefix = onlyOwing ? "DanhSachKhachConNo_" : "DanhSachCongNo_";
                        String fileName = prefix + ExportFileHelper.buildTimestamp() + ".pdf";
                        File tempFile = ExportFileHelper.createTempExportFile(context, fileName);
                        try (FileOutputStream fos = new FileOutputStream(tempFile)) {
                            pdfDocument.writeTo(fos);
                        } finally {
                            pdfDocument.close();
                        }
                        ExportFileHelper.SavedExport saved = ExportFileHelper.publishToDownloads(
                                context, tempFile, fileName, ExportFileHelper.MIME_PDF);

                        if (progressDialog.isShowing())
                            progressDialog.dismiss();
                        ToastUtils.showLong(context,
                                context.getString(R.string.export_pdf_success) + saved.displayPath);
                        ExportFileHelper.showExportSuccessDialog(context, saved, ExportFileHelper.MIME_PDF);
                    } catch (Exception e) {
                        if (progressDialog.isShowing())
                            progressDialog.dismiss();
                        ToastUtils.showLong(context, context.getString(R.string.export_pdf_error) + e.getMessage());
                    }
                }, err -> {
                    if (progressDialog.isShowing())
                        progressDialog.dismiss();
                    ToastUtils.showShort(context, context.getString(R.string.fetch_payments_error) + err);
                });
            }, err -> {
                if (progressDialog.isShowing())
                    progressDialog.dismiss();
                ToastUtils.showShort(context, context.getString(R.string.fetch_debts_error) + err);
            });
        }, err -> {
            if (progressDialog.isShowing())
                progressDialog.dismiss();
            ToastUtils.showShort(context, context.getString(R.string.fetch_customers_error_j) + err);
        });
    }

    private List<String> wrapText(String text, Paint paint, float maxWidth) {
        List<String> lines = new ArrayList<>();
        if (text == null || text.isEmpty()) {
            return lines;
        }
        if (maxWidth <= 0) {
            lines.add(text);
            return lines;
        }

        String[] paragraphs = text.split("\\r?\\n", -1);
        for (String paragraph : paragraphs) {
            String trimmed = paragraph.trim();
            if (trimmed.isEmpty()) {
                lines.add("");
                continue;
            }
            String[] words = trimmed.split("\\s+");
            StringBuilder currentLine = new StringBuilder();
            for (String word : words) {
                if (word.isEmpty()) {
                    continue;
                }
                if (paint.measureText(word) > maxWidth) {
                    if (currentLine.length() > 0) {
                        lines.add(currentLine.toString());
                        currentLine.setLength(0);
                    }
                    int start = 0;
                    while (start < word.length()) {
                        int count = paint.breakText(word, start, word.length(), true, maxWidth, null);
                        if (count <= 0) {
                            count = 1;
                        }
                        String part = word.substring(start, start + count);
                        start += count;
                        if (start < word.length()) {
                            lines.add(part);
                        } else {
                            currentLine.append(part);
                        }
                    }
                } else {
                    String candidate = currentLine.length() == 0 ? word : currentLine + " " + word;
                    if (paint.measureText(candidate) <= maxWidth) {
                        if (currentLine.length() > 0) {
                            currentLine.append(' ');
                        }
                        currentLine.append(word);
                    } else {
                        lines.add(currentLine.toString());
                        currentLine.setLength(0);
                        currentLine.append(word);
                    }
                }
            }
            if (currentLine.length() > 0) {
                lines.add(currentLine.toString());
            }
        }
        return lines;
    }

    private void drawPdfTableHeader(
            Canvas canvas,
            int margin,
            int tableWidth,
            int headerHeight,
            int[] colWidths,
            List<List<String>> wrappedHeaders,
            float headerLineHeight,
            Paint.FontMetrics headerFm,
            Paint paintHeader,
            Paint paintHeaderBg,
            Paint paintLine,
            Paint paintHeaderBorder) {
        canvas.drawRect(margin, margin, margin + tableWidth, margin + headerHeight, paintHeaderBg);
        canvas.drawLine(margin, margin, margin + tableWidth, margin, paintLine);

        int x = margin;
        for (int i = 0; i < colWidths.length; i++) {
            List<String> lines = wrappedHeaders.get(i);
            if (!lines.isEmpty()) {
                float totalTextHeight = (lines.size() - 1) * headerLineHeight + (headerFm.descent - headerFm.ascent);
                float topOffset = (headerHeight - totalTextHeight) / 2f;
                float firstBaseline = margin + topOffset - headerFm.ascent;
                float colCenter = x + colWidths[i] / 2f;

                canvas.save();
                canvas.clipRect(x + 2, margin + 2, x + colWidths[i] - 2, margin + headerHeight - 2);
                for (int l = 0; l < lines.size(); l++) {
                    canvas.drawText(lines.get(l), colCenter, firstBaseline + l * headerLineHeight, paintHeader);
                }
                canvas.restore();
            }
            canvas.drawLine(x, margin, x, margin + headerHeight, paintLine);
            x += colWidths[i];
        }
        canvas.drawLine(x, margin, x, margin + headerHeight, paintLine);
        canvas.drawLine(margin, margin + headerHeight, margin + tableWidth, margin + headerHeight, paintHeaderBorder);
    }

    public void exportQR() {
        String bankId = preferencesHelper.getBankId();
        String accountNo = preferencesHelper.getAccountNo();
        String accountName = preferencesHelper.getAccountName();

        if (bankId.isEmpty() || accountNo.isEmpty()) {
            ToastUtils.showLong(context, context.getString(R.string.please_config_bank));
            return;
        }

        try {
            String encodedAccountName = URLEncoder.encode(accountName, "UTF-8");
            String qrUrl = "https://img.vietqr.io/image/" + bankId + "-" + accountNo + "-compact2.png?accountName="
                    + encodedAccountName;

            AlertDialog.Builder builder = new AlertDialog.Builder(context);
            LayoutInflater inflater = LayoutInflater.from(context);
            View dialogView = inflater.inflate(R.layout.dialog_vietqr, null);

            ImageView imgQR = dialogView.findViewById(R.id.imgVietQR);
            Button btnShareQR = dialogView.findViewById(R.id.btnShareQR);
            Button btnCloseQR = dialogView.findViewById(R.id.btnCloseQR);
            TextView tvInstruction = dialogView.findViewById(R.id.tvVietQRInstruction);
            tvInstruction.setText(R.string.qr_store);

            Glide.with(context).load(qrUrl).into(imgQR);

            builder.setView(dialogView);
            AlertDialog dialog = builder.create();
            if (dialog.getWindow() != null) {
                dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            }

            btnCloseQR.setOnClickListener(v -> dialog.dismiss());
            btnShareQR.setOnClickListener(v -> {
                Intent shareIntent = new Intent(Intent.ACTION_SEND);
                shareIntent.setType("text/plain");
                shareIntent.putExtra(Intent.EXTRA_TEXT, "Mã QR thanh toán cửa hàng: \n" + qrUrl);
                context.startActivity(Intent.createChooser(shareIntent, "Chia sẻ QR qua..."));
            });

            dialog.show();
        } catch (Exception e) {
            ToastUtils.showShort(context, "Lỗi tạo QR: " + e.getMessage());
        }
    }
}
