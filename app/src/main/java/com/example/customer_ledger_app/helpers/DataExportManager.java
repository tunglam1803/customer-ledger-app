package com.example.customer_ledger_app.helpers;

import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.drawable.ColorDrawable;
import android.graphics.pdf.PdfDocument;
import android.net.Uri;
import android.os.Environment;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.core.content.FileProvider;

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

    public void exportExcel() {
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
                        String fileName = "export_"
                                + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(new Date())
                                + ".xlsx";
                        File downloadsDir = Environment
                                .getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
                        File file = new File(downloadsDir, fileName);
                        FileOutputStream fos = new FileOutputStream(file);
                        workbook.write(fos);
                        fos.close();
                        workbook.close();
                        if (progressDialog.isShowing())
                            progressDialog.dismiss();
                        ToastUtils.showLong(context,
                                context.getString(R.string.export_excel_success) + file.getAbsolutePath());
                        Intent intent = new Intent(Intent.ACTION_VIEW);
                        Uri uri = FileProvider.getUriForFile(context,
                                context.getPackageName() + ".provider", file);
                        intent.setDataAndType(uri, "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
                        intent.setFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                        try {
                            context.startActivity(intent);
                        } catch (android.content.ActivityNotFoundException e) {
                            ToastUtils.showLong(context, context.getString(R.string.no_app_for_excel));
                        }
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

                        // PDF rendering logic
                        int pageWidth = 2400;
                        int pageHeight = 1600;
                        int margin = 40;
                        int rowHeight = 90;
                        int headerHeight = 120;
                        int textSize = 30;
                        int y = margin + headerHeight;
                        PdfDocument pdfDocument = new PdfDocument();
                        Paint paint = new Paint();
                        paint.setTextSize(textSize);
                        paint.setTextAlign(Paint.Align.LEFT);
                        paint.setAntiAlias(true);
                        Paint paintHeader = new Paint();
                        paintHeader.setTextSize(textSize);
                        paintHeader.setFakeBoldText(true);
                        paintHeader.setTextAlign(Paint.Align.CENTER);
                        paintHeader.setAntiAlias(true);
                        Paint paintLine = new Paint();
                        paintLine.setStrokeWidth(2);
                        Paint paintHeaderBg = new Paint();
                        paintHeaderBg.setARGB(255, 220, 220, 220);
                        Paint paintZebra = new Paint();
                        paintZebra.setARGB(255, 245, 245, 245);
                        int colCount = headers.length;
                        int[] colWidths = new int[] { 70, 220, 200, 175, 175, 450, 160, 175, 160, 175, 160, 175 };
                        int tableWidth = 0;
                        for (int w : colWidths)
                            tableWidth += w;

                        PdfDocument.PageInfo pageInfo = new PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1)
                                .create();
                        PdfDocument.Page page = pdfDocument.startPage(pageInfo);
                        Canvas canvas = page.getCanvas();
                        canvas.drawRect(margin, margin, margin + tableWidth, margin + headerHeight, paintHeaderBg);
                        int x = margin;
                        int headerY = margin + textSize + 20;

                        // Draw headers
                        for (int i = 0; i < colCount; i++) {
                            String header = headers[i];
                            int colCenter = x + colWidths[i] / 2;
                            if (paintHeader.measureText(header) > colWidths[i] - 20) {
                                String[] words = header.split(" ");
                                StringBuilder line = new StringBuilder();
                                int headerLineY = headerY;
                                for (String word : words) {
                                    if (paintHeader.measureText(line + word + " ") > colWidths[i] - 20) {
                                        canvas.drawText(line.toString(), colCenter, headerLineY, paintHeader);
                                        line = new StringBuilder();
                                        headerLineY += textSize + 4;
                                    }
                                    line.append(word).append(" ");
                                }
                                if (line.length() > 0) {
                                    canvas.drawText(line.toString(), colCenter, headerLineY, paintHeader);
                                }
                            } else {
                                canvas.drawText(header, colCenter, headerY, paintHeader);
                            }
                            x += colWidths[i];
                        }

                        Paint paintHeaderBorder = new Paint();
                        paintHeaderBorder.setStrokeWidth(4);
                        canvas.drawLine(margin, margin + headerHeight, margin + tableWidth, margin + headerHeight,
                                paintHeaderBorder);
                        y = margin + headerHeight;

                        for (int rowIdx = 0; rowIdx < rows.size(); rowIdx++) {
                            RowData row = rows.get(rowIdx);
                            x = margin;
                            int maxLines = 1;
                            if (row.values[5] != null && !row.values[5].isEmpty()) {
                                String value = row.values[5];
                                int wrapWidth = colWidths[5] - 20;
                                List<String> lines = new ArrayList<>();
                                int start = 0;
                                while (start < value.length()) {
                                    int end = paint.breakText(value, start, value.length(), true, wrapWidth, null);
                                    if (end <= 0)
                                        break;
                                    lines.add(value.substring(start, start + end));
                                    start += end;
                                }
                                if (lines.size() > maxLines)
                                    maxLines = lines.size();
                            }
                            if (rowIdx % 2 == 1) {
                                canvas.drawRect(margin, y, margin + tableWidth, y + rowHeight * maxLines, paintZebra);
                            }
                            for (int i = 0; i < colCount; i++) {
                                String value = row.values[i] != null ? row.values[i] : "";
                                if (i == 5) {
                                    int wrapWidth = colWidths[i] - 20;
                                    List<String> lines = new ArrayList<>();
                                    int start = 0;
                                    while (start < value.length()) {
                                        int end = paint.breakText(value, start, value.length(), true, wrapWidth, null);
                                        if (end <= 0)
                                            break;
                                        lines.add(value.substring(start, start + end));
                                        start += end;
                                    }
                                    for (int l = 0; l < lines.size(); l++) {
                                        canvas.drawText(lines.get(l), x + 10, y + textSize + l * (textSize + 4), paint);
                                    }
                                } else if (i == 0) {
                                    int colCenter = x + colWidths[i] / 2;
                                    canvas.drawText(value, colCenter, y + textSize, paintHeader);
                                } else {
                                    canvas.drawText(value, x + 10, y + textSize, paint);
                                }
                                canvas.drawLine(x, y, x, y + rowHeight * maxLines, paintLine);
                                x += colWidths[i];
                            }
                            canvas.drawLine(x, y, x, y + rowHeight * maxLines, paintLine);
                            canvas.drawLine(margin, y + rowHeight * maxLines, margin + tableWidth,
                                    y + rowHeight * maxLines, paintLine);
                            y += rowHeight * maxLines;
                            if (y + rowHeight > pageHeight - margin) {
                                pdfDocument.finishPage(page);
                                pageInfo = new PdfDocument.PageInfo.Builder(pageWidth, pageHeight,
                                        pdfDocument.getPages().size() + 1).create();
                                page = pdfDocument.startPage(pageInfo);
                                canvas = page.getCanvas();
                                canvas.drawRect(margin, margin, margin + tableWidth, margin + headerHeight,
                                        paintHeaderBg);

                                x = margin;
                                int headerY2 = margin + textSize + 20;
                                for (int i = 0; i < colCount; i++) {
                                    String header = headers[i];
                                    int colCenter = x + colWidths[i] / 2;
                                    if (paintHeader.measureText(header) > colWidths[i] - 20) {
                                        String[] words = header.split(" ");
                                        StringBuilder line = new StringBuilder();
                                        int headerLineY = headerY2;
                                        for (String word : words) {
                                            if (paintHeader.measureText(line + word + " ") > colWidths[i] - 20) {
                                                canvas.drawText(line.toString(), colCenter, headerLineY, paintHeader);
                                                line = new StringBuilder();
                                                headerLineY += textSize + 4;
                                            }
                                            line.append(word).append(" ");
                                        }
                                        if (line.length() > 0) {
                                            canvas.drawText(line.toString(), colCenter, headerLineY, paintHeader);
                                        }
                                    } else {
                                        canvas.drawText(header, colCenter, headerY2, paintHeader);
                                    }
                                    x += colWidths[i];
                                }
                                canvas.drawLine(margin, margin + headerHeight, margin + tableWidth,
                                        margin + headerHeight, paintHeaderBorder);
                                y = margin + headerHeight;
                            }
                        }
                        pdfDocument.finishPage(page);
                        String fileName = "export_"
                                + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(new Date())
                                + ".pdf";
                        File downloadsDir = Environment
                                .getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
                        File file = new File(downloadsDir, fileName);
                        FileOutputStream fos = new FileOutputStream(file);
                        pdfDocument.writeTo(fos);
                        fos.close();
                        pdfDocument.close();

                        if (progressDialog.isShowing())
                            progressDialog.dismiss();
                        ToastUtils.showLong(context,
                                context.getString(R.string.export_pdf_success) + file.getAbsolutePath());
                        Intent intent = new Intent(Intent.ACTION_VIEW);
                        Uri uri = FileProvider.getUriForFile(context, context.getPackageName() + ".provider", file);
                        intent.setDataAndType(uri, "application/pdf");
                        intent.setFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                        try {
                            context.startActivity(intent);
                        } catch (android.content.ActivityNotFoundException e) {
                            ToastUtils.showLong(context, context.getString(R.string.no_app_for_pdf));
                        }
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

    public void exportQR() {
        String bankId = preferencesHelper.getBankId();
        String accountNo = preferencesHelper.getAccountNo();
        String accountName = preferencesHelper.getAccountName();

        if (bankId.isEmpty() || accountNo.isEmpty()) {
            ToastUtils.showLong(context, context.getString(R.string.please_config_bank));
            return;
        }

        try {
            String encodedAccountName = URLEncoder.encode(accountName, String.valueOf(R.string.utf8));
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
