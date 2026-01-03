package com.example.customer_ledger_app.fragment;

import android.annotation.SuppressLint;
import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.core.content.FileProvider;
import androidx.fragment.app.Fragment;

import com.example.customer_ledger_app.R;
import com.example.customer_ledger_app.helpers.FirebaseHelper;
import com.example.customer_ledger_app.helpers.PreferencesHelper;
import com.example.customer_ledger_app.models.Customer;
import com.example.customer_ledger_app.models.Debt;
import com.example.customer_ledger_app.models.Payment;
import com.google.firebase.firestore.DocumentSnapshot;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.pdf.PdfDocument;

import java.io.File;
import java.io.FileOutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class ExportFragment extends Fragment {
    private Button btnExportExcel, btnExportPDF, btnExportQR;

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_export, container, false);

        btnExportExcel = view.findViewById(R.id.btnExportExcel);
        btnExportPDF = view.findViewById(R.id.btnExportPDF);
        btnExportQR = view.findViewById(R.id.btnExportQR);

        btnExportExcel.setOnClickListener(v -> exportExcel());
        btnExportPDF.setOnClickListener(v -> exportPDF());
        btnExportQR.setOnClickListener(v -> exportQR());

        return view;
    }

    private String formatMoney(long amount) {
        return String.format(Locale.getDefault(), "%,d", amount).replace(',', '.');
    }

    private void exportExcel() {
        android.app.AlertDialog progressDialog = showProgressDialog();
        FirebaseHelper firebaseHelper = new FirebaseHelper(new PreferencesHelper(requireContext()).getUserId());
        firebaseHelper.getCustomers(customersSnapshot -> {
            firebaseHelper.getAllDebts(debtsSnapshot -> {
                firebaseHelper.getAllPayments(paymentsSnapshot -> {
                    try {
                        Workbook workbook = new XSSFWorkbook();
                        Sheet sheet = workbook.createSheet("Danh sách khách hàng");
                        Row header = sheet.createRow(0);
                        String[] headers = {"STT", "Tên Khách hàng", "Số điện thoại", "Ngày tạo KH", "Ngày cập nhật KH", "Ghi chú phiếu nợ", "Tổng nợ", "Ngày tạo phiếu nợ", "Tổng tiền đã trả", "Ngày trả", "Còn thiếu", "Hạn trả tiền"};
                        for (int i = 0; i < headers.length; i++) header.createCell(i).setCellValue(headers[i]);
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
                                if (debt == null || debt.getCustomer_id() == null || !debt.getCustomer_id().equals(customerId)) continue;
                                if (ghiChu.length() > 0) ghiChu.append(", ");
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
                                if (payment != null && payment.getCustomerId() != null && payment.getCustomerId().equals(customerId)) {
                                    tongDaTra += payment.getAmount();
                                    if (ngayTraMoiNhat == null || payment.getPaidDate() > ngayTraMoiNhat) {ngayTraMoiNhat = payment.getPaidDate();}
                                }
                            }
                            conThieu = tongNo - tongDaTra;
                            if (tongNo == 0 && tongDaTra == 0) continue;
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
                        String fileName = "export_" + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(new Date()) + ".xlsx";
                        File downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
                        File file = new File(downloadsDir, fileName);
                        FileOutputStream fos = new FileOutputStream(file);
                        workbook.write(fos);
                        fos.close();
                        workbook.close();
                        if (progressDialog != null && progressDialog.isShowing()) progressDialog.dismiss();
                        Toast.makeText(requireContext(), "Xuất Excel thành công: " + file.getAbsolutePath(), Toast.LENGTH_LONG).show();
                        Intent intent = new Intent(Intent.ACTION_VIEW);
                        Uri uri = FileProvider.getUriForFile(requireContext(), requireContext().getPackageName() + ".provider", file);
                        intent.setDataAndType(uri, "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
                        intent.setFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                        if (intent.resolveActivity(requireContext().getPackageManager()) != null) {
                            startActivity(intent);
                        } else {
                            Toast.makeText(requireContext(), "Không tìm thấy ứng dụng để mở file Excel. Hãy cài đặt ứng dụng đọc Excel như Microsoft Excel hoặc WPS Office.", Toast.LENGTH_LONG).show();
                        }
                    } catch (Exception e) {
                        if (progressDialog != null && progressDialog.isShowing()) progressDialog.dismiss();
                        Toast.makeText(requireContext(), "Lỗi xuất Excel: " + e.getMessage(), Toast.LENGTH_LONG).show();
                    }
                }, err -> {
                    if (progressDialog != null && progressDialog.isShowing()) progressDialog.dismiss();
                    Toast.makeText(requireContext(), "Lỗi lấy payments: " + err, Toast.LENGTH_SHORT).show();
                });
            }, err -> {
                if (progressDialog != null && progressDialog.isShowing()) progressDialog.dismiss();
                Toast.makeText(requireContext(), "Lỗi lấy debts: " + err, Toast.LENGTH_SHORT).show();
            });
        }, err -> {
            if (progressDialog != null && progressDialog.isShowing()) progressDialog.dismiss();
            Toast.makeText(requireContext(), "Lỗi lấy customers: " + err, Toast.LENGTH_SHORT).show();
        });
    }

    private void exportPDF() {
        android.app.AlertDialog progressDialog = showProgressDialog();
        FirebaseHelper firebaseHelper = new FirebaseHelper(new PreferencesHelper(requireContext()).getUserId());
        firebaseHelper.getCustomers(customersSnapshot -> {
            firebaseHelper.getAllDebts(debtsSnapshot -> {
                firebaseHelper.getAllPayments(paymentsSnapshot -> {
                    try {
                        String[] headers = {"STT", "Tên Khách hàng", "Số điện thoại", "Ngày tạo KH", "Ngày cập nhật KH", "Ghi chú phiếu nợ", "Tổng nợ", "Ngày tạo phiếu nợ", "Tổng tiền đã trả", "Ngày trả", "Còn thiếu", "Hạn trả tiền"};
                        class RowData {
                            String[] values;
                            RowData(String[] v) { values = v; }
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
                                if (debt == null || debt.getCustomer_id() == null || !debt.getCustomer_id().equals(customerId)) continue;
                                if (ghiChu.length() > 0) ghiChu.append(", ");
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
                                if (payment != null && payment.getCustomerId() != null && payment.getCustomerId().equals(customerId)) {
                                    tongDaTra += payment.getAmount();
                                    if (ngayTraMoiNhat == null || payment.getPaidDate() > ngayTraMoiNhat) {ngayTraMoiNhat = payment.getPaidDate();}
                                }
                            }
                            conThieu = tongNo - tongDaTra;
                            if (tongNo == 0 && tongDaTra == 0) continue;
                            rows.add(new RowData(new String[]{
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
                        // PDF landscape, wrap text cho ghi chú, làm đẹp bảng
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
                        paintHeaderBg.setARGB(255, 220, 220, 220); // nền xám nhạt
                        Paint paintZebra = new Paint();
                        paintZebra.setARGB(255, 245, 245, 245); // nền dòng xen kẽ
                        int colCount = headers.length;
                        int[] colWidths = new int[]{70, 220, 200, 175, 175, 450, 160, 175, 160, 175, 160, 175};
                        int tableWidth = 0;
                        for (int w : colWidths) tableWidth += w;
                        PdfDocument.PageInfo pageInfo = new PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create();
                        PdfDocument.Page page = pdfDocument.startPage(pageInfo);
                        Canvas canvas = page.getCanvas();
                        // Vẽ nền header
                        canvas.drawRect(margin, margin, margin + tableWidth, margin + headerHeight, paintHeaderBg);
                        // Vẽ header (xuống dòng nếu dài)
                        int x = margin;
                        int headerY = margin + textSize + 20;
                        for (int i = 0; i < colCount; i++) {
                            String header = headers[i];
                            int colCenter = x + colWidths[i] / 2;
                            // Nếu tiêu đề dài hơn colWidths[i], xuống dòng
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
                        // Vẽ viền đậm header
                        Paint paintHeaderBorder = new Paint();
                        paintHeaderBorder.setStrokeWidth(4);
                        canvas.drawLine(margin, margin + headerHeight, margin + tableWidth, margin + headerHeight, paintHeaderBorder);
                        // XÓA dòng vẽ đường kẻ ngang header dư thừa
                        // y = margin + headerHeight;
                        y = margin + headerHeight;
                        // Vẽ từng dòng
                        for (int rowIdx = 0; rowIdx < rows.size(); rowIdx++) {
                            RowData row = rows.get(rowIdx);
                            x = margin;
                            int maxLines = 1;
                            // Tính số dòng thực tế cho ghi chú
                            if (row.values[5] != null && !row.values[5].isEmpty()) {
                                String value = row.values[5];
                                int wrapWidth = colWidths[5] - 20;
                                java.util.List<String> lines = new java.util.ArrayList<>();
                                int start = 0;
                                while (start < value.length()) {
                                    int end = paint.breakText(value, start, value.length(), true, wrapWidth, null);
                                    if (end <= 0) break;
                                    lines.add(value.substring(start, start + end));
                                    start += end;
                                }
                                if (lines.size() > maxLines) maxLines = lines.size();
                            }
                            // Zebra row: vẽ đúng chiều cao dòng thực tế
                            if (rowIdx % 2 == 1) {
                                canvas.drawRect(margin, y, margin + tableWidth, y + rowHeight * maxLines, paintZebra);
                            }
                            for (int i = 0; i < colCount; i++) {
                                String value = row.values[i] != null ? row.values[i] : "";
                                if (i == 5) { // Ghi chú phiếu nợ, wrap text
                                    int wrapWidth = colWidths[i] - 20;
                                    java.util.List<String> lines = new java.util.ArrayList<>();
                                    int start = 0;
                                    while (start < value.length()) {
                                        int end = paint.breakText(value, start, value.length(), true, wrapWidth, null);
                                        if (end <= 0) break;
                                        lines.add(value.substring(start, start + end));
                                        start += end;
                                    }
                                    for (int l = 0; l < lines.size(); l++) {
                                        canvas.drawText(lines.get(l), x + 10, y + textSize + l * (textSize + 4), paint);
                                    }
                                } else if (i == 0) { // STT căn giữa
                                    int colCenter = x + colWidths[i] / 2;
                                    canvas.drawText(value, colCenter, y + textSize, paintHeader);
                                } else {
                                    canvas.drawText(value, x + 10, y + textSize, paint);
                                }
                                // Vẽ đường kẻ dọc cột
                                canvas.drawLine(x, y, x, y + rowHeight * maxLines, paintLine);
                                x += colWidths[i];
                            }
                            // Vẽ đường kẻ dọc cuối bảng
                            canvas.drawLine(x, y, x, y + rowHeight * maxLines, paintLine);
                            // Vẽ đường kẻ ngang dòng
                            canvas.drawLine(margin, y + rowHeight * maxLines, margin + tableWidth, y + rowHeight * maxLines, paintLine);
                            y += rowHeight * maxLines;
                            if (y + rowHeight > pageHeight - margin) {
                                pdfDocument.finishPage(page);
                                pageInfo = new PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pdfDocument.getPages().size() + 1).create();
                                page = pdfDocument.startPage(pageInfo);
                                canvas = page.getCanvas();
                                // Vẽ lại nền header
                                canvas.drawRect(margin, margin, margin + tableWidth, margin + headerHeight, paintHeaderBg);
                                // Vẽ lại header cho trang mới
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
                                canvas.drawLine(margin, margin + headerHeight, margin + tableWidth, margin + headerHeight, paintHeaderBorder);
                                // KHÔNG vẽ lại đường kẻ ngang header dư thừa
                                y = margin + headerHeight;
                            }
                        }
                        pdfDocument.finishPage(page);
                        String fileName = "export_" + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(new Date()) + ".pdf";
                        File downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
                        File file = new File(downloadsDir, fileName);
                        FileOutputStream fos = new FileOutputStream(file);
                        pdfDocument.writeTo(fos);
                        fos.close();
                        pdfDocument.close();
                        if (progressDialog != null && progressDialog.isShowing()) progressDialog.dismiss();
                        Toast.makeText(requireContext(), "Xuất PDF thành công: " + file.getAbsolutePath(), Toast.LENGTH_LONG).show();
                        // Mở file PDF
                        Intent intent = new Intent(Intent.ACTION_VIEW);
                        Uri uri = FileProvider.getUriForFile(requireContext(), requireContext().getPackageName() + ".provider", file);
                        intent.setDataAndType(uri, "application/pdf");
                        intent.setFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                        if (intent.resolveActivity(requireContext().getPackageManager()) != null) {
                            startActivity(intent);
                        } else {
                            Toast.makeText(requireContext(), "Không tìm thấy ứng dụng để mở file PDF. Hãy cài đặt ứng dụng đọc PDF như Adobe Acrobat Reader.", Toast.LENGTH_LONG).show();
                        }
                    } catch (Exception e) {
                        if (progressDialog != null && progressDialog.isShowing()) progressDialog.dismiss();
                        Toast.makeText(requireContext(), "Lỗi xuất PDF: " + e.getMessage(), Toast.LENGTH_LONG).show();
                    }
                }, err -> {
                    if (progressDialog != null && progressDialog.isShowing()) progressDialog.dismiss();
                    Toast.makeText(requireContext(), "Lỗi lấy payments: " + err, Toast.LENGTH_SHORT).show();
                });
            }, err -> {
                if (progressDialog != null && progressDialog.isShowing()) progressDialog.dismiss();
                Toast.makeText(requireContext(), "Lỗi lấy debts: " + err, Toast.LENGTH_SHORT).show();
            });
        }, err -> {
            if (progressDialog != null && progressDialog.isShowing()) progressDialog.dismiss();
            Toast.makeText(requireContext(), "Lỗi lấy customers: " + err, Toast.LENGTH_SHORT).show();
        });
    }

    // Hiển thị ProgressDialog đơn giản
    @SuppressLint("SetTextI18n")
    private AlertDialog showProgressDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(requireContext());
        builder.setCancelable(false);
        // Layout custom: ProgressBar + TextView
        LinearLayout layout = new LinearLayout(requireContext());
        layout.setOrientation(LinearLayout.HORIZONTAL);
        int pad = (int) (16 * getResources().getDisplayMetrics().density);
        layout.setPadding(pad, pad, pad, pad);
        ProgressBar progressBar = new ProgressBar(requireContext());
        TextView textView = new TextView(requireContext());
        textView.setText("Đang xuất file, vui lòng chờ...");
        textView.setTextSize(16);
        textView.setPadding(pad, 0, 0, 0);
        layout.addView(progressBar);
        layout.addView(textView);
        builder.setView(layout);
        AlertDialog dialog = builder.create();
        dialog.show();
        return dialog;
    }

    private void exportQR() {
        Toast.makeText(requireContext(), "Tính năng sắp ra mắt", Toast.LENGTH_SHORT).show();;
    }

    private String formatDate(Long timestamp) {
        if (timestamp == null || timestamp == 0) return "";
        SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
        return sdf.format(new Date(timestamp * 1000L));
    }
}