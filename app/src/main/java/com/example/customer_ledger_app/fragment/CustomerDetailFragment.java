package com.example.customer_ledger_app.fragment;

import static java.util.Locale.getDefault;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.DatePickerDialog;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.DisplayMetrics;
import android.util.Log;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import com.bumptech.glide.Glide;
import com.bumptech.glide.request.target.CustomTarget;
import com.bumptech.glide.request.transition.Transition;
import com.example.customer_ledger_app.R;
import com.example.customer_ledger_app.adapters.DebtAdapter;
import com.example.customer_ledger_app.helpers.FirebaseHelper;
import com.example.customer_ledger_app.helpers.PreferencesHelper;
import com.example.customer_ledger_app.models.Customer;
import com.example.customer_ledger_app.models.Debt;
import com.example.customer_ledger_app.models.Payment;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import android.app.AlertDialog;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.AppCompatButton;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import com.example.customer_ledger_app.adapters.PaymentAdapter;
import com.google.android.material.tabs.TabLayout;

public class CustomerDetailFragment extends Fragment {
    // Biến lưu trạng thái ảnh cho dialog thêm nợ
    private Uri selectedImageUri = null;
    private String uploadedImageUrl = null;
    private ActivityResultCallback activityResultCallback;
    private ImageView imgAvatar;
    private final ActivityResultLauncher<Intent> imagePickerLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (activityResultCallback != null) {
                    activityResultCallback.onResult(result);
                }
            }
    );

    // Launcher cho chọn avatar khi sửa TTKH
    private ActivityResultLauncher<Intent> avatarPickerLauncher;

    // Interface callback cho dialog
    private interface ActivityResultCallback {
        void onResult(androidx.activity.result.ActivityResult result);
    }

    private EditText etCustomerName, etCustomerAddress, etCustomerDesc, etCreatedAt, etUpdatedAt, etCustomerPhone, etDescription;
    private EditText etDebt, etPaidAmount, etRemainDebt;
    private TextView tvDescription;
    private Button btnEditCustomer, btnExport, btnAddDebt, btnAddPayment;
    private RecyclerView rvDebtHistory, rvPaymentHistory;
    private DebtAdapter debtAdapter;
    private PaymentAdapter paymentAdapter;
    private final List<Debt> debts = new ArrayList<>();
    private final List<Payment> payments = new ArrayList<>();
    private FirebaseHelper firebaseHelper;
    private String customerId, customerName;
    private TabLayout tabHistory;
    // Prevent multiple concurrent exports
    private boolean isExporting = false;

    @SuppressLint("SetTextI18n")
    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
                // Khởi tạo launcher avatarPickerLauncher đúng chuẩn Android
                avatarPickerLauncher = registerForActivityResult(
                        new ActivityResultContracts.StartActivityForResult(),
                        result -> {
                            if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null && result.getData().getData() != null) {
                                Uri avatarUri = result.getData().getData();
                                imgAvatar.setImageURI(avatarUri);
                                // Tự động upload avatar
                                Toast.makeText(getContext(), "Đang upload avatar...", Toast.LENGTH_SHORT).show();
                                uploadImageToSupabase(avatarUri, new OnImageUploadListener() {
                                    @Override
                                    public void onSuccess(String url) {
                                        requireActivity().runOnUiThread(() -> {
                                            imgAvatar.setImageURI(avatarUri);
                                            imgAvatar.setTag(url); // Lưu tạm url vào tag để cập nhật khi lưu
                                            Toast.makeText(getContext(), "Upload avatar thành công", Toast.LENGTH_SHORT).show();
                                        });
                                    }
                                    @Override
                                    public void onFailure(String error) {
                                        requireActivity().runOnUiThread(() -> {
                                            Toast.makeText(getContext(), "Upload avatar thất bại", Toast.LENGTH_SHORT).show();
                                        });
                                    }
                                });
                            }
                        }
                );
        // Không gán lại imagePickerLauncher ở đây nữa (đã khởi tạo ở khai báo class)
        View view = inflater.inflate(R.layout.fragment_customer_detail, container, false);

        // ...gán các view...

        imgAvatar = view.findViewById(R.id.imgAvatar);
        btnEditCustomer = view.findViewById(R.id.btnEditCustomer);

        // Xử lý click avatar: sửa thì chọn ảnh, không sửa thì xem full
        if (imgAvatar != null && btnEditCustomer != null) {
            imgAvatar.setOnClickListener(v -> {
                if (btnEditCustomer.getText().toString().equals("Lưu TTKH")) {
                    // Đang ở chế độ sửa, chọn ảnh mới
                    Intent intent = new Intent(Intent.ACTION_PICK);
                    intent.setType("image/*");
                    avatarPickerLauncher.launch(intent);
                } else {
                    // Không ở chế độ sửa, xem full avatar
                    Object tag = imgAvatar.getTag();
                    String url = null;
                    if (tag instanceof String) url = (String) tag;
                    if (url == null || url.isEmpty()) {
                        return;
                    }
                    showFullImageDialog(url);
                }
            });
        }

        // Hiển thị fragment_container khi mở chi tiết
        View containerView = requireActivity().findViewById(R.id.fragment_container);
        if (containerView != null) containerView.setVisibility(View.VISIBLE);

        etDebt = view.findViewById(R.id.etDebt);
        etPaidAmount = view.findViewById(R.id.etPaidAmount);
        etRemainDebt = view.findViewById(R.id.etRemainDebt);
        etCustomerName = view.findViewById(R.id.etCustomerName);
        etCustomerAddress = view.findViewById(R.id.etCustomerAddress);
        etCustomerDesc = view.findViewById(R.id.etCustomerDesc);
        etCreatedAt = view.findViewById(R.id.etCreatedAt);
        etUpdatedAt = view.findViewById(R.id.etUpdatedAt);
        etCustomerPhone = view.findViewById(R.id.etCustomerPhone);
        btnEditCustomer = view.findViewById(R.id.btnEditCustomer);
        btnAddPayment = view.findViewById(R.id.btnAddPayment);
        btnExport = view.findViewById(R.id.btnExport);
        btnAddDebt = view.findViewById(R.id.btnAddDebt);
        rvDebtHistory = view.findViewById(R.id.rvDebtHistory);
        rvPaymentHistory = view.findViewById(R.id.rvPaymentHistory);
        tabHistory = view.findViewById(R.id.tabHistory);
        imgAvatar = view.findViewById(R.id.imgAvatar);

        // Setup RecyclerView cho nợ
        debtAdapter = new DebtAdapter(debts, this::showDebtOptionsDialog);
        rvDebtHistory.setLayoutManager(new LinearLayoutManager(getContext()));
        rvDebtHistory.setAdapter(debtAdapter);
        // Setup RecyclerView cho thanh toán
        paymentAdapter = new PaymentAdapter(payments, null, null, (payment, customer) -> showPaymentDetailDialog(payment));
        rvPaymentHistory.setLayoutManager(new LinearLayoutManager(getContext()));
        rvPaymentHistory.setAdapter(paymentAdapter);
        rvPaymentHistory.setVisibility(View.GONE);

        // Setup TabLayout
        tabHistory.addTab(tabHistory.newTab().setText("Lịch sử nợ"));
        tabHistory.addTab(tabHistory.newTab().setText("Lịch sử thanh toán"));
        tabHistory.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                if (tab.getPosition() == 0) {
                    rvDebtHistory.setVisibility(View.VISIBLE);
                    rvPaymentHistory.setVisibility(View.GONE);
                } else {
                    rvDebtHistory.setVisibility(View.GONE);
                    rvPaymentHistory.setVisibility(View.VISIBLE);
                }
            }
            @Override public void onTabUnselected(TabLayout.Tab tab) {}
            @Override public void onTabReselected(TabLayout.Tab tab) {}
        });
        btnAddDebt.setOnClickListener(v -> showAddDebtDialog());

        // Get data từ Bundle
        if (getArguments() != null) {
            customerId = getArguments().getString("customerId");
            customerName = getArguments().getString("customerName");
        }

        PreferencesHelper preferencesHelper = new PreferencesHelper(requireContext());
        firebaseHelper = new FirebaseHelper(preferencesHelper.getUserId());

        loadCustomerData();
        loadDebts();
        loadPayments();

        btnEditCustomer.setOnClickListener(v -> {
            if (btnEditCustomer.getText().toString().equals("Sửa TTKH")) {
                // Chuyển sang chế độ sửa, KHÔNG cho sửa ngày tạo
                if (etCustomerName != null) etCustomerName.setEnabled(true);
                if (etCustomerAddress != null) etCustomerAddress.setEnabled(true);
                if (etCustomerDesc != null) etCustomerDesc.setEnabled(true);
                if (etCustomerPhone != null) etCustomerPhone.setEnabled(true);
                if (etCreatedAt != null) etCreatedAt.setEnabled(false); // Không cho sửa ngày tạo
                btnEditCustomer.setText("Lưu TTKH");
            } else {
                // Lưu dữ liệu, ngày cập nhật sẽ tự động update
                String name = etCustomerName.getText().toString().trim();
                String address = etCustomerAddress.getText().toString().trim();
                String desc = etCustomerDesc.getText().toString().trim();
                String phone = etCustomerPhone.getText().toString().trim();
                Map<String, Object> updates = new HashMap<>();
                updates.put("name", name);
                updates.put("address", address);
                updates.put("description", desc);
                updates.put("phone", phone);
                updates.put("updated_at", System.currentTimeMillis() / 1000);
                // Nếu có avatar mới (đã upload), lấy từ tag
                Object avatarTag = imgAvatar.getTag();
                if (avatarTag instanceof String && !((String) avatarTag).isEmpty()) {
                    updates.put("avatar", (String) avatarTag);
                }
                firebaseHelper.updateCustomer(customerId, updates,
                        () -> {
                            if (etCustomerName != null) etCustomerName.setEnabled(false);
                            if (etCustomerAddress != null) etCustomerAddress.setEnabled(false);
                            if (etCustomerDesc != null) etCustomerDesc.setEnabled(false);
                            if (etCustomerPhone != null) etCustomerPhone.setEnabled(false);
                            if (etCreatedAt != null) etCreatedAt.setEnabled(false);
                            btnEditCustomer.setText("Sửa");
                            Toast.makeText(requireContext(), "Cập nhật thành công", Toast.LENGTH_SHORT).show();
                        },
                        error -> Toast.makeText(requireContext(), "Lỗi cập nhật: " + error, Toast.LENGTH_SHORT).show()
                );
            }
        });

        btnExport.setOnClickListener(v -> exportCustomerToExcel());
        btnAddPayment.setOnClickListener(v -> setBtnAddPayment());

        // Xử lý nút back
        ImageButton btnBack = view.findViewById(R.id.btnBack);
        if (btnBack != null) {
            btnBack.setOnClickListener(v -> {
                android.view.View containerView2 = requireActivity().findViewById(R.id.fragment_container);
                if (containerView2 != null) containerView2.setVisibility(android.view.View.GONE);
                requireActivity().onBackPressed();
            });
        }

        return view;
    }

    @SuppressLint("DefaultLocale")
    private void showPaymentDetailDialog(Payment payment) {
        AlertDialog.Builder builder = new AlertDialog.Builder(requireContext());
        LayoutInflater inflater = requireActivity().getLayoutInflater();
        View view = inflater.inflate(R.layout.fragment_payment_detail, null);

        EditText etPaymentAmount = view.findViewById(R.id.etPaymentAmount);
        EditText etPaymentDate = view.findViewById(R.id.etPaymentDate);
        EditText etPaymentNote = view.findViewById(R.id.etPaymentNote);

        etPaymentAmount.setText(String.format("%,d", payment.getAmount()));
        etPaymentDate.setText(formatDate(payment.getPaidDate()));
        etPaymentNote.setText(payment.getNote() != null ? payment.getNote() : "");

        etPaymentAmount.setEnabled(false);
        etPaymentDate.setEnabled(false);
        etPaymentNote.setEnabled(false);

        builder.setView(view);
        AlertDialog dialog = builder.create();
        view.findViewById(R.id.btnCancel).setOnClickListener(v -> dialog.dismiss());
        dialog.show();
    }

    @SuppressLint("NotifyDataSetChanged")
    private void loadPayments() {
        payments.clear();
        firebaseHelper.getAllPayments(paymentsSnapshot -> {
            if (paymentsSnapshot != null) {
                for (DocumentSnapshot doc : paymentsSnapshot) {
                    Payment payment = doc.toObject(Payment.class);
                    if (payment != null && customerId.equals(payment.getCustomerId())) {
                        payments.add(payment);
                    }
                }
                // Sort payments by paidDate descending (newest first)
                payments.sort((p1, p2) -> Long.compare(p2.getPaidDate(), p1.getPaidDate()));
            }
            if (paymentAdapter != null) paymentAdapter.notifyDataSetChanged();
        }, error -> {
            if (paymentAdapter != null) paymentAdapter.notifyDataSetChanged();
        });
    }
    // Hiển thị dialog thêm nợ mới
    @SuppressLint("SetTextI18n")
    private void showAddDebtDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(getContext());
        builder.setTitle("Thêm nợ mới");
        LayoutInflater inflater = LayoutInflater.from(getContext());
        View dialogView = inflater.inflate(R.layout.dialog_debt, null);
        final EditText etAmount = dialogView.findViewById(R.id.etAmount);
        final EditText etDesc = dialogView.findViewById(R.id.etDesc);
        final EditText etCreatedDate = dialogView.findViewById(R.id.etCreatedDate);
        final EditText etDueDate = dialogView.findViewById(R.id.etDueDate);
        final ImageView addDebtImgPreview = dialogView.findViewById(R.id.imgPreview);
        final Button addDebtBtnPickImage = dialogView.findViewById(R.id.btnPickImage);
        final Button addDebtBtnUpload = dialogView.findViewById(R.id.btnUpload);
        selectedImageUri = null;
        uploadedImageUrl = null;
        if (addDebtImgPreview != null) addDebtImgPreview.setVisibility(View.GONE);
        if (addDebtBtnUpload != null) addDebtBtnUpload.setEnabled(false);

        // Callback cho kết quả chọn ảnh
        activityResultCallback = result -> {
            if (result.getResultCode() == android.app.Activity.RESULT_OK && result.getData() != null && result.getData().getData() != null) {
                selectedImageUri = result.getData().getData();
                if (addDebtImgPreview != null) {
                    addDebtImgPreview.setVisibility(View.VISIBLE);
                    addDebtImgPreview.setImageURI(selectedImageUri);
                }
                if (addDebtBtnUpload != null) {
                    addDebtBtnUpload.setEnabled(false);
                    addDebtBtnUpload.setText("Đang upload...");
                }
                // Tự động upload ảnh ngay sau khi chọn
                uploadImageToSupabase(selectedImageUri, new OnImageUploadListener() {
                    @Override
                    public void onSuccess(String url) {
                        requireActivity().runOnUiThread(() -> {
                            uploadedImageUrl = url;
                            if (addDebtBtnUpload != null) {
                                addDebtBtnUpload.setEnabled(false);
                                addDebtBtnUpload.setText("Đã upload");
                            }
                            Toast.makeText(getContext(), "Upload ảnh thành công", Toast.LENGTH_SHORT).show();
                        });
                    }
                    @Override
                    public void onFailure(String error) {
                        requireActivity().runOnUiThread(() -> {
                            if (addDebtBtnUpload != null) {
                                addDebtBtnUpload.setEnabled(true);
                                addDebtBtnUpload.setText("Upload");
                            }
                            Toast.makeText(getContext(), "Upload ảnh thất bại", Toast.LENGTH_SHORT).show();
                        });
                    }
                });
            }
        };

        // Chọn ảnh từ gallery
        if (addDebtBtnPickImage != null) {
            addDebtBtnPickImage.setOnClickListener(v -> {
                android.content.Intent intent = new android.content.Intent(android.content.Intent.ACTION_PICK);
                intent.setType("image/*");
                imagePickerLauncher.launch(intent);
            });
        }

        // Nút upload chỉ để báo trạng thái, không còn upload thủ công nữa

        // Mặc định created date là ngày hiện tại
        Calendar calendar = Calendar.getInstance();
        long defaultDateSeconds = calendar.getTimeInMillis() / 1000L;
        @SuppressLint("SimpleDateFormat") SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy");
        etCreatedDate.setText(sdf.format(calendar.getTime()));
        final long[] createdDateSeconds = {defaultDateSeconds};

        etCreatedDate.setOnClickListener(v -> {
            Calendar cal = Calendar.getInstance();
            new DatePickerDialog(requireContext(), (view, year, month, dayOfMonth) -> {
                cal.set(year, month, dayOfMonth, 0, 0, 0);
                cal.set(Calendar.MILLISECOND, 0);
                long millis = cal.getTimeInMillis();
                createdDateSeconds[0] = millis / 1000L;
                etCreatedDate.setText(sdf.format(cal.getTime()));
            }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show();
        });

        etDueDate.setText(sdf.format(calendar.getTime()));
        final long[] dueDateSeconds = {defaultDateSeconds};

        etDueDate.setOnClickListener(v -> {
            Calendar cal = Calendar.getInstance();
            new DatePickerDialog(requireContext(), (view, year, month, dayOfMonth) -> {
                cal.set(year, month, dayOfMonth, 0, 0, 0);
                cal.set(Calendar.MILLISECOND, 0);
                long millis = cal.getTimeInMillis();
                dueDateSeconds[0] = millis / 1000L;
                etDueDate.setText(sdf.format(cal.getTime()));
            }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show();
        });
        // Format số tiền khi nhập: 1.000.000
        etAmount.addTextChangedListener(new android.text.TextWatcher() {
            private String current = "";
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override
            public void afterTextChanged(android.text.Editable s) {
                if (!s.toString().equals(current)) {
                    etAmount.removeTextChangedListener(this);
                    String cleanString = s.toString().replaceAll("[.,]", "").replaceAll("[^\\d]", "");
                    if (!cleanString.isEmpty()) {
                        long parsed = Long.parseLong(cleanString);
                        String formatted = String.format(getDefault(), "%,d", parsed).replace(',', '.');
                        current = formatted;
                        etAmount.setText(formatted);
                        etAmount.setSelection(formatted.length());
                    } else {
                        current = "";
                        etAmount.setText("");
                    }
                    etAmount.addTextChangedListener(this);
                }
            }
        });
        builder.setView(dialogView);
        builder.setPositiveButton("Thêm", (dialog, which) -> {
            long amount = 0;
            try {
                String amountStr = etAmount.getText().toString().replace(".", "").replace(",", "").replaceAll("[^\\d]", "");
                amount = Long.parseLong(amountStr);
            } catch (Exception ignored) {}
            String desc = etDesc.getText().toString();
            long dueDate = dueDateSeconds[0];
            long createDate = createdDateSeconds[0];
            Debt debt = new Debt();
            debt.setCustomer_id(customerId);
            debt.setAmount(amount);
            debt.setDescription(desc);
            debt.setDue_date(dueDate);
            debt.setCreated_at(createDate);
            debt.setStatus("unpaid");
            if (uploadedImageUrl != null) {
                debt.setImageUrl(uploadedImageUrl);
            }
            firebaseHelper.addDebt(debt, this::loadDebts, err -> Toast.makeText(getContext(), "Lỗi thêm nợ: " + err, Toast.LENGTH_SHORT).show());
        });
        builder.setNegativeButton("Hủy", null);
        builder.show();
    }

    // Upload ảnh lên Supabase Storage
    private void uploadImageToSupabase(Uri uri, OnImageUploadListener listener) {
        String SUPABASE_URL = "https://boqgcmjxpvdbmhfywwho.supabase.co";
        String SUPABASE_ANON_KEY = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJzdXBhYmFzZSIsInJlZiI6ImJvcWdjbWp4cHZkYm1oZnl3d2hvIiwicm9sZSI6ImFub24iLCJpYXQiOjE3NjY5ODk4MjEsImV4cCI6MjA4MjU2NTgyMX0.f4AJM5hAzHNWXQPkPRhDGVf7Ka_FMwUUqrEjgQ_okZk";
        String BUCKET = "uploads"; // Đổi tên bucket nếu khác
        String fileName = "debt_" + (System.currentTimeMillis()/1000) + ".jpg";
        String uploadUrl = SUPABASE_URL + "/storage/v1/object/" + BUCKET + "/" + fileName;

        try {
            InputStream inputStream = getContext().getContentResolver().openInputStream(uri);
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            int nRead;
            byte[] data = new byte[4096];
            while ((nRead = inputStream.read(data, 0, data.length)) != -1) {
                buffer.write(data, 0, nRead);
            }
            buffer.flush();
            byte[] imageBytes = buffer.toByteArray();

            okhttp3.RequestBody body = okhttp3.RequestBody.create(imageBytes, okhttp3.MediaType.parse("image/jpeg"));
            okhttp3.Request request = new okhttp3.Request.Builder()
                .url(uploadUrl)
                .addHeader("Authorization", "Bearer " + SUPABASE_ANON_KEY)
                .put(body)
                .build();

            new okhttp3.OkHttpClient().newCall(request).enqueue(new okhttp3.Callback() {
                @Override
                public void onFailure(okhttp3.Call call, java.io.IOException e) {
                        Log.e("SupabaseUpload", "Upload failed: " + e.getMessage(), e);
                    listener.onFailure(e.getMessage());
                }
                @Override
                public void onResponse(okhttp3.Call call, okhttp3.Response response) throws java.io.IOException {
                        if (response.isSuccessful()) {
                            String publicUrl = SUPABASE_URL + "/storage/v1/object/public/" + BUCKET + "/" + fileName;
                            listener.onSuccess(publicUrl);
                        } else {
                            String errorBody = response.body() != null ? response.body().string() : "";
                            Log.e("SupabaseUpload", "Upload failed: " + response.message() + ", body: " + errorBody);
                            listener.onFailure("Upload failed: " + response.message() + ", body: " + errorBody);
                        }
                }
            });
        } catch (Exception e) {
            listener.onFailure(e.getMessage());
        }
    }

    private interface OnImageUploadListener {
        void onSuccess(String url);
        void onFailure(String error);
    }

    // Hiển thị dialog sửa/xóa nợ
    @SuppressLint("SimpleDateFormat")
    private void showDebtOptionsDialog(Debt debt) {
        AlertDialog.Builder builder = new AlertDialog.Builder(getContext());
        LayoutInflater inflater = LayoutInflater.from(getContext());
        View dialogView = inflater.inflate(R.layout.dialog_add_debt, null);

        EditText etDescription = dialogView.findViewById(R.id.etDescription);
        EditText etAmount = dialogView.findViewById(R.id.etAmount);
        EditText etCreatedDate = dialogView.findViewById(R.id.etCreatedDate);
        EditText etDueDate = dialogView.findViewById(R.id.etDueDate);
        View btnDelete = dialogView.findViewById(R.id.btnDeleteDebt);
        AppCompatButton btnSave = dialogView.findViewById(R.id.btnSave);
        Button btnPickImage = dialogView.findViewById(R.id.btnPickImage);
        Button btnUpload = dialogView.findViewById(R.id.btnUpload);
        ImageView imgPreview = dialogView.findViewById(R.id.imgPreview);
        AppCompatButton btnPay = dialogView.findViewById(R.id.btnPay);
        if (btnPay != null) {
            btnPay.setOnClickListener(v -> {
                // Hiển thị dialog ghi nhận thanh toán
                AlertDialog.Builder payBuilder = new AlertDialog.Builder(getContext());
                LayoutInflater payInflater = LayoutInflater.from(getContext());
                View payView = payInflater.inflate(R.layout.dialog_payment, null);
                EditText etPaymentAmount = payView.findViewById(R.id.etPaymentAmount);
                EditText etPaymentDate = payView.findViewById(R.id.etPaymentDate);
                EditText etPaymentNote = payView.findViewById(R.id.etPaymentNote);
                AppCompatButton btnSavePayment = payView.findViewById(R.id.btnSave);
                AppCompatButton btnCancelPayment = payView.findViewById(R.id.btnCancel);

                // Mặc định ngày thanh toán là hôm nay
                Calendar cal = Calendar.getInstance();
                SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy");
                etPaymentDate.setText(sdf.format(cal.getTime()));
                final long[] paidDateSeconds = {cal.getTimeInMillis() / 1000L};
                etPaymentDate.setOnClickListener(dateV -> {
                    Calendar c = Calendar.getInstance();
                    new DatePickerDialog(requireContext(), (view, year, month, dayOfMonth) -> {
                        c.set(year, month, dayOfMonth, 0, 0, 0);
                        c.set(Calendar.MILLISECOND, 0);
                        paidDateSeconds[0] = c.getTimeInMillis() / 1000L;
                        etPaymentDate.setText(sdf.format(c.getTime()));
                    }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show();
                });
                etPaymentAmount.setText(String.format(getDefault(), "%,d", debt.getAmount()).replace(',', '.'));
                etPaymentNote.setText(debt.getDescription());

                payBuilder.setView(payView);
                AlertDialog payDialog = payBuilder.create();

                btnSavePayment.setOnClickListener(saveV -> {
                    String amountStr = etPaymentAmount.getText().toString().replace(".", "").replace(",", "").replaceAll("[^\\d]", "");
                    if (amountStr.isEmpty()) {
                        etPaymentAmount.setError("Vui lòng nhập số tiền");
                        return;
                    }
                    long amount = 0;
                    try {
                        amount = Long.parseLong(amountStr);
                    } catch (Exception ignored) {}
                    if (amount <= 0) {
                        etPaymentAmount.setError("Số tiền phải > 0");
                        return;
                    }
                    String note = etPaymentNote.getText().toString();
                    // Lưu payment và gắn debtId
                    Payment payment = new Payment();
                    payment.setCustomerId(debt.getCustomer_id());
                    payment.setAmount(amount);
                    payment.setPaidDate(paidDateSeconds[0]);
                    payment.setNote(note);
                    payment.setDebtId(debt.getId());
                    // Gọi FirebaseHelper để lưu
                    firebaseHelper.addPayment(payment, () -> {
                        // Sau khi lưu payment, kiểm tra tổng payment cho debtId này
                        FirebaseFirestore.getInstance().collection("payments")
                            .whereEqualTo("debtId", debt.getId())
                            .get()
                            .addOnSuccessListener(querySnapshot -> {
                                long totalPaidForDebt = 0;
                                if (querySnapshot != null) {
                                    for (DocumentSnapshot doc : querySnapshot.getDocuments()) {
                                        Payment p = doc.toObject(Payment.class);
                                        if (p != null) {
                                            totalPaidForDebt += p.getAmount();
                                        }
                                    }
                                }
                                if (totalPaidForDebt >= debt.getAmount()) {
                                    Map<String, Object> updates = new HashMap<>();
                                    updates.put("status", "paid");
                                    FirebaseFirestore.getInstance().collection("debts")
                                        .document(debt.getId())
                                        .update(updates)
                                        .addOnSuccessListener(aVoid -> {
                                            loadDebts();
                                        });
                                }
                                Toast.makeText(getContext(), "Đã ghi nhận thanh toán", Toast.LENGTH_SHORT).show();
                                loadPayments();
                                loadDebtAndPaymentForCustomer(debt.getCustomer_id());
                                payDialog.dismiss();
                            })
                            .addOnFailureListener(e -> {
                                Toast.makeText(getContext(), "Lỗi kiểm tra thanh toán: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                            });
                    }, error -> {
                        Toast.makeText(getContext(), "Lỗi: " + error, Toast.LENGTH_SHORT).show();
                    });
                });
                btnCancelPayment.setOnClickListener(cancelV -> payDialog.dismiss());
                payDialog.show();
            });
        }

        etDescription.setText(debt.getDescription() != null ? debt.getDescription() : "");
        etAmount.setText(String.format(getDefault(), "%,d", debt.getAmount()).replace(',', '.'));
        if (debt.getCreated_at() > 0) {
            SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy");
            etCreatedDate.setText(sdf.format(new Date(debt.getCreated_at() * 1000L)));
        } else {
            etCreatedDate.setText("");
        }
        if (debt.getDue_date() > 0) {
            SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy");
            etDueDate.setText(sdf.format(new Date(debt.getDue_date() * 1000L)));
        } else {
            etDueDate.setText("");
        }

        // Hiển thị ảnh công nợ nếu có
        if (imgPreview != null) {
            if (debt.getImageUrl() != null && !debt.getImageUrl().isEmpty()) {
                imgPreview.setVisibility(View.VISIBLE);
                try {
                    Glide.with(requireContext()).load(debt.getImageUrl()).into(imgPreview);
                } catch (Exception ignored) {}
                // Thêm sự kiện click để phóng to ảnh
                imgPreview.setOnClickListener(v -> showFullImageDialog(debt.getImageUrl()));
            } else {
                imgPreview.setVisibility(View.GONE);
            }
        }
        if (btnPickImage != null) btnPickImage.setEnabled(false);
        if (btnUpload != null) btnUpload.setEnabled(false);

        // Ban đầu: chỉ xem, không cho sửa
        etDescription.setEnabled(false);
        etAmount.setEnabled(false);
        etDueDate.setEnabled(false);
        etCreatedDate.setEnabled(false);

        // Nếu phiếu nợ đã thanh toán thì disable nút Sửa, chỉ cho xóa
        if (debt.getStatus() != null && debt.getStatus().equals("paid")) {
            btnSave.setEnabled(false);
            btnPay.setEnabled(false);
            btnPay.setBackgroundColor(Color.parseColor("#B8B8B8"));
            btnSave.setText("Đã thanh toán");
        } else {
            btnSave.setText("Sửa");
        }

        // Chọn ngày cho etDueDate (chỉ khi cho sửa)
        etDueDate.setOnClickListener(v -> {
            if (etDueDate.isEnabled()) {
                Calendar calendar = Calendar.getInstance();
                if (debt.getDue_date() > 0) calendar.setTimeInMillis(debt.getDue_date() * 1000L);
                new DatePickerDialog(getContext(), (view, year, month, dayOfMonth) -> {
                    calendar.set(year, month, dayOfMonth, 0, 0, 0);
                    calendar.set(Calendar.MILLISECOND, 0);
                    long millis = calendar.getTimeInMillis();
                    etDueDate.setText(new SimpleDateFormat("dd/MM/yyyy").format(new Date(millis)));
                }, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH)).show();
            }
        });

        etCreatedDate.setOnClickListener(v -> {
            if (etCreatedDate.isEnabled()) {
                Calendar calendar = Calendar.getInstance();
                if (debt.getDue_date() > 0) calendar.setTimeInMillis(debt.getDue_date() * 1000L);
                new DatePickerDialog(getContext(), (view, year, month, dayOfMonth) -> {
                    calendar.set(year, month, dayOfMonth, 0, 0, 0);
                    calendar.set(Calendar.MILLISECOND, 0);
                    long millis = calendar.getTimeInMillis();
                    etCreatedDate.setText(new SimpleDateFormat("dd/MM/yyyy").format(new Date(millis)));
                }, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH)).show();
            }
        });

        // Chọn lại ảnh và upload khi ấn Sửa
        final String[] newImageUrl = {null};
        final android.net.Uri[] newSelectedImageUri = {null};
        if (btnPickImage != null) {
            btnPickImage.setOnClickListener(v -> {
                android.content.Intent intent = new android.content.Intent(android.content.Intent.ACTION_PICK);
                intent.setType("image/*");
                imagePickerLauncher.launch(intent);
            });
        }
        if (btnUpload != null) {
            btnUpload.setOnClickListener(v -> {
                if (newSelectedImageUri[0] == null) {
                    Toast.makeText(getContext(), "Chưa chọn ảnh", Toast.LENGTH_SHORT).show();
                    return;
                }
                btnUpload.setEnabled(false);
                btnUpload.setText("Đang upload...");
                uploadImageToSupabase(newSelectedImageUri[0], new OnImageUploadListener() {
                    @Override
                    public void onSuccess(String url) {
                        requireActivity().runOnUiThread(() -> {
                            newImageUrl[0] = url;
                            Toast.makeText(getContext(), "Upload thành công", Toast.LENGTH_SHORT).show();
                            btnUpload.setText("Đã upload");
                            btnUpload.setEnabled(true);
                            if (imgPreview != null) {
                                imgPreview.setVisibility(View.VISIBLE);
                                try {
                                    com.bumptech.glide.Glide.with(getContext()).load(url).into(imgPreview);
                                } catch (Exception e) {}
                            }
                        });
                    }
                    @Override
                    public void onFailure(String error) {
                        requireActivity().runOnUiThread(() -> {
                            Toast.makeText(getContext(), "Upload thất bại", Toast.LENGTH_SHORT).show();
                            btnUpload.setEnabled(true);
                            btnUpload.setText("Upload");
                        });
                    }
                });
            });
        }

        // Callback chọn ảnh mới
        activityResultCallback = result -> {
            if (result.getResultCode() == android.app.Activity.RESULT_OK && result.getData() != null && result.getData().getData() != null) {
                newSelectedImageUri[0] = result.getData().getData();
                if (imgPreview != null) {
                    imgPreview.setVisibility(View.VISIBLE);
                    imgPreview.setImageURI(newSelectedImageUri[0]);
                    // Nếu chọn ảnh mới, cho phép phóng to ảnh preview mới
                    imgPreview.setOnClickListener(v -> showFullImageDialog(newSelectedImageUri[0] != null ? newSelectedImageUri[0].toString() : null));
                }
                if (btnUpload != null) btnUpload.setEnabled(true);
            }
        };

        builder.setView(dialogView);
        AlertDialog dialog = builder.create();
        dialog.show();

        btnDelete.setOnClickListener(v -> {
            confirmDeleteDebt(debt);
            dialog.dismiss();
        });

        btnSave.setOnClickListener(v -> {
            if (!etDescription.isEnabled()) {
                etDescription.setEnabled(true);
                etAmount.setEnabled(true);
                etDueDate.setEnabled(true);
                etCreatedDate.setEnabled(true);
                btnSave.setText("Lưu");
                if (btnPickImage != null) btnPickImage.setEnabled(true);
                if (btnUpload != null) btnUpload.setEnabled(false); // Chỉ enable khi chọn ảnh
            } else {
                // Lưu dữ liệu
                String desc = etDescription.getText().toString();
                long amount = 0;
                try {
                    String amountStr = etAmount.getText().toString().replace(".", "").replace(",", "").replaceAll("[^\\d]", "");
                    amount = Long.parseLong(amountStr);
                } catch (Exception ignored) {}
                long dueDate = 0;
                try {
                    String dueDateStr = etDueDate.getText().toString();
                    if (!dueDateStr.isEmpty()) {
                        Date date = new SimpleDateFormat("dd/MM/yyyy").parse(dueDateStr);
                        dueDate = date.getTime() / 1000L;
                    }
                } catch (Exception ignored) {}
                long createdDate = 0;
                try {
                    String createdDateStr = etCreatedDate.getText().toString();
                    if (!createdDateStr.isEmpty()) {
                        Date date = new SimpleDateFormat("dd/MM/yyyy").parse(createdDateStr);
                        createdDate = date.getTime() / 1000L;
                    }
                } catch (Exception ignored) {}
                Map<String, Object> updates = new HashMap<>();
                updates.put("amount", amount);
                updates.put("description", desc);
                updates.put("due_date", dueDate);
                updates.put("created_at", createdDate);
                updates.put("updated_at", System.currentTimeMillis()/1000);
                if (newImageUrl[0] != null) {
                    updates.put("imageUrl", newImageUrl[0]);
                }
                FirebaseFirestore.getInstance().collection("debts")
                        .document(debt.getId())
                        .update(updates)
                        .addOnSuccessListener(aVoid -> {
                            loadDebts();
                            Toast.makeText(getContext(), "Đã lưu phiếu nợ", Toast.LENGTH_SHORT).show();
                            dialog.dismiss();
                        })
                        .addOnFailureListener(e -> Toast.makeText(getContext(), "Lỗi cập nhật: " + e.getMessage(), Toast.LENGTH_SHORT).show());
            }
        });
    }

    private void showEditDebtDialog(Debt debt) {
        AlertDialog.Builder builder = new AlertDialog.Builder(getContext());
        builder.setTitle("Sửa phiếu nợ");
        LayoutInflater inflater = LayoutInflater.from(getContext());
        View dialogView = inflater.inflate(R.layout.dialog_debt, null);
        final EditText etAmount = dialogView.findViewById(R.id.etAmount);
        final EditText etDesc = dialogView.findViewById(R.id.etDesc);
        final EditText etDueDate = dialogView.findViewById(R.id.etDueDate);
        // Format số tiền khi nhập: 1.000.000
        etAmount.addTextChangedListener(new TextWatcher() {
            private String current = "";
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override
            public void afterTextChanged(Editable s) {
                if (!s.toString().equals(current)) {
                    etAmount.removeTextChangedListener(this);
                    String cleanString = s.toString().replaceAll("[.,]", "").replaceAll("[^\\d]", "");
                    if (!cleanString.isEmpty()) {
                        long parsed = Long.parseLong(cleanString);
                        String formatted = String.format(getDefault(), "%,d", parsed).replace(',', '.');
                        current = formatted;
                        etAmount.setText(formatted);
                        etAmount.setSelection(formatted.length());
                    } else {
                        current = "";
                        etAmount.setText("");
                    }
                    etAmount.addTextChangedListener(this);
                }
            }
        });
        etAmount.setText(String.format(getDefault(), "%,d", debt.getAmount()).replace(',', '.'));
        etDesc.setText(debt.getDescription());
        final long[] dueDateSeconds = {debt.getDue_date()};
        if (debt.getDue_date() > 0) {
            SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy");
            etDueDate.setText(sdf.format(new Date(debt.getDue_date() * 1000L)));
        }
        etDueDate.setOnClickListener(v -> {
            Calendar calendar = Calendar.getInstance();
            if (dueDateSeconds[0] > 0) calendar.setTimeInMillis(dueDateSeconds[0] * 1000L);
            new android.app.DatePickerDialog(getContext(), (view, year, month, dayOfMonth) -> {
                calendar.set(year, month, dayOfMonth, 0, 0, 0);
                calendar.set(Calendar.MILLISECOND, 0);
                long millis = calendar.getTimeInMillis();
                dueDateSeconds[0] = millis / 1000L;
                SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy");
                etDueDate.setText(sdf.format(calendar.getTime()));
            }, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH)).show();
        });
        builder.setView(dialogView);
        builder.setPositiveButton("Lưu", (dialog, which) -> {
            long amount = 0;
            try {
                String amountStr = etAmount.getText().toString().replace(".", "").replace(",", "").replaceAll("[^\\d]", "");
                amount = Long.parseLong(amountStr);
            } catch (Exception ignored) {}
            String desc = etDesc.getText().toString();
            long dueDate = dueDateSeconds[0];
            Map<String, Object> updates = new HashMap<>();
            updates.put("amount", amount);
            updates.put("description", desc);
            updates.put("due_date", dueDate);
            updates.put("updated_at", System.currentTimeMillis()/1000);
            FirebaseFirestore.getInstance().collection("debts")
                    .document(debt.getId())
                    .update(updates)
                    .addOnSuccessListener(aVoid -> loadDebts())
                    .addOnFailureListener(e -> Toast.makeText(getContext(), "Lỗi cập nhật: " + e.getMessage(), Toast.LENGTH_SHORT).show());
        });
        builder.setNegativeButton("Hủy", null);
        builder.show();
    }

    private void confirmDeleteDebt(Debt debt) {
        new AlertDialog.Builder(getContext())
                .setTitle("Xóa phiếu nợ")
                .setMessage("Bạn có chắc muốn xóa phiếu nợ này?")
                .setPositiveButton("Xóa", (dialog, which) -> {
                    FirebaseFirestore.getInstance().collection("debts")
                            .document(debt.getId())
                            .delete()
                            .addOnSuccessListener(aVoid -> {
                                loadDebts();
                                Toast.makeText(
                                        requireContext(),
                                        "Đã xóa phiếu nợ",
                                        Toast.LENGTH_SHORT
                                ).show();
                            })
                            .addOnFailureListener(e ->
                                    Toast.makeText(
                                            requireContext(),
                                            "Lỗi xóa: " + e.getMessage(),
                                            Toast.LENGTH_SHORT
                                    ).show()
                            );
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    @SuppressLint("DefaultLocale")
    private void loadCustomerData() {
        // Lấy thông tin khách hàng từ Firestore
        firebaseHelper.getCustomers(querySnapshot -> {
            if (querySnapshot != null && !querySnapshot.isEmpty()) {
                for (DocumentSnapshot doc : querySnapshot) {
                    if (doc.getId().equals(customerId)) {
                        Customer customer = doc.toObject(Customer.class);
                        if (customer != null) {
                            etCustomerName.setText(customer.getName());
                            etCustomerPhone.setText(customer.getPhone());
                            etCustomerAddress.setText(customer.getAddress() != null ? customer.getAddress() : "Chưa có địa chỉ");
                            etCustomerDesc.setText(customer.getDescription() != null ? customer.getDescription() : "Chưa có ghi chú");
                            etCreatedAt.setText(formatDate(customer.getCreated_at()));
                            etUpdatedAt.setText(formatDate(customer.getUpdated_at()));
                            // Hiển thị avatar nếu có
                            if (imgAvatar != null) {
                                if (customer.getAvatar() != null && !customer.getAvatar().isEmpty()) {
                                    Glide.with(imgAvatar.getContext())
                                            .load(customer.getAvatar())
                                            .placeholder(R.drawable.ic_person)
                                            .error(R.drawable.ic_person)
                                            .into(imgAvatar);
                                    imgAvatar.setTag(customer.getAvatar());
                                } else {
                                    imgAvatar.setImageResource(R.drawable.ic_person);
                                    imgAvatar.setTag("");
                                }
                            }
                            loadDebtAndPaymentForCustomer(customerId);
                        }
                        break;
                    }
                }
            }
        }, error -> {
            Toast.makeText(requireContext(), "Lỗi: " + error, Toast.LENGTH_SHORT).show();
        });
    }

    // Lấy tổng nợ và tổng trả cho customerId
    @SuppressLint({"DefaultLocale", "SetTextI18n"})
    private void loadDebtAndPaymentForCustomer(String customerId) {
        // Tối ưu: chỉ lấy debts/payments của customerId, cập nhật UI sau khi cả hai đều xong
        final long[] totalDebt = {0};
        final long[] totalPaid = {0};
        final boolean[] debtsLoaded = {false};
        final boolean[] paymentsLoaded = {false};

        // Lấy debts của customerId
        firebaseHelper.getDebts(customerId, debtsSnapshot -> {
            if (debtsSnapshot != null) {
                for (DocumentSnapshot doc : debtsSnapshot) {
                    Debt debt = doc.toObject(Debt.class);
                    if (debt != null) {
                        totalDebt[0] += debt.getAmount();
                    }
                }
            }
            debtsLoaded[0] = true;
            // Khi cả hai đã xong thì cập nhật UI
            if (paymentsLoaded[0]) {
                updateDebtUI(totalDebt[0], totalPaid[0]);
            }
        }, error -> {
            debtsLoaded[0] = true;
            if (paymentsLoaded[0]) {
                updateDebtUI(totalDebt[0], totalPaid[0]);
            }
        });

        // Lấy payments của customerId
        firebaseHelper.getAllPayments(paymentsSnapshot -> {
            if (paymentsSnapshot != null) {
                for (DocumentSnapshot doc : paymentsSnapshot) {
                    Payment payment = doc.toObject(Payment.class);
                    if (payment != null && customerId.equals(payment.getCustomerId())) {
                        totalPaid[0] += payment.getAmount();
                    }
                }
            }
            paymentsLoaded[0] = true;
            if (debtsLoaded[0]) {
                updateDebtUI(totalDebt[0], totalPaid[0]);
            }
        }, error -> {
            paymentsLoaded[0] = true;
            if (debtsLoaded[0]) {
                updateDebtUI(totalDebt[0], totalPaid[0]);
            }
        });
    }

    // Hàm cập nhật UI tổng nợ, đã trả, còn nợ
    private void updateDebtUI(long totalDebt, long totalPaid) {
        long remain = totalDebt - totalPaid;
        etDebt.setText(String.format("%,d VNĐ", totalDebt));
        etPaidAmount.setText(String.format("%,d VNĐ", totalPaid));
        etRemainDebt.setText(String.format("%,d VNĐ", remain));
    }

    private String formatDate(Long timestamp) {
        if (timestamp == null) return "";
        SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy");
        Date date = new Date(timestamp * 1000L);
        return sdf.format(date);
    }

    @SuppressLint("NotifyDataSetChanged")
    private void loadDebts() {
        firebaseHelper.getDebts(customerId,
                querySnapshot -> {
                    debts.clear();
                    if (querySnapshot != null) {
                        querySnapshot.forEach(doc -> {
                            Debt debt = doc.toObject(Debt.class);
                            if (debt != null) debt.setId(doc.getId());
                            debts.add(debt);
                        });
                        // Sort debts by due_date descending (newest first)
                        debts.sort((d1, d2) -> Long.compare(d2.getDue_date(), d1.getDue_date()));
                    }
                    if (debtAdapter != null) {
                        debtAdapter.notifyDataSetChanged();
                    }
                    updateStats();
                },
                error -> {
                    Toast.makeText(requireContext(), "Lỗi: " + error, Toast.LENGTH_SHORT).show();
                }
        );
    }

    @SuppressLint("DefaultLocale")
    private void updateStats() {
        long totalDebt = 0;
        long paid = 0;

        for (Debt debt : debts) {
            if (debt.getStatus() != null && debt.getStatus().equals("unpaid")) {
                totalDebt += debt.getAmount();
            } else {
                paid += debt.getAmount();
            }
        }

        etDebt.setText(String.format("%,d VNĐ", totalDebt + paid));
        etPaidAmount.setText(String.format("%,d VNĐ", paid));
        etRemainDebt.setText(String.format("%,d VNĐ", totalDebt));
    }

    private void setBtnAddPayment() {
        if (btnAddPayment != null) {
            btnAddPayment.setOnClickListener(v -> {
                // Lấy số còn nợ hiện tại
                long remainDebt = 0;
                try {
                    String remainStr = etRemainDebt.getText().toString().replace("VNĐ", "").replace(".", "").replace(",", "").replaceAll("[^\\d]", "").trim();
                    if (!remainStr.isEmpty()) remainDebt = Long.parseLong(remainStr);
                } catch (Exception ignored) {}
                if (remainDebt <= 0) {
                    Toast.makeText(getContext(), "Không còn nợ để thanh toán!", Toast.LENGTH_SHORT).show();
                    return;
                }
                // Hiển thị dialog nhập số tiền thanh toán
                AlertDialog.Builder builder = new AlertDialog.Builder(getContext());
                builder.setTitle("Thanh toán công nợ");
                LayoutInflater inflater = LayoutInflater.from(getContext());
                View dialogView = inflater.inflate(R.layout.dialog_payment, null);
                EditText etPaymentAmount = dialogView.findViewById(R.id.etPaymentAmount);
                EditText etPaymentDate = dialogView.findViewById(R.id.etPaymentDate);
                EditText etPaymentNote = dialogView.findViewById(R.id.etPaymentNote);
                AppCompatButton btnSave = dialogView.findViewById(R.id.btnSave);
                AppCompatButton btnCancel = dialogView.findViewById(R.id.btnCancel);
                // Mặc định số tiền là còn nợ
                etPaymentAmount.setText(String.format("% ,d", remainDebt).replace(',', '.'));
                // Mặc định ngày thanh toán là hôm nay
                Calendar cal = Calendar.getInstance();
                SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy");
                etPaymentDate.setText(sdf.format(cal.getTime()));
                final long[] paidDateSeconds = {cal.getTimeInMillis() / 1000L};
                etPaymentDate.setOnClickListener(dateV -> {
                    Calendar c = Calendar.getInstance();
                    new DatePickerDialog(getContext(), (view, year, month, dayOfMonth) -> {
                        c.set(year, month, dayOfMonth, 0, 0, 0);
                        c.set(Calendar.MILLISECOND, 0);
                        long millis = c.getTimeInMillis();
                        paidDateSeconds[0] = millis / 1000L;
                        etPaymentDate.setText(sdf.format(c.getTime()));
                    }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show();
                });
                builder.setView(dialogView);
                AlertDialog dialog = builder.create();
                btnSave.setOnClickListener(saveV -> {
                    String amountStr = etPaymentAmount.getText().toString().replace(".", "").replace(",", "").replaceAll("[^\\d]", "");
                    if (amountStr.isEmpty()) {
                        Toast.makeText(getContext(), "Vui lòng nhập số tiền!", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    long amount = 0;
                    try { amount = Long.parseLong(amountStr); } catch (Exception ignored) {}
                    if (amount <= 0) {
                        Toast.makeText(getContext(), "Số tiền phải > 0!", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    String note = etPaymentNote.getText().toString();
                    // FIFO: Trả nợ từ phiếu cũ nhất
                    List<Debt> unpaidDebts = new ArrayList<>();
                    for (Debt d : debts) {
                        if (d != null && d.getStatus() != null && d.getStatus().equals("unpaid")) {
                            unpaidDebts.add(d);
                        }
                    }
                    unpaidDebts.sort((a, b) -> Long.compare(a.getCreated_at(), b.getCreated_at()));
                    long remain = amount;
                    for (Debt d : unpaidDebts) {
                        if (remain <= 0) break;
                        long debtAmount = d.getAmount();
                        if (remain >= debtAmount) {
                            // Trả hết phiếu này
                            d.setStatus("paid");
                            remain -= debtAmount;
                            // Cập nhật Firestore
                            Map<String, Object> updates = new HashMap<>();
                            updates.put("status", "paid");
                            FirebaseFirestore.getInstance().collection("debts")
                                .document(d.getId())
                                .update(updates);
                        } else {
                            // Trả một phần phiếu này (nếu có field paidAmount thì cập nhật, nếu không thì bỏ qua)
                            remain = 0;
                        }
                    }
                    // Nếu trả hết số còn nợ, setStatus tất cả phiếu nợ là paid
                    if (amount >= getRemainDebtValue()) {
                        for (Debt d : unpaidDebts) {
                            Map<String, Object> updates = new HashMap<>();
                            updates.put("status", "paid");
                            FirebaseFirestore.getInstance().collection("debts")
                                .document(d.getId())
                                .update(updates);
                        }
                    }
                    // Tạo payment
                    Payment payment = new Payment();
                    payment.setCustomerId(customerId);
                    payment.setAmount(amount);
                    payment.setPaidDate(paidDateSeconds[0]);
                    payment.setNote(note);
                    payment.setDebtId(null);
                    firebaseHelper.addPayment(payment, () -> {
                        loadPayments();
                        loadDebts();
                        loadDebtAndPaymentForCustomer(customerId);
                        dialog.dismiss();
                        Toast.makeText(getContext(), "Đã thanh toán!", Toast.LENGTH_SHORT).show();
                    }, error -> {
                        Toast.makeText(getContext(), "Lỗi thanh toán: " + error, Toast.LENGTH_SHORT).show();
                    });
                });
                btnCancel.setOnClickListener(cancelV -> dialog.dismiss());
                dialog.show();
            });
        }
    }

    private long getRemainDebtValue() {
        try {
            String remainStr = etRemainDebt.getText().toString().replace(".", "").replace(",", "").replaceAll("[^\\d]", "");
            return Long.parseLong(remainStr);
        } catch (Exception e) {
            return 0;
        }
    }

    private long parseMoneyString(String s) {
        try {
            if (s == null) return 0;
            String clean = s.replace("VNĐ", "").replace("vnd", "").replace("VND", "").replace(".", "").replace(",", "").replaceAll("[^\\d]", "").trim();
            if (clean.isEmpty()) return 0;
            return Long.parseLong(clean);
        } catch (Exception e) {
            return 0;
        }
    }

    // ================== XUẤT EXCEL =====================
    private void exportCustomerToExcel() {
        if (isExporting) return;
        isExporting = true;
        if (btnExport != null) {
            btnExport.setEnabled(false);
            btnExport.setText("Đang xuất...");
            btnExport.setAlpha(0.6f);
        }
        final AlertDialog progressDialog = showProgressDialog();

        long uiTongNo = parseMoneyString(etDebt != null ? etDebt.getText().toString() : "");
        long uiDaThu = parseMoneyString(etPaidAmount != null ? etPaidAmount.getText().toString() : "");
        long uiConNo = parseMoneyString(etRemainDebt != null ? etRemainDebt.getText().toString() : "");

        new Thread(() -> {
            Workbook workbook = null;
            FileOutputStream fos = null;
            String savedPath = null;
            try {
                // Chuẩn bị header - mỗi phiếu nợ 1 dòng
                String[] headers = {"STT", "Tên khách hàng", "Địa chỉ", "Ghi chú phiếu nợ", "Ngày tạo TK", "Ngày cập nhật TK", "Điện thoại", "Số tiền (phiếu nợ)", "Trạng thái", "Ngày tạo phiếu nợ", "Ngày đến hạn"};
                com.example.customer_ledger_app.models.Customer customer = new com.example.customer_ledger_app.models.Customer();
                customer.setName(etCustomerName.getText().toString());
                customer.setAddress(etCustomerAddress.getText().toString());
                customer.setDescription(etCustomerDesc.getText().toString());
                customer.setCreated_at(parseDate(etCreatedAt.getText().toString()));
                customer.setUpdated_at(parseDate(etUpdatedAt.getText().toString()));
                customer.setPhone(etCustomerPhone.getText().toString());

                // Sử dụng giá trị từ UI để đảm bảo nhất quán với giao diện
                long tongNo = uiTongNo;
                long daThu = uiDaThu;
                long conNo = uiConNo; 

                // Tạo workbook và sheet
                workbook = new XSSFWorkbook();
                Sheet sheet = workbook.createSheet("KhachHang");

                // Header
                Row headerRow = sheet.createRow(0);
                for (int i = 0; i < headers.length; i++) {
                    headerRow.createCell(i).setCellValue(headers[i]);
                }

                // Nếu không có phiếu nợ, vẫn tạo 1 dòng trống (khách hàng)
                int rowNum = 1;
                if (debts.isEmpty()) {
                    Row row = sheet.createRow(rowNum++);
                    row.createCell(0).setCellValue(1);
                    row.createCell(1).setCellValue(customer.getName());
                    row.createCell(2).setCellValue(customer.getAddress());
                    row.createCell(3).setCellValue("");
                    row.createCell(4).setCellValue(etCreatedAt.getText().toString());
                    row.createCell(5).setCellValue(etUpdatedAt.getText().toString());
                    row.createCell(6).setCellValue(customer.getPhone());
                    row.createCell(7).setCellValue(formatMoney(0));
                    row.createCell(8).setCellValue("");
                    row.createCell(9).setCellValue("");
                    row.createCell(10).setCellValue("");
                } else {
                    for (int i = 0; i < debts.size(); i++) {
                        Debt d = debts.get(i);
                        Row row = sheet.createRow(rowNum++);
                        row.createCell(0).setCellValue(i + 1); // STT
                        row.createCell(1).setCellValue(customer.getName());
                        row.createCell(2).setCellValue(customer.getAddress());
                        row.createCell(3).setCellValue(d.getDescription() != null ? d.getDescription() : "");
                        row.createCell(4).setCellValue(etCreatedAt.getText().toString());
                        row.createCell(5).setCellValue(etUpdatedAt.getText().toString());
                        row.createCell(6).setCellValue(customer.getPhone());
                        row.createCell(7).setCellValue(formatMoney(d.getAmount()));
                        row.createCell(8).setCellValue(d.getStatus() != null ? d.getStatus() : "");
                        row.createCell(9).setCellValue(d.getCreated_at() > 0 ? formatDate(d.getCreated_at()) : "");
                        row.createCell(10).setCellValue(d.getDue_date() > 0 ? formatDate(d.getDue_date()) : "");
                    }
                }

                // Dòng tổng ở cuối
                Row summaryRow = sheet.createRow(rowNum++);
                summaryRow.createCell(2).setCellValue("TỔNG NỢ");
                summaryRow.createCell(5).setCellValue("ĐÃ THU");
                summaryRow.createCell(8).setCellValue("CÒN NỢ");

                Row valueRow = sheet.createRow(rowNum++);
                valueRow.createCell(2).setCellValue(formatMoney(tongNo));
                valueRow.createCell(5).setCellValue(formatMoney(daThu));
                valueRow.createCell(8).setCellValue(formatMoney(conNo));

                // Thêm sheet chứa toàn bộ phiếu thanh toán
                Sheet paymentsSheet = workbook.createSheet("ThanhToan");
                String[] payHeaders = {"STT", "Tên khách hàng", "Số tiền", "Ghi chú", "Ngày thanh toán", "Thuộc phiếu nợ"};
                Row payHeaderRow = paymentsSheet.createRow(0);
                for (int i = 0; i < payHeaders.length; i++) {
                    payHeaderRow.createCell(i).setCellValue(payHeaders[i]);
                }
                int payRowNum = 1;
                long totalPayments = 0;
                for (int i = 0; i < payments.size(); i++) {
                    Payment p = payments.get(i);
                    Row prow = paymentsSheet.createRow(payRowNum++);
                    prow.createCell(0).setCellValue(i + 1);
                    prow.createCell(1).setCellValue(customer.getName());
                    prow.createCell(2).setCellValue(formatMoney(p.getAmount()));
                    prow.createCell(3).setCellValue(p.getNote() != null ? p.getNote() : "");
                    prow.createCell(4).setCellValue(p.getPaidDate() > 0 ? formatDate(p.getPaidDate()) : "");
                    prow.createCell(5).setCellValue(p.getDebtId() != null ? p.getDebtId() : "");
                    totalPayments += p.getAmount();
                }
                Row paySummaryRow = paymentsSheet.createRow(payRowNum++);
                paySummaryRow.createCell(1).setCellValue("TỔNG ĐÃ THU");
                paySummaryRow.createCell(2).setCellValue(formatMoney(totalPayments));

                // Lưu file
                String fileName = "ThongTinKhachHang_" + customer.getName().replaceAll("\\s+", "_") + ".xlsx";
                File downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
                File file = new File(downloadsDir, fileName);
                fos = new FileOutputStream(file);
                workbook.write(fos);
                savedPath = file.getAbsolutePath();

                // Thông báo thành công trên UI thread
                final String finalPath = savedPath;
                requireActivity().runOnUiThread(() -> {
                    if (progressDialog != null && progressDialog.isShowing()) progressDialog.dismiss();
                    Toast.makeText(requireContext(), "Đã xuất file: " + finalPath, Toast.LENGTH_LONG).show();
                    // Restore export button state
                    if (btnExport != null) {
                        btnExport.setEnabled(true);
                        btnExport.setText("Export");
                        btnExport.setAlpha(1f);
                    }
                    isExporting = false;
                });
            } catch (Exception e) {
                final String msg = e.getMessage();
                requireActivity().runOnUiThread(() -> {
                    if (progressDialog != null && progressDialog.isShowing()) progressDialog.dismiss();
                    Toast.makeText(requireContext(), "Lỗi xuất Excel: " + msg, Toast.LENGTH_LONG).show();
                    // Restore export button state on error
                    if (btnExport != null) {
                        btnExport.setEnabled(true);
                        btnExport.setText("Export");
                        btnExport.setAlpha(1f);
                    }
                    isExporting = false;
                });
            } finally {
                try { if (fos != null) fos.close(); } catch (Exception ignored) {}
                try { if (workbook != null) workbook.close(); } catch (Exception ignored) {}
            }
        }).start();
    }

    private long parseDate(String dateStr) {
        try {
            SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy", getDefault());
            Date date = sdf.parse(dateStr);
            return date.getTime() / 1000;
        } catch (Exception e) {
            return 0;
        }
    }

    @SuppressLint("SetTextI18n")
    private AlertDialog showProgressDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(requireContext());
        builder.setCancelable(false);
        LinearLayout layout = new LinearLayout(requireContext());
        layout.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (16 * getResources().getDisplayMetrics().density);
        layout.setPadding(pad, pad, pad, pad);
        ProgressBar progressBar = new ProgressBar(requireContext());
        LinearLayout.LayoutParams pbParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        pbParams.gravity = android.view.Gravity.CENTER_HORIZONTAL;
        pbParams.bottomMargin = pad;
        progressBar.setLayoutParams(pbParams);
        TextView textView = new TextView(requireContext());
        textView.setText("Đang xuất file, vui lòng chờ...");
        textView.setTextSize(16);
        textView.setPadding(0, 0, 0, 0);
        textView.setGravity(Gravity.CENTER_HORIZONTAL);
        layout.addView(progressBar);
        layout.addView(textView);
        builder.setView(layout);
        AlertDialog dialog = builder.create();
        dialog.show();
        return dialog;
    }

    private String formatMoney(long amount) {
        return String.format(getDefault(), "% ,d", amount).replace(',', '.');
    }

    private void showFullImageDialog(String imageUrl) {
        if (imageUrl == null || imageUrl.isEmpty()) return;

        AlertDialog.Builder builder = new AlertDialog.Builder(
                requireContext(),
                android.R.style.Theme_Black_NoTitleBar_Fullscreen
        );

        View view = LayoutInflater.from(requireContext())
                .inflate(R.layout.dialog_full_image, null, false);

        ImageView imgFull = view.findViewById(R.id.imgFull);
        ProgressBar progressLoading = view.findViewById(R.id.progressLoading);
        ImageButton btnDownload = view.findViewById(R.id.btnDownload);

        btnDownload.setVisibility(View.GONE);

        builder.setView(view);
        AlertDialog dialog = builder.create();

        imgFull.setOnClickListener(v -> dialog.dismiss());

        dialog.show();

        DisplayMetrics dm = new DisplayMetrics();
        requireActivity().getWindowManager()
                .getDefaultDisplay()
                .getMetrics(dm);

        progressLoading.setVisibility(View.VISIBLE);

        final Bitmap[] loadedBitmap = new Bitmap[1];

        Glide.with(imgFull)
                .asBitmap()
                .load(imageUrl)
                .override(dm.widthPixels, dm.heightPixels)
                .into(new CustomTarget<Bitmap>() {
                    @Override
                    public void onResourceReady(
                            @NonNull Bitmap resource,
                            @Nullable Transition<? super Bitmap> transition
                    ) {
                        progressLoading.setVisibility(View.GONE);
                        imgFull.setImageBitmap(resource);
                        loadedBitmap[0] = resource;

                        btnDownload.setVisibility(View.VISIBLE);
                    }

                    @Override
                    public void onLoadCleared(@Nullable Drawable placeholder) {}
                });

        // ===== DOWNLOAD =====
        btnDownload.setOnClickListener(v -> {
            if (loadedBitmap[0] == null) return;

            try {
                String fileName = "IMG_" + System.currentTimeMillis() + ".jpg";

                ContentValues values = new ContentValues();
                values.put(MediaStore.Images.Media.DISPLAY_NAME, fileName);
                values.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
                values.put(MediaStore.Images.Media.RELATIVE_PATH,
                        Environment.DIRECTORY_PICTURES + "/YourApp");

                ContentResolver resolver = requireContext().getContentResolver();
                Uri uri = resolver.insert(
                        MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);

                if (uri == null) throw new Exception("Uri null");

                try (OutputStream out = resolver.openOutputStream(uri)) {
                    loadedBitmap[0].compress(Bitmap.CompressFormat.JPEG, 95, out);
                }

                Toast.makeText(getContext(),
                        "Đã lưu ảnh vào Thư viện", Toast.LENGTH_SHORT).show();

            } catch (Exception e) {
                Toast.makeText(getContext(),
                        "Lưu ảnh thất bại", Toast.LENGTH_SHORT).show();
            }
        });
    }

}