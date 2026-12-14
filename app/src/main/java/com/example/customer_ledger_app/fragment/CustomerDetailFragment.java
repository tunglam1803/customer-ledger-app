package com.example.customer_ledger_app.fragment;

import static java.util.Locale.getDefault;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.pdf.PdfDocument;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import androidx.core.content.FileProvider;

import android.text.Editable;
import android.text.TextWatcher;
import android.util.DisplayMetrics;
import android.util.Log;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.activity.result.ActivityResult;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.AppCompatButton;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.fragment.app.Fragment;

import com.example.customer_ledger_app.BuildConfig;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.bumptech.glide.request.target.CustomTarget;
import com.bumptech.glide.request.transition.Transition;
import com.example.customer_ledger_app.R;
import com.example.customer_ledger_app.ToastUtils;
import com.example.customer_ledger_app.adapters.DebtAdapter;
import com.example.customer_ledger_app.adapters.PaymentAdapter;
import com.example.customer_ledger_app.adapters.WarrantyAdapter;
import com.example.customer_ledger_app.helpers.ExportFileHelper;
import com.example.customer_ledger_app.helpers.FirebaseHelper;
import com.example.customer_ledger_app.helpers.PreferencesHelper;
import com.example.customer_ledger_app.models.Customer;
import com.example.customer_ledger_app.models.Debt;
import com.example.customer_ledger_app.models.Payment;
import com.example.customer_ledger_app.models.Warranty;
import com.google.android.material.tabs.TabLayout;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URLEncoder;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

public class CustomerDetailFragment extends Fragment {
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
            });
    private Uri cameraPhotoUri = null;

    private interface ActivityResultCallback {
        void onResult(ActivityResult result);
    }


    private EditText etCustomerName, etCustomerAddress, etCustomerDesc, etCreatedAt, etUpdatedAt, etCustomerPhone,
            etDescription, etCustomerPhone2;
    private EditText etDebt, etPaidAmount, etRemainDebt;
    private TextView tvDescription;
    private Button btnEditCustomer, btnExport, btnAddDebt, btnAddPayment;
    private AppCompatButton btnAddWarranty;
    private RecyclerView rvDebtHistory, rvPaymentHistory, rvWarrantyHistory;
    private DebtAdapter debtAdapter;
    private PaymentAdapter paymentAdapter;
    private WarrantyAdapter warrantyAdapter;
    private final List<Debt> debts = new ArrayList<>();
    private final List<Payment> payments = new ArrayList<>();
    private final List<Warranty> warranties = new ArrayList<>();
    private FirebaseHelper firebaseHelper;
    private String customerId, customerName;
    private TabLayout tabHistory;
    private boolean isExporting = false;

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_customer_detail, container, false);

        imgAvatar = view.findViewById(R.id.imgAvatar);
        btnEditCustomer = view.findViewById(R.id.btnEditCustomer);

        if (imgAvatar != null && btnEditCustomer != null) {
            imgAvatar.setOnClickListener(v -> {
                if (btnEditCustomer.getText().toString().equals(getString(R.string.save_customer_info))) {
                    openImagePicker(result -> {
                        if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null
                                && result.getData().getData() != null) {
                            Uri avatarUri = result.getData().getData();
                            imgAvatar.setImageURI(avatarUri);
                            ToastUtils.showShort(getContext(), getString(R.string.uploading_avatar));
                            uploadImageToSupabase(avatarUri, new OnImageUploadListener() {
                                @Override
                                public void onSuccess(String url) {
                                    requireActivity().runOnUiThread(() -> {
                                        imgAvatar.setImageURI(avatarUri);
                                        imgAvatar.setTag(url);
                                        ToastUtils.showShort(getContext(), getString(R.string.upload_avatar_success));
                                    });
                                }

                                @Override
                                public void onFailure(String error) {
                                    requireActivity().runOnUiThread(() -> {
                                        ToastUtils.showShort(getContext(), getString(R.string.upload_avatar_failed));
                                    });
                                }
                            }, true);
                        }
                    });
                } else {
                    Object tag = imgAvatar.getTag();
                    String url = null;
                    if (tag instanceof String)
                        url = (String) tag;
                    if (url == null || url.isEmpty()) {
                        return;
                    }
                    showFullImageDialog(url);
                }
            });
        }


        View containerView = requireActivity().findViewById(R.id.fragment_container);
        if (containerView != null)
            containerView.setVisibility(View.VISIBLE);

        etDebt = view.findViewById(R.id.etDebt);
        etPaidAmount = view.findViewById(R.id.etPaidAmount);
        etRemainDebt = view.findViewById(R.id.etRemainDebt);
        etCustomerName = view.findViewById(R.id.etCustomerName);
        etCustomerAddress = view.findViewById(R.id.etCustomerAddress);
        etCustomerDesc = view.findViewById(R.id.etCustomerDesc);
        etCreatedAt = view.findViewById(R.id.etCreatedAt);
        etUpdatedAt = view.findViewById(R.id.etUpdatedAt);
        etCustomerPhone = view.findViewById(R.id.etCustomerPhone);
        etCustomerPhone2 = view.findViewById(R.id.etCustomerPhone2);
        btnEditCustomer = view.findViewById(R.id.btnEditCustomer);
        btnAddPayment = view.findViewById(R.id.btnAddPayment);
        btnExport = view.findViewById(R.id.btnExport);
        btnAddDebt = view.findViewById(R.id.btnAddDebt);
        rvDebtHistory = view.findViewById(R.id.rvDebtHistory);
        rvPaymentHistory = view.findViewById(R.id.rvPaymentHistory);
        rvWarrantyHistory = view.findViewById(R.id.rvWarrantyHistory);
        tabHistory = view.findViewById(R.id.tabHistory);
        imgAvatar = view.findViewById(R.id.imgAvatar);
        btnAddWarranty = view.findViewById(R.id.btnAddWarranty);

        debtAdapter = new DebtAdapter(debts, this::showDebtOptionsDialog);
        rvDebtHistory.setLayoutManager(new LinearLayoutManager(getContext()));
        rvDebtHistory.setAdapter(debtAdapter);

        ItemTouchHelper.SimpleCallback swipeDebtCallback = new ItemTouchHelper.SimpleCallback(0, ItemTouchHelper.LEFT) {
            @Override
            public boolean onMove(@NonNull RecyclerView recyclerView, @NonNull RecyclerView.ViewHolder viewHolder,
                    @NonNull RecyclerView.ViewHolder target) {
                return false;
            }

            @Override
            public void onSwiped(@NonNull RecyclerView.ViewHolder viewHolder, int direction) {
                int position = viewHolder.getAdapterPosition();
                Debt debt = debts.get(position);
                debtAdapter.notifyItemChanged(position);
                confirmDeleteDebt(debt);
            }

            @Override
            public void onChildDraw(@NonNull Canvas c, @NonNull RecyclerView recyclerView,
                    @NonNull RecyclerView.ViewHolder viewHolder, float dX, float dY, int actionState,
                    boolean isCurrentlyActive) {
                if (actionState == ItemTouchHelper.ACTION_STATE_SWIPE && dX < 0) {
                    View itemView = viewHolder.itemView;
                    Paint paint = new Paint();
                    paint.setColor(Color.parseColor("#F44336"));
                    c.drawRect(itemView.getRight() + dX, itemView.getTop(), itemView.getRight(), itemView.getBottom(),
                            paint);
                    Paint textPaint = new Paint();
                    textPaint.setColor(Color.WHITE);
                    textPaint.setTextSize(40f);
                    textPaint.setAntiAlias(true);
                    textPaint.setTextAlign(Paint.Align.CENTER);
                    float textX = itemView.getRight() + dX / 2;
                    float textY = itemView.getTop() + (itemView.getHeight() + textPaint.getTextSize()) / 2 - 8;
                    c.drawText(getString(R.string.delete_j), textX, textY, textPaint);
                }
                super.onChildDraw(c, recyclerView, viewHolder, dX, dY, actionState, isCurrentlyActive);
            }
        };
        new ItemTouchHelper(swipeDebtCallback).attachToRecyclerView(rvDebtHistory);

        paymentAdapter = new PaymentAdapter(payments, null, null,
                (payment, customer) -> showPaymentDetailDialog(payment));
        rvPaymentHistory.setLayoutManager(new LinearLayoutManager(getContext()));
        rvPaymentHistory.setAdapter(paymentAdapter);
        rvPaymentHistory.setVisibility(View.GONE);

        ItemTouchHelper.SimpleCallback swipeCallback = new ItemTouchHelper.SimpleCallback(0, ItemTouchHelper.LEFT) {
            @Override
            public boolean onMove(@NonNull RecyclerView recyclerView, @NonNull RecyclerView.ViewHolder viewHolder,
                    @NonNull RecyclerView.ViewHolder target) {
                return false;
            }

            @Override
            public void onSwiped(@NonNull RecyclerView.ViewHolder viewHolder, int direction) {
                int position = viewHolder.getAdapterPosition();
                Payment payment = payments.get(position);
                paymentAdapter.notifyItemChanged(position);
                confirmDeletePayment(payment);
            }

            @Override
            public void onChildDraw(@NonNull Canvas c, @NonNull RecyclerView recyclerView,
                    @NonNull RecyclerView.ViewHolder viewHolder, float dX, float dY, int actionState,
                    boolean isCurrentlyActive) {
                if (actionState == ItemTouchHelper.ACTION_STATE_SWIPE && dX < 0) {
                    View itemView = viewHolder.itemView;
                    Paint paint = new Paint();
                    paint.setColor(Color.parseColor("#F44336"));
                    c.drawRect(itemView.getRight() + dX, itemView.getTop(), itemView.getRight(), itemView.getBottom(),
                            paint);

                    Paint textPaint = new Paint();
                    textPaint.setColor(Color.WHITE);
                    textPaint.setTextSize(40f);
                    textPaint.setAntiAlias(true);
                    textPaint.setTextAlign(Paint.Align.CENTER);
                    float textX = itemView.getRight() + dX / 2;
                    float textY = itemView.getTop() + (itemView.getHeight() + textPaint.getTextSize()) / 2 - 8;
                    c.drawText(getString(R.string.delete_j), textX, textY, textPaint);
                }
                super.onChildDraw(c, recyclerView, viewHolder, dX, dY, actionState, isCurrentlyActive);
            }
        };
        new ItemTouchHelper(swipeCallback).attachToRecyclerView(rvPaymentHistory);

        warrantyAdapter = new WarrantyAdapter(warranties, this::showWarrantyDetailDialog);
        rvWarrantyHistory.setLayoutManager(new LinearLayoutManager(getContext()));
        rvWarrantyHistory.setAdapter(warrantyAdapter);
        rvWarrantyHistory.setVisibility(View.GONE);

        // Swipe-to-delete for warranties
        ItemTouchHelper.SimpleCallback swipeWarrantyCallback = new ItemTouchHelper.SimpleCallback(0,
                ItemTouchHelper.LEFT) {
            @Override
            public boolean onMove(@NonNull RecyclerView recyclerView, @NonNull RecyclerView.ViewHolder viewHolder,
                    @NonNull RecyclerView.ViewHolder target) {
                return false;
            }

            @Override
            public void onSwiped(@NonNull RecyclerView.ViewHolder viewHolder, int direction) {
                int position = viewHolder.getAdapterPosition();
                Warranty warranty = warranties.get(position);
                warrantyAdapter.notifyItemChanged(position);
                new AlertDialog.Builder(getContext())
                        .setTitle(getString(R.string.delete_warranty_j))
                        .setMessage(getString(R.string.del_confirm_warranty))
                        .setPositiveButton(getString(R.string.delete), (dialog, which) -> {
                            firebaseHelper.deleteWarranty(warranty.getId(),
                                    () -> {
                                        ToastUtils.showShort(getContext(), getString(R.string.warranty_deleted));
                                        loadWarranties();
                                    },
                                    error -> ToastUtils.showShort(getContext(),
                                            getString(R.string.error_prefix_j) + error));
                        })
                        .setNegativeButton(getString(R.string.cancel), null)
                        .show();
            }

            @Override
            public void onChildDraw(@NonNull Canvas c, @NonNull RecyclerView recyclerView,
                    @NonNull RecyclerView.ViewHolder viewHolder, float dX, float dY, int actionState,
                    boolean isCurrentlyActive) {
                if (actionState == ItemTouchHelper.ACTION_STATE_SWIPE && dX < 0) {
                    View itemView = viewHolder.itemView;
                    Paint paint = new Paint();
                    paint.setColor(Color.parseColor("#F44336"));
                    c.drawRect(itemView.getRight() + dX, itemView.getTop(), itemView.getRight(), itemView.getBottom(),
                            paint);
                    Paint textPaint = new Paint();
                    textPaint.setColor(Color.WHITE);
                    textPaint.setTextSize(40f);
                    textPaint.setAntiAlias(true);
                    textPaint.setTextAlign(Paint.Align.CENTER);
                    float textX = itemView.getRight() + dX / 2;
                    float textY = itemView.getTop() + (itemView.getHeight() + textPaint.getTextSize()) / 2 - 8;
                    c.drawText(getString(R.string.delete_j), textX, textY, textPaint);
                }
                super.onChildDraw(c, recyclerView, viewHolder, dX, dY, actionState, isCurrentlyActive);
            }
        };
        new ItemTouchHelper(swipeWarrantyCallback).attachToRecyclerView(rvWarrantyHistory);

        tabHistory.addTab(tabHistory.newTab().setText(getString(R.string.debt_history)));
        tabHistory.addTab(tabHistory.newTab().setText(getString(R.string.payment_history)));
        tabHistory.addTab(tabHistory.newTab().setText(getString(R.string.warranty)));
        tabHistory.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                int pos = tab.getPosition();
                rvDebtHistory.setVisibility(pos == 0 ? View.VISIBLE : View.GONE);
                rvPaymentHistory.setVisibility(pos == 1 ? View.VISIBLE : View.GONE);
                rvWarrantyHistory.setVisibility(pos == 2 ? View.VISIBLE : View.GONE);
                if (btnAddWarranty != null) {
                    btnAddWarranty.setVisibility(pos == 2 ? View.VISIBLE : View.GONE);
                }
            }

            @Override
            public void onTabUnselected(TabLayout.Tab tab) {
            }

            @Override
            public void onTabReselected(TabLayout.Tab tab) {
            }
        });
        btnAddDebt.setOnClickListener(v -> showAddDebtDialog());

        if (getArguments() != null) {
            customerId = getArguments().getString("customerId");
            customerName = getArguments().getString("customerName");
        }

        PreferencesHelper preferencesHelper = new PreferencesHelper(requireContext());
        firebaseHelper = new FirebaseHelper(preferencesHelper.getUserId());

        loadCustomerData();
        loadDebts();
        loadPayments();
        loadWarranties();

        if (btnAddWarranty != null) {
            btnAddWarranty.setOnClickListener(v -> showAddWarrantyDialog());
        }

        btnEditCustomer.setOnClickListener(v -> {
            if (btnEditCustomer.getText().toString().equals(getString(R.string.edit_customer_info_j))) {
                if (etCustomerName != null)
                    etCustomerName.setEnabled(true);
                if (etCustomerAddress != null)
                    etCustomerAddress.setEnabled(true);
                if (etCustomerDesc != null)
                    etCustomerDesc.setEnabled(true);
                if (etCustomerPhone != null)
                    etCustomerPhone.setEnabled(true);
                if (etCustomerPhone2 != null)
                    etCustomerPhone2.setEnabled(true);
                if (etCreatedAt != null)
                    etCreatedAt.setEnabled(false);
                btnEditCustomer.setText(getString(R.string.save_customer_info));
            } else {
                String name = etCustomerName.getText().toString().trim();
                String address = etCustomerAddress.getText().toString().trim();
                String desc = etCustomerDesc.getText().toString().trim();
                String phone = etCustomerPhone.getText().toString().trim();
                String phone2 = etCustomerPhone2.getText().toString().trim();
                Map<String, Object> updates = new HashMap<>();
                updates.put("name", name);
                updates.put("address", address);
                updates.put("description", desc);
                updates.put("phone", phone);
                updates.put("phone2", phone2);
                updates.put("updated_at", System.currentTimeMillis() / 1000);
                Object avatarTag = imgAvatar.getTag();
                if (avatarTag instanceof String && !((String) avatarTag).isEmpty()) {
                    updates.put("avatar", avatarTag);
                }
                firebaseHelper.updateCustomer(customerId, updates,
                        () -> {
                            if (etCustomerName != null)
                                etCustomerName.setEnabled(false);
                            if (etCustomerAddress != null)
                                etCustomerAddress.setEnabled(false);
                            if (etCustomerDesc != null)
                                etCustomerDesc.setEnabled(false);
                            if (etCustomerPhone != null)
                                etCustomerPhone.setEnabled(false);
                            if (etCustomerPhone2 != null)
                                etCustomerPhone2.setEnabled(false);
                            if (etCreatedAt != null)
                                etCreatedAt.setEnabled(false);
                            btnEditCustomer.setText(getString(R.string.edit));
                            ToastUtils.showShort(requireContext(), getString(R.string.update_success));
                        },
                        error -> ToastUtils.showShort(requireContext(),
                                getString(R.string.update_error_prefix) + error));
            }
        });

        btnExport.setOnClickListener(v -> {
            String[] options = { "Excel", "PDF", getString(R.string.vietqr_transfer) };
            new AlertDialog.Builder(requireContext())
                    .setTitle(getString(R.string.choose_export_format))
                    .setItems(options, (dialog, which) -> {
                        if (which == 0) {
                            exportCustomerToExcel();
                        } else if (which == 1) {
                            exportCustomerToPdf();
                        } else {
                            showVietQRDialog();
                        }
                    })
                    .show();
        });
        btnAddPayment.setOnClickListener(v -> setBtnAddPayment());

        ImageButton btnBack = view.findViewById(R.id.btnBack);
        if (btnBack != null) {
            btnBack.setOnClickListener(v -> {
                android.view.View containerView2 = requireActivity().findViewById(R.id.fragment_container);
                if (containerView2 != null)
                    containerView2.setVisibility(android.view.View.GONE);
                requireActivity().onBackPressed();
            });
        }
        return view;
    }

    private void showVietQRDialog() {
        PreferencesHelper pref = new PreferencesHelper(requireContext());
        String bankId = pref.getBankId();
        String accountNo = pref.getAccountNo();
        String accountName = pref.getAccountName();

        if (bankId.isEmpty() || accountNo.isEmpty()) {
            ToastUtils.showLong(requireContext(), getString(R.string.please_config_bank));
            return;
        }

        String amountStr = etRemainDebt.getText().toString().replaceAll("[^\\d]", "");
        long amount = 0;
        try {
            amount = Long.parseLong(amountStr);
        } catch (Exception ignored) {
        }

        if (amount <= 0) {
            ToastUtils.showShort(requireContext(), getString(R.string.no_debt_to_pay));
            return;
        }

        try {
            String encodedName = URLEncoder.encode("Thanh toan no " + customerName,
                    "UTF-8");
            String encodedAccountName = URLEncoder.encode(accountName, "UTF-8");
            String qrUrl = "https://img.vietqr.io/image/" + bankId + "-" + accountNo + "-compact2.png" +
                    "?amount=" + amount +
                    "&addInfo=" + encodedName +
                    "&accountName=" + encodedAccountName;

            AlertDialog.Builder builder = new AlertDialog.Builder(requireContext());
            LayoutInflater inflater = requireActivity().getLayoutInflater();
            View dialogView = inflater.inflate(R.layout.dialog_vietqr, null);

            ImageView imgQR = dialogView.findViewById(R.id.imgVietQR);
            Button btnShareQR = dialogView.findViewById(R.id.btnShareQR);
            Button btnCloseQR = dialogView.findViewById(R.id.btnCloseQR);

            Glide.with(this).load(qrUrl).into(imgQR);

            builder.setView(dialogView);
            AlertDialog dialog = builder.create();
            if (dialog.getWindow() != null) {
                dialog.getWindow().setBackgroundDrawable(
                        new ColorDrawable(Color.TRANSPARENT));
            }

            btnCloseQR.setOnClickListener(v -> dialog.dismiss());
            btnShareQR.setOnClickListener(v -> {
                // Feature that shares the QR link or the image
                Intent shareIntent = new Intent(Intent.ACTION_SEND);
                shareIntent.setType("text/plain");
                shareIntent.putExtra(Intent.EXTRA_TEXT, "Mã QR thanh toán công nợ: \n" + qrUrl);
                startActivity(Intent.createChooser(shareIntent, "Chia sẻ QR qua..."));
            });

            dialog.show();

        } catch (Exception e) {
            ToastUtils.showShort(requireContext(), "Lỗi tạo QR: " + e.getMessage());
        }
    }

    private void showPaymentDetailDialog(Payment payment) {
        AlertDialog.Builder builder = new AlertDialog.Builder(requireContext());
        LayoutInflater inflater = requireActivity().getLayoutInflater();
        View view = inflater.inflate(R.layout.fragment_payment_detail, null);
        EditText etPaymentAmount = view.findViewById(R.id.etPaymentAmount);
        EditText etPaymentDate = view.findViewById(R.id.etPaymentDate);
        EditText etPaymentNote = view.findViewById(R.id.etPaymentNote);

        etPaymentAmount.setText(String.format(java.util.Locale.getDefault(), "%,d", payment.getAmount()));
        etPaymentDate.setText(formatDate(payment.getPaidDate()));
        etPaymentNote.setText(payment.getNote() != null ? payment.getNote() : "");

        etPaymentAmount.setEnabled(false);
        etPaymentDate.setEnabled(false);
        etPaymentNote.setEnabled(false);

        builder.setView(view);
        AlertDialog dialog = builder.create();
        view.findViewById(R.id.btnCancel).setOnClickListener(v -> dialog.dismiss());

        View btnDelete = view.findViewById(R.id.btnDeletePayment);
        if (btnDelete != null) {
            btnDelete.setOnClickListener(v -> {
                dialog.dismiss();
                confirmDeletePayment(payment);
            });
        }

        dialog.show();
    }

    private void confirmDeletePayment(Payment payment) {
        new AlertDialog.Builder(requireContext())
                .setTitle(getString(R.string.delete_payment_title))
                .setMessage(getString(R.string.confirm_delete_payment))
                .setPositiveButton(getString(R.string.delete_j), (d, w) -> {
                    if (payment.getId() != null) {
                        firebaseHelper.deletePayment(payment.getId(),
                                () -> {
                                    ToastUtils.showShort(getContext(), getString(R.string.payment_deleted));
                                    loadPayments();
                                    loadDebts();
                                    loadDebtAndPaymentForCustomer(customerId);
                                },
                                error -> ToastUtils.showShort(getContext(),
                                        getString(R.string.delete_payment_error) + error));
                    }
                })
                .setNegativeButton(getString(R.string.cancel_action_j), null)
                .show();
    }

    private void loadPayments() {
        payments.clear();
        firebaseHelper.getAllPayments(paymentsSnapshot -> {
            if (paymentsSnapshot != null) {
                for (DocumentSnapshot doc : paymentsSnapshot) {
                    Payment payment = doc.toObject(Payment.class);
                    if (payment != null && customerId.equals(payment.getCustomerId())) {
                        payment.setId(doc.getId());
                        payments.add(payment);
                    }
                }
                payments.sort((p1, p2) -> Long.compare(p2.getPaidDate(), p1.getPaidDate()));
            }
            if (paymentAdapter != null)
                paymentAdapter.updateData(new ArrayList<>(payments));
        }, error -> {
            if (paymentAdapter != null)
                paymentAdapter.updateData(new ArrayList<>(payments));
        });
    }

    private void showAddDebtDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(getContext());
        builder.setTitle(getString(R.string.add_new_debt));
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
        if (addDebtImgPreview != null)
            addDebtImgPreview.setVisibility(View.GONE);
        if (addDebtBtnUpload != null)
            addDebtBtnUpload.setEnabled(false);

        activityResultCallback = result -> {
            if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null
                    && result.getData().getData() != null) {
                selectedImageUri = result.getData().getData();
                if (addDebtImgPreview != null) {
                    addDebtImgPreview.setVisibility(View.VISIBLE);
                    addDebtImgPreview.setImageURI(selectedImageUri);
                }
                if (addDebtBtnUpload != null) {
                    addDebtBtnUpload.setEnabled(false);
                    addDebtBtnUpload.setText(getString(R.string.uploading));
                }
                uploadImageToSupabase(selectedImageUri, new OnImageUploadListener() {
                    @Override
                    public void onSuccess(String url) {
                        requireActivity().runOnUiThread(() -> {
                            uploadedImageUrl = url;
                            if (addDebtBtnUpload != null) {
                                addDebtBtnUpload.setEnabled(false);
                                addDebtBtnUpload.setText(getString(R.string.uploaded));
                            }
                            ToastUtils.showShort(getContext(), getString(R.string.upload_image_success));
                        });
                    }

                    @Override
                    public void onFailure(String error) {
                        requireActivity().runOnUiThread(() -> {
                            if (addDebtBtnUpload != null) {
                                addDebtBtnUpload.setEnabled(true);
                                addDebtBtnUpload.setText(R.string.upload);
                            }
                            ToastUtils.showShort(getContext(), getString(R.string.upload_image_failed));
                        });
                    }
                }, true);
            }
        };

        if (addDebtBtnPickImage != null) {
            addDebtBtnPickImage.setOnClickListener(v -> {
                openImagePicker(activityResultCallback);
            });
        }


        Calendar calendar = Calendar.getInstance();
        long defaultDateSeconds = calendar.getTimeInMillis() / 1000L;

        SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
        etCreatedDate.setText(sdf.format(calendar.getTime()));
        final long[] createdDateSeconds = { defaultDateSeconds };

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
        final long[] dueDateSeconds = { defaultDateSeconds };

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

        etAmount.addTextChangedListener(new TextWatcher() {
            private String current = "";

            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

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
        builder.setView(dialogView);
        builder.setPositiveButton(getString(R.string.add_action_j), (dialog, which) -> {
            long amount = 0;
            try {
                String amountStr = etAmount.getText().toString().replace(".", "").replace(",", "").replaceAll("[^\\d]",
                        "");
                amount = Long.parseLong(amountStr);
            } catch (Exception ignored) {
            }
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
            firebaseHelper.addDebt(debt, this::loadDebts,
                    err -> ToastUtils.showShort(getContext(), getString(R.string.add_debt_error_prefix) + err));
        });
        builder.setNegativeButton(getString(R.string.cancel), null);
        builder.show();
    }

    private void uploadImageToSupabase(Uri uri, OnImageUploadListener listener, Boolean isDebt) {
        String SUPABASE_URL = BuildConfig.SUPABASE_URL;
        String SUPABASE_ANON_KEY = BuildConfig.SUPABASE_ANON_KEY;
        String BUCKET = "uploads";
        String fileName;
        if (isDebt) {
            fileName = "debt_" + (System.currentTimeMillis() / 1000) + ".jpg";
        } else {
            fileName = "warranty_" + (System.currentTimeMillis() / 1000) + ".jpg";
        }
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
                public void onFailure(@NonNull okhttp3.Call call, IOException e) {
                    Log.e("SupabaseUpload", "Upload failed: " + e.getMessage(), e);
                    listener.onFailure(e.getMessage());
                }

                @Override
                public void onResponse(@NonNull okhttp3.Call call, @NonNull okhttp3.Response response)
                        throws IOException {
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
                AlertDialog.Builder payBuilder = new AlertDialog.Builder(getContext());
                LayoutInflater payInflater = LayoutInflater.from(getContext());
                View payView = payInflater.inflate(R.layout.dialog_payment, null);
                EditText etPaymentAmount = payView.findViewById(R.id.etPaymentAmount);
                EditText etPaymentDate = payView.findViewById(R.id.etPaymentDate);
                EditText etPaymentNote = payView.findViewById(R.id.etPaymentNote);
                AppCompatButton btnSavePayment = payView.findViewById(R.id.btnSave);
                AppCompatButton btnCancelPayment = payView.findViewById(R.id.btnCancel);

                Calendar cal = Calendar.getInstance();
                SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
                etPaymentDate.setText(sdf.format(cal.getTime()));
                final long[] paidDateSeconds = { cal.getTimeInMillis() / 1000L };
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
                addMoneyFormatting(etPaymentAmount);

                payBuilder.setView(payView);
                AlertDialog payDialog = payBuilder.create();

                btnSavePayment.setOnClickListener(saveV -> {
                    String amountStr = etPaymentAmount.getText().toString().replace(".", "").replace(",", "")
                            .replaceAll("[^\\d]", "");
                    if (amountStr.isEmpty()) {
                        etPaymentAmount.setError(getString(R.string.please_enter_amount));
                        return;
                    }
                    long amount = 0;
                    try {
                        amount = Long.parseLong(amountStr);
                    } catch (Exception ignored) {
                    }
                    if (amount <= 0) {
                        etPaymentAmount.setError(getString(R.string.amount_must_be_positive));
                        return;
                    }
                    String note = etPaymentNote.getText().toString();
                    Payment payment = new Payment();
                    payment.setCustomerId(debt.getCustomer_id());
                    payment.setAmount(amount);
                    payment.setPaidDate(paidDateSeconds[0]);
                    payment.setNote(note);
                    payment.setDebtId(debt.getId());
                    firebaseHelper.addPayment(payment, () -> {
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
                                    ToastUtils.showShort(getContext(), getString(R.string.payment_recorded));
                                    loadPayments();
                                    loadDebtAndPaymentForCustomer(debt.getCustomer_id());
                                    payDialog.dismiss();
                                })
                                .addOnFailureListener(e -> {
                                    ToastUtils.showShort(getContext(),
                                            getString(R.string.check_payment_error_prefix) + e.getMessage());
                                });
                    }, error -> {
                        ToastUtils.showShort(getContext(), getString(R.string.error_prefix_j) + error);
                    });
                });
                btnCancelPayment.setOnClickListener(cancelV -> payDialog.dismiss());
                payDialog.show();
            });
        }

        etDescription.setText(debt.getDescription() != null ? debt.getDescription() : "");
        etAmount.setText(String.format(getDefault(), "%,d", debt.getAmount()).replace(',', '.'));
        if (debt.getCreated_at() > 0) {
            SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
            etCreatedDate.setText(sdf.format(new Date(debt.getCreated_at() * 1000L)));
        } else {
            etCreatedDate.setText("");
        }
        if (debt.getDue_date() > 0) {
            SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
            etDueDate.setText(sdf.format(new Date(debt.getDue_date() * 1000L)));
        } else {
            etDueDate.setText("");
        }

        if (imgPreview != null) {
            if (debt.getImageUrl() != null && !debt.getImageUrl().isEmpty()) {
                imgPreview.setVisibility(View.VISIBLE);
                try {
                    Glide.with(requireContext()).load(debt.getImageUrl()).into(imgPreview);
                } catch (Exception ignored) {
                }
                imgPreview.setOnClickListener(v -> showFullImageDialog(debt.getImageUrl()));
            } else {
                imgPreview.setVisibility(View.GONE);
            }
        }
        if (btnPickImage != null)
            btnPickImage.setEnabled(false);
        if (btnUpload != null)
            btnUpload.setEnabled(false);

        etDescription.setEnabled(false);
        etAmount.setEnabled(false);
        etDueDate.setEnabled(false);
        etCreatedDate.setEnabled(false);

        if (debt.getStatus() != null && debt.getStatus().equals("paid")) {
            btnSave.setEnabled(false);
            btnPay.setEnabled(false);
            btnPay.setBackgroundColor(Color.parseColor("#B8B8B8"));
            btnSave.setText(getString(R.string.paid_status));
        } else {
            btnSave.setText(getString(R.string.edit));
        }

        etDueDate.setOnClickListener(v -> {
            if (etDueDate.isEnabled()) {
                Calendar calendar = Calendar.getInstance();
                if (debt.getDue_date() > 0)
                    calendar.setTimeInMillis(debt.getDue_date() * 1000L);
                new DatePickerDialog(requireContext(), (view, year, month, dayOfMonth) -> {
                    calendar.set(year, month, dayOfMonth, 0, 0, 0);
                    calendar.set(Calendar.MILLISECOND, 0);
                    long millis = calendar.getTimeInMillis();
                    etDueDate.setText(
                            new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(new Date(millis)));
                }, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH))
                        .show();
            }
        });

        etCreatedDate.setOnClickListener(v -> {
            if (etCreatedDate.isEnabled()) {
                Calendar calendar = Calendar.getInstance();
                if (debt.getDue_date() > 0)
                    calendar.setTimeInMillis(debt.getDue_date() * 1000L);
                new DatePickerDialog(requireContext(), (view, year, month, dayOfMonth) -> {
                    calendar.set(year, month, dayOfMonth, 0, 0, 0);
                    calendar.set(Calendar.MILLISECOND, 0);
                    long millis = calendar.getTimeInMillis();
                    etCreatedDate.setText(
                            new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(new Date(millis)));
                }, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH))
                        .show();
            }
        });

        final String[] newImageUrl = { null };
        final Uri[] newSelectedImageUri = { null };
        if (btnPickImage != null) {
            btnPickImage.setOnClickListener(v -> {
                openImagePicker(activityResultCallback);
            });
        }

        if (btnUpload != null) {
            btnUpload.setOnClickListener(v -> {
                if (newSelectedImageUri[0] == null) {
                    ToastUtils.showShort(getContext(), getString(R.string.no_image_selected));
                    return;
                }
                btnUpload.setEnabled(false);
                btnUpload.setText(getString(R.string.uploading));
                uploadImageToSupabase(newSelectedImageUri[0], new OnImageUploadListener() {
                    @Override
                    public void onSuccess(String url) {
                        requireActivity().runOnUiThread(() -> {
                            newImageUrl[0] = url;
                            ToastUtils.showShort(getContext(), getString(R.string.upload_success_j));
                            btnUpload.setText(getString(R.string.uploaded));
                            btnUpload.setEnabled(true);
                            if (imgPreview != null) {
                                imgPreview.setVisibility(View.VISIBLE);
                                try {
                                    Glide.with(requireContext()).load(url).into(imgPreview);
                                } catch (Exception e) {
                                }
                            }
                        });
                    }

                    @Override
                    public void onFailure(String error) {
                        requireActivity().runOnUiThread(() -> {
                            ToastUtils.showShort(getContext(), getString(R.string.upload_failed_j));
                            btnUpload.setEnabled(true);
                            btnUpload.setText(R.string.upload);
                        });
                    }
                }, true);
            });
        }

        activityResultCallback = result -> {
            if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null
                    && result.getData().getData() != null) {
                newSelectedImageUri[0] = result.getData().getData();
                if (imgPreview != null) {
                    imgPreview.setVisibility(View.VISIBLE);
                    imgPreview.setImageURI(newSelectedImageUri[0]);
                    imgPreview.setOnClickListener(v -> showFullImageDialog(
                            newSelectedImageUri[0] != null ? newSelectedImageUri[0].toString() : null));
                }
                if (btnUpload != null)
                    btnUpload.setEnabled(true);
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
                btnSave.setText(getString(R.string.save));
                if (btnPickImage != null)
                    btnPickImage.setEnabled(true);
                if (btnUpload != null)
                    btnUpload.setEnabled(false);
            } else {
                String desc = etDescription.getText().toString();
                long amount = 0;
                try {
                    String amountStr = etAmount.getText().toString().replace(".", "").replace(",", "")
                            .replaceAll("[^\\d]", "");
                    amount = Long.parseLong(amountStr);
                } catch (Exception ignored) {
                }
                long dueDate = 0;
                try {
                    String dueDateStr = etDueDate.getText().toString();
                    if (!dueDateStr.isEmpty()) {
                        Date date = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).parse(dueDateStr);
                        dueDate = date.getTime() / 1000L;
                    }
                } catch (Exception ignored) {
                }
                long createdDate = 0;
                try {
                    String createdDateStr = etCreatedDate.getText().toString();
                    if (!createdDateStr.isEmpty()) {
                        Date date = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
                                .parse(createdDateStr);
                        createdDate = date.getTime() / 1000L;
                    }
                } catch (Exception ignored) {
                }
                Map<String, Object> updates = new HashMap<>();
                updates.put("amount", amount);
                updates.put("description", desc);
                updates.put("due_date", dueDate);
                updates.put("created_at", createdDate);
                updates.put("updated_at", System.currentTimeMillis() / 1000);
                if (newImageUrl[0] != null) {
                    updates.put("imageUrl", newImageUrl[0]);
                }
                FirebaseFirestore.getInstance().collection("debts")
                        .document(debt.getId())
                        .update(updates)
                        .addOnSuccessListener(aVoid -> {
                            loadDebts();
                            ToastUtils.showShort(getContext(), getString(R.string.debt_receipt_saved));
                            dialog.dismiss();
                        })
                        .addOnFailureListener(
                                e -> ToastUtils.showShort(getContext(),
                                        getString(R.string.update_error_prefix) + e.getMessage()));
            }
        });
    }

    // private void showEditDebtDialog(Debt debt) {
    // AlertDialog.Builder builder = new AlertDialog.Builder(getContext());
    // builder.setTitle(getString(R.string.edit_debt_receipt));
    // LayoutInflater inflater = LayoutInflater.from(getContext());
    // View dialogView = inflater.inflate(R.layout.dialog_debt, null);
    // final EditText etAmount = dialogView.findViewById(R.id.etAmount);
    // final EditText etDesc = dialogView.findViewById(R.id.etDesc);
    // final EditText etDueDate = dialogView.findViewById(R.id.etDueDate);
    // // Format số tiền khi nhập: 1.000.000
    // etAmount.addTextChangedListener(new TextWatcher() {
    // private String current = "";
    // @Override
    // public void beforeTextChanged(CharSequence s, int start, int count, int
    // after) {}
    // @Override
    // public void onTextChanged(CharSequence s, int start, int before, int count)
    // {}
    // @Override
    // public void afterTextChanged(Editable s) {
    // if (!s.toString().equals(current)) {
    // etAmount.removeTextChangedListener(this);
    // String cleanString = s.toString().replaceAll("[.,]", "").replaceAll("[^\\d]",
    // "");
    // if (!cleanString.isEmpty()) {
    // long parsed = Long.parseLong(cleanString);
    // String formatted = String.format(getDefault(), "%,d", parsed).replace(',',
    // '.');
    // current = formatted;
    // etAmount.setText(formatted);
    // etAmount.setSelection(formatted.length());
    // } else {
    // current = "";
    // etAmount.setText("");
    // }
    // etAmount.addTextChangedListener(this);
    // }
    // }
    // });
    // etAmount.setText(String.format(getDefault(), "%,d",
    // debt.getAmount()).replace(',', '.'));
    // etDesc.setText(debt.getDescription());
    // final long[] dueDateSeconds = {debt.getDue_date()};
    // if (debt.getDue_date() > 0) {
    // SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy",
    // java.util.Locale.getDefault());
    // etDueDate.setText(sdf.format(new Date(debt.getDue_date() * 1000L)));
    // }
    // etDueDate.setOnClickListener(v -> {
    // Calendar calendar = Calendar.getInstance();
    // if (dueDateSeconds[0] > 0) calendar.setTimeInMillis(dueDateSeconds[0] *
    // 1000L);
    // new android.app.DatePickerDialog(getContext(), (view, year, month,
    // dayOfMonth) -> {
    // calendar.set(year, month, dayOfMonth, 0, 0, 0);
    // calendar.set(Calendar.MILLISECOND, 0);
    // long millis = calendar.getTimeInMillis();
    // dueDateSeconds[0] = millis / 1000L;
    // SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy",
    // java.util.Locale.getDefault());
    // etDueDate.setText(sdf.format(calendar.getTime()));
    // }, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH),
    // calendar.get(Calendar.DAY_OF_MONTH)).show();
    // });
    // builder.setView(dialogView);
    // builder.setPositiveButton(getString(R.string.save), (dialog, which) -> {
    // long amount = 0;
    // try {
    // String amountStr = etAmount.getText().toString().replace(".",
    // "").replace(",", "").replaceAll("[^\\d]", "");
    // amount = Long.parseLong(amountStr);
    // } catch (Exception ignored) {}
    // String desc = etDesc.getText().toString();
    // long dueDate = dueDateSeconds[0];
    // Map<String, Object> updates = new HashMap<>();
    // updates.put("amount", amount);
    // updates.put("description", desc);
    // updates.put("due_date", dueDate);
    // updates.put("updated_at", System.currentTimeMillis()/1000);
    // FirebaseFirestore.getInstance().collection("debts")
    // .document(debt.getId())
    // .update(updates)
    // .addOnSuccessListener(aVoid -> loadDebts())
    // .addOnFailureListener(e -> ToastUtils.showShort(getContext(), "Lỗi cập nhật:
    // " + e.getMessage()));
    // });
    // builder.setNegativeButton(getString(R.string.cancel), null);
    // builder.show();
    // }

    private void confirmDeleteDebt(Debt debt) {
        new AlertDialog.Builder(getContext())
                .setTitle(getString(R.string.delete_debt_receipt))
                .setMessage(getString(R.string.confirm_delete_receipt))
                .setPositiveButton(getString(R.string.delete), (dialog, which) -> {
                    FirebaseFirestore.getInstance().collection("debts")
                            .document(debt.getId())
                            .delete()
                            .addOnSuccessListener(aVoid -> {
                                loadDebts();
                                ToastUtils.showShort(
                                        requireContext(),
                                        getString(R.string.debt_receipt_deleted));
                            })
                            .addOnFailureListener(e -> ToastUtils.showShort(
                                    requireContext(),
                                    getString(R.string.delete_error_prefix) + e.getMessage()));
                })
                .setNegativeButton(getString(R.string.cancel), null)
                .show();
    }

    private void loadCustomerData() {
        firebaseHelper.getCustomers(querySnapshot -> {
            if (querySnapshot != null && !querySnapshot.isEmpty()) {
                for (DocumentSnapshot doc : querySnapshot) {
                    if (doc.getId().equals(customerId)) {
                        Customer customer = doc.toObject(Customer.class);
                        if (customer != null) {
                            etCustomerName.setText(customer.getName());
                            etCustomerPhone.setText(customer.getPhone());
                            etCustomerPhone2.setText(customer.getPhone2());
                            etCustomerAddress
                                    .setText(customer.getAddress() != null ? customer.getAddress()
                                            : getString(R.string.no_address));
                            etCustomerDesc.setText(
                                    customer.getDescription() != null ? customer.getDescription()
                                            : getString(R.string.no_note));
                            etCreatedAt.setText(formatDate(customer.getCreated_at()));
                            etUpdatedAt.setText(formatDate(customer.getUpdated_at()));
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
            ToastUtils.showShort(requireContext(), getString(R.string.error_prefix_j) + error);
        });
    }

    private void loadDebtAndPaymentForCustomer(String customerId) {
        final long[] totalDebt = { 0 };
        final long[] totalPaid = { 0 };
        final boolean[] debtsLoaded = { false };
        final boolean[] paymentsLoaded = { false };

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
            if (paymentsLoaded[0]) {
                updateDebtUI(totalDebt[0], totalPaid[0]);
            }
        }, error -> {
            debtsLoaded[0] = true;
            if (paymentsLoaded[0]) {
                updateDebtUI(totalDebt[0], totalPaid[0]);
            }
        });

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

    private void updateDebtUI(long totalDebt, long totalPaid) {
        long remain = totalDebt - totalPaid;
        etDebt.setText(String.format(Locale.getDefault(), getString(R.string.currency_format), totalDebt));
        etPaidAmount
                .setText(String.format(Locale.getDefault(), getString(R.string.currency_format), totalPaid));
        etRemainDebt.setText(String.format(Locale.getDefault(), getString(R.string.currency_format), remain));
    }

    private String formatDate(Long timestamp) {
        if (timestamp == null)
            return "";
        SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
        Date date = new Date(timestamp * 1000L);
        return sdf.format(date);
    }

    private void loadDebts() {
        firebaseHelper.getDebts(customerId,
                querySnapshot -> {
                    debts.clear();
                    if (querySnapshot != null) {
                        querySnapshot.forEach(doc -> {
                            Debt debt = doc.toObject(Debt.class);
                            debt.setId(doc.getId());
                            debts.add(debt);
                        });
                        debts.sort((d1, d2) -> Long.compare(d2.getCreated_at(), d1.getCreated_at()));
                    }
                    if (debtAdapter != null) {
                        debtAdapter.updateData(new ArrayList<>(debts));
                    }
                    updateStats();
                },
                error -> {
                    ToastUtils.showShort(requireContext(), getString(R.string.error_prefix_j) + error);
                });
    }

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

        etDebt.setText(
                String.format(Locale.getDefault(), getString(R.string.currency_format), totalDebt + paid));
        etPaidAmount.setText(String.format(Locale.getDefault(), getString(R.string.currency_format), paid));
        etRemainDebt
                .setText(String.format(Locale.getDefault(), getString(R.string.currency_format), totalDebt));
    }

    private void setBtnAddPayment() {
        if (btnAddPayment != null) {
            btnAddPayment.setOnClickListener(v -> {
                long remainDebt = 0;
                try {
                    String remainStr = etRemainDebt.getText().toString()
                            .replace(getString(R.string.currency_symbol), "").replace(".", "")
                            .replace(",", "").replaceAll("[^\\d]", "").trim();
                    if (!remainStr.isEmpty())
                        remainDebt = Long.parseLong(remainStr);
                } catch (Exception ignored) {
                }
                if (remainDebt <= 0) {
                    ToastUtils.showShort(getContext(), getString(R.string.no_debt_to_pay));
                    return;
                }
                AlertDialog.Builder builder = new AlertDialog.Builder(getContext());
                builder.setTitle(getString(R.string.pay_debt));
                LayoutInflater inflater = LayoutInflater.from(getContext());
                View dialogView = inflater.inflate(R.layout.dialog_payment, null);
                EditText etPaymentAmount = dialogView.findViewById(R.id.etPaymentAmount);
                EditText etPaymentDate = dialogView.findViewById(R.id.etPaymentDate);
                EditText etPaymentNote = dialogView.findViewById(R.id.etPaymentNote);
                AppCompatButton btnSave = dialogView.findViewById(R.id.btnSave);
                AppCompatButton btnCancel = dialogView.findViewById(R.id.btnCancel);
                etPaymentAmount
                        .setText(String.format(Locale.getDefault(), "% ,d", remainDebt).replace(',', '.'));
                addMoneyFormatting(etPaymentAmount);
                Calendar cal = Calendar.getInstance();
                SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
                etPaymentDate.setText(sdf.format(cal.getTime()));
                final long[] paidDateSeconds = { cal.getTimeInMillis() / 1000L };
                etPaymentDate.setOnClickListener(dateV -> {
                    Calendar c = Calendar.getInstance();
                    new DatePickerDialog(requireContext(), (view, year, month, dayOfMonth) -> {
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
                    String amountStr = etPaymentAmount.getText().toString().replace(".", "").replace(",", "")
                            .replaceAll("[^\\d]", "");
                    if (amountStr.isEmpty()) {
                        ToastUtils.showShort(getContext(), getString(R.string.please_enter_amount_excl));
                        return;
                    }
                    long amount = 0;
                    try {
                        amount = Long.parseLong(amountStr);
                    } catch (Exception ignored) {
                    }
                    if (amount <= 0) {
                        ToastUtils.showShort(getContext(), getString(R.string.amount_must_be_positive_excl));
                        return;
                    }
                    String note = etPaymentNote.getText().toString();
                    List<Debt> unpaidDebts = new ArrayList<>();
                    for (Debt d : debts) {
                        if (d != null && d.getStatus() != null && d.getStatus().equals("unpaid")) {
                            unpaidDebts.add(d);
                        }
                    }
                    unpaidDebts.sort(Comparator.comparingLong(Debt::getCreated_at));
                    long remain = amount;
                    for (Debt d : unpaidDebts) {
                        if (remain <= 0)
                            break;
                        long debtAmount = d.getAmount();
                        if (remain >= debtAmount) {
                            d.setStatus("paid");
                            remain -= debtAmount;
                            Map<String, Object> updates = new HashMap<>();
                            updates.put("status", "paid");
                            FirebaseFirestore.getInstance().collection("debts")
                                    .document(d.getId())
                                    .update(updates);
                        } else {
                            remain = 0;
                        }
                    }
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
                        ToastUtils.showShort(getContext(), getString(R.string.paid_status_excl));
                    }, error -> {
                        ToastUtils.showShort(getContext(), getString(R.string.payment_error_prefix) + error);
                    });
                });
                btnCancel.setOnClickListener(cancelV -> dialog.dismiss());
                dialog.show();
            });
        }
    }

    private long getRemainDebtValue() {
        try {
            String remainStr = etRemainDebt.getText().toString().replace(".", "").replace(",", "").replaceAll("[^\\d]",
                    "");
            return Long.parseLong(remainStr);
        } catch (Exception e) {
            return 0;
        }
    }

    private long parseMoneyString(String s) {
        try {
            if (s == null)
                return 0;
            String clean = s.replace(getString(R.string.currency_symbol), "").replace("vnd", "").replace("VND", "")
                    .replace(".", "").replace(",", "")
                    .replaceAll("[^\\d]", "").trim();
            if (clean.isEmpty())
                return 0;
            return Long.parseLong(clean);
        } catch (Exception e) {
            return 0;
        }
    }

    private void exportCustomerToExcel() {
        if (isExporting)
            return;
        isExporting = true;
        if (btnExport != null) {
            btnExport.setEnabled(false);
            btnExport.setText(getString(R.string.exporting));
            btnExport.setAlpha(0.6f);
        }
        final AlertDialog progressDialog = showProgressDialog();

        long uiTongNo = parseMoneyString(etDebt != null ? etDebt.getText().toString() : "");
        long uiDaThu = parseMoneyString(etPaidAmount != null ? etPaidAmount.getText().toString() : "");
        long uiConNo = parseMoneyString(etRemainDebt != null ? etRemainDebt.getText().toString() : "");
        final android.content.Context appContext = requireContext().getApplicationContext();

        new Thread(() -> {
            Workbook workbook = null;
            FileOutputStream fos = null;
            try {
                String[] headers = { "STT", getString(R.string.customer_name_j), getString(R.string.address_j),
                        getString(R.string.debt_receipt_note), getString(R.string.account_created_date),
                        getString(R.string.account_updated_date), getString(R.string.phone_j),
                        getString(R.string.receipt_amount), getString(R.string.status_label),
                        getString(R.string.receipt_created_date),
                        getString(R.string.due_date_j) };
                Customer customer = new Customer();
                customer.setName(etCustomerName.getText().toString());
                customer.setAddress(etCustomerAddress.getText().toString());
                customer.setDescription(etCustomerDesc.getText().toString());
                customer.setCreated_at(parseDate(etCreatedAt.getText().toString()));
                customer.setUpdated_at(parseDate(etUpdatedAt.getText().toString()));
                customer.setPhone(etCustomerPhone.getText().toString());

                long tongNo = uiTongNo;
                long daThu = uiDaThu;
                long conNo = uiConNo;

                workbook = new XSSFWorkbook();
                Sheet sheet = workbook.createSheet("KhachHang");

                Row headerRow = sheet.createRow(0);
                for (int i = 0; i < headers.length; i++) {
                    headerRow.createCell(i).setCellValue(headers[i]);
                }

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
                        row.createCell(0).setCellValue(i + 1);
                        row.createCell(1).setCellValue(customer.getName());
                        row.createCell(2).setCellValue(customer.getAddress());
                        row.createCell(3).setCellValue(d.getDescription() != null ? d.getDescription() : "");
                        row.createCell(4).setCellValue(etCreatedAt.getText().toString());
                        row.createCell(5).setCellValue(etUpdatedAt.getText().toString());
                        row.createCell(6).setCellValue(customer.getPhone());
                        row.createCell(7).setCellValue(formatMoney(d.getAmount()));
                        row.createCell(8)
                                .setCellValue(d.getStatus() != null
                                        ? Objects.equals(d.getStatus(), "paid") ? getString(R.string.paid_j)
                                                : getString(R.string.unpaid_j)
                                        : "");
                        row.createCell(9).setCellValue(d.getCreated_at() > 0 ? formatDate(d.getCreated_at()) : "");
                        row.createCell(10).setCellValue(d.getDue_date() > 0 ? formatDate(d.getDue_date()) : "");
                    }
                }

                Row summaryRow = sheet.createRow(rowNum++);
                summaryRow.createCell(2).setCellValue(getString(R.string.total_debt_upper));
                summaryRow.createCell(5).setCellValue(getString(R.string.total_paid_upper));
                summaryRow.createCell(8).setCellValue(getString(R.string.remaining_debt_upper));

                Row valueRow = sheet.createRow(rowNum++);
                valueRow.createCell(2).setCellValue(formatMoney(tongNo));
                valueRow.createCell(5).setCellValue(formatMoney(daThu));
                valueRow.createCell(8).setCellValue(formatMoney(conNo));

                Sheet paymentsSheet = workbook.createSheet("ThanhToan");
                String[] payHeaders = { "STT", getString(R.string.customer_name_j), getString(R.string.amount_j),
                        getString(R.string.note_j), getString(R.string.payment_date_j),
                        getString(R.string.belongs_to_receipt) };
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
                paySummaryRow.createCell(1).setCellValue(getString(R.string.total_collected_upper));
                paySummaryRow.createCell(2).setCellValue(formatMoney(totalPayments));

                // Lưu file vào Download/SoNoKhachHang qua MediaStore + mở hộp thoại chia sẻ
                String safeName = ExportFileHelper.sanitizeNamePart(customer.getName());
                String fileName = "ThongTinKhachHang_" + safeName + "_" + ExportFileHelper.buildTimestamp() + ".xlsx";
                File tempFile = ExportFileHelper.createTempExportFile(appContext, fileName);
                fos = new FileOutputStream(tempFile);
                workbook.write(fos);
                fos.flush();
                fos.close();
                fos = null;

                final ExportFileHelper.SavedExport saved = ExportFileHelper.publishToDownloads(
                        appContext, tempFile, fileName, ExportFileHelper.MIME_EXCEL);

                Activity activity = getActivity();
                if (activity != null) {
                    activity.runOnUiThread(() -> {
                        if (!isAdded())
                            return;
                        if (progressDialog.isShowing())
                            progressDialog.dismiss();
                        ToastUtils.showLong(requireContext(), getString(R.string.file_exported) + saved.displayPath);
                        if (btnExport != null) {
                            btnExport.setEnabled(true);
                            btnExport.setText(R.string.export);
                            btnExport.setAlpha(1f);
                        }
                        isExporting = false;
                        ExportFileHelper.showExportSuccessDialog(requireContext(), saved, ExportFileHelper.MIME_EXCEL);
                    });
                }
            } catch (Exception e) {
                final String msg = e.getMessage();
                Activity activity = getActivity();
                if (activity != null) {
                    activity.runOnUiThread(() -> {
                        if (!isAdded())
                            return;
                        if (progressDialog.isShowing())
                            progressDialog.dismiss();
                        ToastUtils.showLong(requireContext(), getString(R.string.export_excel_error) + msg);
                        // Restore export button state on error
                        if (btnExport != null) {
                            btnExport.setEnabled(true);
                            btnExport.setText(R.string.export);
                            btnExport.setAlpha(1f);
                        }
                        isExporting = false;
                    });
                }
            } finally {
                try {
                    if (fos != null)
                        fos.close();
                } catch (Exception ignored) {
                }
                try {
                    if (workbook != null)
                        workbook.close();
                } catch (Exception ignored) {
                }
            }
        }).start();
    }

    private void exportCustomerToPdf() {
        if (isExporting)
            return;
        isExporting = true;
        if (btnExport != null) {
            btnExport.setEnabled(false);
            btnExport.setText(getString(R.string.exporting));
            btnExport.setAlpha(0.6f);
        }
        final AlertDialog progressDialog = showProgressDialog();

        long uiTongNo = parseMoneyString(etDebt != null ? etDebt.getText().toString() : "");
        long uiDaThu = parseMoneyString(etPaidAmount != null ? etPaidAmount.getText().toString() : "");
        long uiConNo = parseMoneyString(etRemainDebt != null ? etRemainDebt.getText().toString() : "");
        final android.content.Context appContext = requireContext().getApplicationContext();

        new Thread(() -> {
            PdfDocument document = null;
            FileOutputStream fos = null;
            try {
                final int pageWidth = 595;
                final int pageHeight = 842;
                final int margin = 40;

                Paint titlePaint = new Paint();
                titlePaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
                titlePaint.setTextSize(18f);

                Paint headerPaint = new Paint();
                headerPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
                headerPaint.setTextSize(12f);

                Paint regular = new Paint();
                regular.setTextSize(12f);

                document = new PdfDocument();

                PdfDocument.PageInfo pageInfo = new PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create();
                PdfDocument.Page page = document.startPage(pageInfo);
                Canvas canvas = page.getCanvas();

                int y = margin;
                int left = margin;

                canvas.drawText(getString(R.string.customer_info_j), left, y, titlePaint);
                y += 28;

                String custName = etCustomerName != null ? etCustomerName.getText().toString() : "";
                String custAddr = etCustomerAddress != null ? etCustomerAddress.getText().toString() : "";
                String custPhone = etCustomerPhone != null ? etCustomerPhone.getText().toString() : "";
                canvas.drawText(getString(R.string.full_name_prefix) + custName, left, y, regular);
                y += 18;
                canvas.drawText(getString(R.string.address_prefix_j) + custAddr, left, y, regular);
                y += 18;
                canvas.drawText(getString(R.string.phone_prefix_j) + custPhone, left, y, regular);
                y += 22;

                int colSTT = left;
                int colDesc = colSTT + 30;
                int colAmount = colDesc + 220;
                int colStatus = colAmount + 90;
                int colCreated = colStatus + 60;
                int colDue = colCreated + 70;

                canvas.drawText("STT", colSTT, y, headerPaint);
                canvas.drawText(getString(R.string.debt_receipt_note), colDesc, y, headerPaint);
                canvas.drawText(getString(R.string.amount_j), colAmount, y, headerPaint);
                canvas.drawText(getString(R.string.status_label), colStatus, y, headerPaint);
                canvas.drawText(getString(R.string.created_date_j), colCreated, y, headerPaint);
                canvas.drawText(getString(R.string.due_date_j), colDue, y, headerPaint);
                y += 20;

                int rowHeight = 20;
                for (int i = 0; i < debts.size(); i++) {
                    Debt d = debts.get(i);
                    if (y > pageHeight - margin - 80) {
                        document.finishPage(page);
                        pageInfo = new PdfDocument.PageInfo.Builder(pageWidth, pageHeight,
                                document.getPages().size() + 1).create();
                        page = document.startPage(pageInfo);
                        canvas = page.getCanvas();
                        y = margin;
                    }
                    canvas.drawText(String.valueOf(i + 1), colSTT, y, regular);
                    String desc = d.getDescription() != null ? d.getDescription() : "";
                    canvas.drawText(truncateTextToWidth(desc, regular, colAmount - colDesc - 6), colDesc, y, regular);
                    canvas.drawText(formatMoney(d.getAmount()), colAmount, y, regular);
                    canvas.drawText(
                            d.getStatus() != null ? Objects.equals(d.getStatus(), "paid") ? getString(R.string.paid_j)
                                    : getString(R.string.unpaid_j) : "",
                            colStatus, y, regular);
                    canvas.drawText(d.getCreated_at() > 0 ? formatDate(d.getCreated_at()) : "", colCreated, y, regular);
                    canvas.drawText(d.getDue_date() > 0 ? formatDate(d.getDue_date()) : "", colDue, y, regular);
                    y += rowHeight;
                }

                y += 10;
                int totalsStartY = y;
                canvas.drawText(getString(R.string.total_debt_prefix) + formatMoney(uiTongNo), left, y, headerPaint);
                y += 18;
                canvas.drawText(getString(R.string.total_paid_prefix) + formatMoney(uiDaThu), left, y, headerPaint);
                y += 18;
                canvas.drawText(getString(R.string.remaining_debt_prefix) + formatMoney(uiConNo), left, y, headerPaint);

                PreferencesHelper pref = new PreferencesHelper(requireContext());
                String bankId = pref.getBankId();
                String accountNo = pref.getAccountNo();
                String accountName = pref.getAccountName();

                if (!bankId.isEmpty() && !accountNo.isEmpty() && uiConNo > 0) {
                    try {
                        String encodedName = URLEncoder.encode("Thanh toan no " + custName, "UTF-8")
                                .replace("+", "%20");
                        String encodedAccountName = URLEncoder.encode(accountName, "UTF-8").replace("+",
                                "%20");
                        String qrUrl = "https://img.vietqr.io/image/" + bankId + "-" + accountNo + "-compact2.png" +
                                "?amount=" + uiConNo +
                                "&addInfo=" + encodedName +
                                "&accountName=" + encodedAccountName;

                        Bitmap qrBitmap = Glide.with(requireContext())
                                .asBitmap()
                                .load(qrUrl)
                                .submit(400, 400)
                                .get();

                        if (qrBitmap != null) {
                            int desiredWidth = 140;
                            int desiredHeight = (qrBitmap.getHeight() * desiredWidth) / qrBitmap.getWidth();
                            Bitmap scaledQr = Bitmap.createScaledBitmap(qrBitmap,
                                    desiredWidth, desiredHeight, true);
                            int qrX = pageWidth - margin - desiredWidth;
                            canvas.drawBitmap(scaledQr, qrX, totalsStartY - 10, null);
                        }
                    } catch (Exception e) {
                        Log.e("PDF", "Failed to fetch QR via Glide", e);
                        Paint errPaint = new Paint();
                        errPaint.setColor(Color.RED);
                        errPaint.setTextSize(8f);
                        String errName = "QR ERR: " + e.getClass().getSimpleName();
                        String errMsg = e.getMessage() != null ? e.getMessage() : "null";
                        canvas.drawText(errName, pageWidth - margin - 140, totalsStartY, errPaint);
                        canvas.drawText(truncateTextToWidth(errMsg, errPaint, 140), pageWidth - margin - 140,
                                totalsStartY + 10, errPaint);
                    }
                }

                document.finishPage(page);

                pageInfo = new PdfDocument.PageInfo.Builder(pageWidth, pageHeight, document.getPages().size() + 1)
                        .create();
                page = document.startPage(pageInfo);
                canvas = page.getCanvas();
                y = margin;
                canvas.drawText("ThanhToan", left, y, titlePaint);
                y += 28;

                canvas.drawText("STT", colSTT, y, headerPaint);
                canvas.drawText(getString(R.string.amount_j), colAmount, y, headerPaint);
                canvas.drawText(getString(R.string.note_j), colDesc, y, headerPaint);
                canvas.drawText(getString(R.string.payment_date_j), colCreated, y, headerPaint);
                y += 20;

                long totalPayments = 0;
                for (int i = 0; i < payments.size(); i++) {
                    Payment p = payments.get(i);
                    if (y > pageHeight - margin - 80) {
                        document.finishPage(page);
                        pageInfo = new PdfDocument.PageInfo.Builder(pageWidth, pageHeight,
                                document.getPages().size() + 1).create();
                        page = document.startPage(pageInfo);
                        canvas = page.getCanvas();
                        y = margin;
                    }
                    canvas.drawText(String.valueOf(i + 1), colSTT, y, regular);
                    canvas.drawText(formatMoney(p.getAmount()), colAmount, y, regular);
                    String note = p.getNote() != null ? p.getNote() : "";
                    canvas.drawText(truncateTextToWidth(note, regular, colCreated - colDesc - 6), colDesc, y, regular);
                    canvas.drawText(p.getPaidDate() > 0 ? formatDate(p.getPaidDate()) : "", colCreated, y, regular);
                    y += rowHeight;
                    totalPayments += p.getAmount();
                }
                y += 8;
                canvas.drawText(getString(R.string.total_collected_prefix) + formatMoney(totalPayments), left, y,
                        headerPaint);
                document.finishPage(page);

                String safeName = ExportFileHelper.sanitizeNamePart(custName);
                String fileName = "ThongTinKhachHang_" + safeName + "_" + ExportFileHelper.buildTimestamp() + ".pdf";
                File tempFile = ExportFileHelper.createTempExportFile(appContext, fileName);
                fos = new FileOutputStream(tempFile);
                document.writeTo(fos);
                fos.flush();
                fos.close();
                fos = null;

                final ExportFileHelper.SavedExport saved = ExportFileHelper.publishToDownloads(
                        appContext, tempFile, fileName, ExportFileHelper.MIME_PDF);

                Activity activity = getActivity();
                if (activity != null) {
                    activity.runOnUiThread(() -> {
                        if (!isAdded())
                            return;
                        if (progressDialog.isShowing())
                            progressDialog.dismiss();
                        ToastUtils.showLong(requireContext(), getString(R.string.file_exported) + saved.displayPath);
                        if (btnExport != null) {
                            btnExport.setEnabled(true);
                            btnExport.setText(R.string.export);
                            btnExport.setAlpha(1f);
                        }
                        isExporting = false;
                        ExportFileHelper.showExportSuccessDialog(requireContext(), saved, ExportFileHelper.MIME_PDF);
                    });
                }
            } catch (Exception e) {
                final String msg = e.getMessage();
                Activity activity = getActivity();
                if (activity != null) {
                    activity.runOnUiThread(() -> {
                        if (!isAdded())
                            return;
                        if (progressDialog.isShowing())
                            progressDialog.dismiss();
                        ToastUtils.showLong(requireContext(), getString(R.string.export_pdf_error) + msg);
                        if (btnExport != null) {
                            btnExport.setEnabled(true);
                            btnExport.setText(R.string.export);
                            btnExport.setAlpha(1f);
                        }
                        isExporting = false;
                    });
                }
            } finally {
                try {
                    if (fos != null)
                        fos.close();
                } catch (Exception ignored) {
                }
                try {
                    if (document != null)
                        document.close();
                } catch (Exception ignored) {
                }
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
                LinearLayout.LayoutParams.WRAP_CONTENT);
        pbParams.gravity = Gravity.CENTER_HORIZONTAL;
        pbParams.bottomMargin = pad;
        progressBar.setLayoutParams(pbParams);
        TextView textView = new TextView(requireContext());
        textView.setText(getString(R.string.exporting_file_please_wait));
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

    private String truncateTextToWidth(String text, Paint paint, int maxWidth) {
        if (text == null)
            return "";
        if (paint.measureText(text) <= maxWidth)
            return text;
        String ellipsis = "...";
        int low = 0, high = text.length() - 1, best = 0;
        while (low <= high) {
            int mid = (low + high) / 2;
            String sub = text.substring(0, mid + 1) + ellipsis;
            if (paint.measureText(sub) <= maxWidth) {
                best = mid + 1;
                low = mid + 1;
            } else {
                high = mid - 1;
            }
        }
        return text.substring(0, best) + (best < text.length() ? ellipsis : "");
    }

    private void addMoneyFormatting(EditText editText) {
        editText.addTextChangedListener(new TextWatcher() {
            private String current = "";

            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                if (!s.toString().equals(current)) {
                    editText.removeTextChangedListener(this);
                    String cleanString = s.toString().replaceAll("[.,]", "").replaceAll("[^\\d]", "");
                    if (!cleanString.isEmpty()) {
                        try {
                            long parsed = Long.parseLong(cleanString);
                            String formatted = String.format(getDefault(), "%,d", parsed).replace(',', '.');
                            current = formatted;
                            editText.setText(formatted);
                            editText.setSelection(formatted.length());
                        } catch (NumberFormatException e) {
                            current = "";
                            editText.setText("");
                        }
                    } else {
                        current = "";
                        editText.setText("");
                    }
                    editText.addTextChangedListener(this);
                }
            }
        });
    }

    private void showFullImageDialog(String imageUrl) {
        if (imageUrl == null || imageUrl.isEmpty())
            return;

        AlertDialog.Builder builder = new AlertDialog.Builder(
                requireContext(),
                android.R.style.Theme_Black_NoTitleBar_Fullscreen);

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
                            @Nullable Transition<? super Bitmap> transition) {
                        progressLoading.setVisibility(View.GONE);
                        imgFull.setImageBitmap(resource);
                        loadedBitmap[0] = resource;

                        btnDownload.setVisibility(View.VISIBLE);
                    }

                    @Override
                    public void onLoadCleared(@Nullable Drawable placeholder) {
                    }
                });

        btnDownload.setOnClickListener(v -> {
            if (loadedBitmap[0] == null)
                return;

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

                if (uri == null)
                    throw new Exception("Uri null");

                try (OutputStream out = resolver.openOutputStream(uri)) {
                    loadedBitmap[0].compress(Bitmap.CompressFormat.JPEG, 95, out);
                }

                ToastUtils.showShort(getContext(),
                        getString(R.string.image_saved_to_gallery));
            } catch (Exception e) {
                ToastUtils.showShort(getContext(),
                        getString(R.string.save_image_failed));
            }
        });
    }

    private void loadWarranties() {
        if (customerId == null || firebaseHelper == null)
            return;
        warranties.clear();
        firebaseHelper.getWarranties(customerId, querySnapshot -> {
            if (querySnapshot != null) {
                for (DocumentSnapshot doc : querySnapshot.getDocuments()) {
                    Warranty w = doc.toObject(Warranty.class);
                    if (w != null) {
                        w.setId(doc.getId());
                        warranties.add(w);
                    }
                }
                warranties.sort((a, b) -> Long.compare(b.getCreated_at(), a.getCreated_at()));
            }
            if (warrantyAdapter != null)
                warrantyAdapter.updateData(new ArrayList<>(warranties));
        }, error -> {
            if (warrantyAdapter != null)
                warrantyAdapter.updateData(new ArrayList<>(warranties));
        });
    }

    private void showAddWarrantyDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(requireContext());
        LayoutInflater inflater = requireActivity().getLayoutInflater();
        View dialogView = inflater.inflate(R.layout.dialog_add_warranty, null);

        EditText etProductName = dialogView.findViewById(R.id.etProductName);
        EditText etDesc = dialogView.findViewById(R.id.etWarrantyDescription);
        EditText etStartDate = dialogView.findViewById(R.id.etWarrantyStartDate);
        EditText etEndDate = dialogView.findViewById(R.id.etWarrantyEndDate);
        ImageView imgPreview = dialogView.findViewById(R.id.imgWarrantyPreview);
        Button btnPickImage = dialogView.findViewById(R.id.btnPickWarrantyImage);
        Button btnSave = dialogView.findViewById(R.id.btnSaveWarranty);
        Button btnCancel = dialogView.findViewById(R.id.btnCancelWarranty);

        final String[] uploadedImageUrl = { null };
        final Uri[] selectedImageUri = { null };

        SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
        Calendar cal = Calendar.getInstance();
        etStartDate.setText(sdf.format(cal.getTime()));
        final long[] startSeconds = { cal.getTimeInMillis() / 1000L };

        Calendar calEnd = Calendar.getInstance();
        calEnd.add(Calendar.YEAR, 1);
        etEndDate.setText(sdf.format(calEnd.getTime()));
        final long[] endSeconds = { calEnd.getTimeInMillis() / 1000L };

        etStartDate.setOnClickListener(v -> {
            Calendar c = Calendar.getInstance();
            new DatePickerDialog(requireContext(), (view12, year, month, day) -> {
                c.set(year, month, day, 0, 0, 0);
                c.set(Calendar.MILLISECOND, 0);
                startSeconds[0] = c.getTimeInMillis() / 1000L;
                etStartDate.setText(sdf.format(c.getTime()));
            }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show();
        });

        etEndDate.setOnClickListener(v -> {
            Calendar c = Calendar.getInstance();
            new DatePickerDialog(requireContext(), (view12, year, month, day) -> {
                c.set(year, month, day, 0, 0, 0);
                c.set(Calendar.MILLISECOND, 0);
                endSeconds[0] = c.getTimeInMillis() / 1000L;
                etEndDate.setText(sdf.format(c.getTime()));
            }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show();
        });

        btnPickImage.setOnClickListener(v -> {
            openImagePicker(activityResultCallback);
        });


        activityResultCallback = result -> {
            if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null
                    && result.getData().getData() != null) {
                selectedImageUri[0] = result.getData().getData();
                if (imgPreview != null) {
                    imgPreview.setVisibility(View.VISIBLE);
                    imgPreview.setImageURI(selectedImageUri[0]);
                }
                btnPickImage.setText(getString(R.string.uploading_image_j));
                btnPickImage.setEnabled(false);
                btnSave.setEnabled(false);

                uploadImageToSupabase(selectedImageUri[0], new OnImageUploadListener() {
                    @Override
                    public void onSuccess(String url) {
                        requireActivity().runOnUiThread(() -> {
                            uploadedImageUrl[0] = url;
                            ToastUtils.showShort(getContext(), getString(R.string.upload_success_excl));
                            btnPickImage.setText(getString(R.string.change_image));
                            btnPickImage.setEnabled(true);
                            btnSave.setEnabled(true);
                        });
                    }

                    @Override
                    public void onFailure(String error) {
                        requireActivity().runOnUiThread(() -> {
                            ToastUtils.showShort(getContext(), getString(R.string.upload_failed_prefix) + error);
                            btnPickImage.setText(getString(R.string.reselect_image));
                            btnPickImage.setEnabled(true);
                            btnSave.setEnabled(true);
                            imgPreview.setVisibility(View.GONE);
                            selectedImageUri[0] = null;
                        });
                    }
                }, false);
            }
        };

        builder.setView(dialogView);
        AlertDialog dialog = builder.create();

        btnCancel.setOnClickListener(v -> dialog.dismiss());
        btnSave.setOnClickListener(v -> {
            String productName = etProductName.getText().toString().trim();
            if (productName.isEmpty()) {
                etProductName.setError(getString(R.string.please_enter_product_name));
                return;
            }
            Warranty warranty = new Warranty();
            warranty.setCustomer_id(customerId);
            warranty.setProduct_name(productName);
            warranty.setDescription(etDesc.getText().toString().trim());
            warranty.setStart_date(startSeconds[0]);
            warranty.setEnd_date(endSeconds[0]);
            if (uploadedImageUrl[0] != null) {
                warranty.setImageUrl(uploadedImageUrl[0]);
            }

            btnSave.setEnabled(false);
            btnSave.setText(getString(R.string.saving_j));

            firebaseHelper.addWarranty(warranty,
                    () -> {
                        ToastUtils.showShort(getContext(), getString(R.string.warranty_added));
                        loadWarranties();
                        dialog.dismiss();
                    },
                    error -> ToastUtils.showShort(getContext(), getString(R.string.error_prefix_j) + error));
        });
        dialog.show();
    }

    private void showWarrantyDetailDialog(Warranty warranty) {
        AlertDialog.Builder builder = new AlertDialog.Builder(requireContext());
        LayoutInflater inflater = requireActivity().getLayoutInflater();
        View dialogView = inflater.inflate(R.layout.dialog_warranty_detail, null);

        EditText etProductName = dialogView.findViewById(R.id.etDetailProductName);
        EditText etDesc = dialogView.findViewById(R.id.etDetailDescription);
        EditText etStartDate = dialogView.findViewById(R.id.etDetailStartDate);
        EditText etEndDate = dialogView.findViewById(R.id.etDetailEndDate);
        TextView tvStatus = dialogView.findViewById(R.id.tvDetailStatus);
        ImageView imgPreview = dialogView.findViewById(R.id.imgDetailWarrantyPreview);
        Button btnPickImage = dialogView.findViewById(R.id.btnDetailPickWarrantyImage);
        Button btnDelete = dialogView.findViewById(R.id.btnDeleteWarranty);
        Button btnEdit = dialogView.findViewById(R.id.btnEditWarranty);
        Button btnClose = dialogView.findViewById(R.id.btnCloseWarranty);

        final String[] uploadedImageUrl = { warranty.getImageUrl() };
        final Uri[] selectedImageUri = { null };

        SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
        etProductName.setText(warranty.getProduct_name() != null ? warranty.getProduct_name() : "");
        etDesc.setText(warranty.getDescription() != null ? warranty.getDescription() : "");
        etStartDate.setText(warranty.getStart_date() > 0 ? sdf.format(new Date(warranty.getStart_date() * 1000L)) : "");
        etEndDate.setText(warranty.getEnd_date() > 0 ? sdf.format(new Date(warranty.getEnd_date() * 1000L)) : "");

        long now = System.currentTimeMillis() / 1000L;
        long diff = warranty.getEnd_date() - now;
        if (diff < 0) {
            tvStatus.setText(getString(R.string.expired_j));
            tvStatus.setBackgroundColor(Color.parseColor("#F44336"));
        } else if (diff <= 7 * 24 * 3600) {
            tvStatus.setText(
                    getString(R.string.expiring_soon_prefix) + (diff / 86400) + getString(R.string.days_suffix));
            tvStatus.setBackgroundColor(Color.parseColor("#FF9800"));
        } else {
            tvStatus.setText(getString(R.string.valid_j));
            tvStatus.setBackgroundColor(Color.parseColor("#4CAF50"));
        }

        final long[] startSeconds = { warranty.getStart_date() };
        final long[] endSeconds = { warranty.getEnd_date() };

        builder.setView(dialogView);
        AlertDialog dialog = builder.create();

        etProductName.setEnabled(false);
        etDesc.setEnabled(false);
        etStartDate.setEnabled(false);
        etEndDate.setEnabled(false);
        btnPickImage.setVisibility(View.GONE);

        if (warranty.getImageUrl() != null && !warranty.getImageUrl().isEmpty()) {
            imgPreview.setVisibility(View.VISIBLE);
            try {
                Glide.with(requireContext()).load(warranty.getImageUrl()).into(imgPreview);
            } catch (Exception ignored) {
            }
            imgPreview.setOnClickListener(v -> showFullImageDialog(warranty.getImageUrl()));
        } else {
            imgPreview.setVisibility(View.GONE);
        }

        btnClose.setOnClickListener(v -> dialog.dismiss());

        btnEdit.setOnClickListener(v -> {
            if (!etProductName.isEnabled()) {
                etProductName.setEnabled(true);
                etDesc.setEnabled(true);
                etStartDate.setEnabled(true);
                etEndDate.setEnabled(true);
                btnPickImage.setVisibility(View.VISIBLE);
                btnEdit.setText(getString(R.string.save));

                btnPickImage.setOnClickListener(pv -> {
                    openImagePicker(activityResultCallback);
                });


                activityResultCallback = result -> {
                    if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null
                            && result.getData().getData() != null) {
                        selectedImageUri[0] = result.getData().getData();
                        imgPreview.setVisibility(View.VISIBLE);
                        imgPreview.setImageURI(selectedImageUri[0]);
                        imgPreview.setOnClickListener(iv -> showFullImageDialog(selectedImageUri[0].toString()));
                        btnPickImage.setText(getString(R.string.uploading_image_j));
                        btnPickImage.setEnabled(false);
                        btnEdit.setEnabled(false);

                        uploadImageToSupabase(selectedImageUri[0], new OnImageUploadListener() {
                            @Override
                            public void onSuccess(String url) {
                                requireActivity().runOnUiThread(() -> {
                                    uploadedImageUrl[0] = url;
                                    ToastUtils.showShort(getContext(), getString(R.string.upload_success_excl));
                                    btnPickImage.setText(getString(R.string.change_image));
                                    btnPickImage.setEnabled(true);
                                    btnEdit.setEnabled(true);
                                });
                            }

                            @Override
                            public void onFailure(String error) {
                                requireActivity().runOnUiThread(() -> {
                                    ToastUtils.showShort(getContext(),
                                            getString(R.string.upload_failed_prefix) + error);
                                    btnPickImage.setText(getString(R.string.reselect_image));
                                    btnPickImage.setEnabled(true);
                                    btnEdit.setEnabled(true);

                                    if (warranty.getImageUrl() != null && !warranty.getImageUrl().isEmpty()) {
                                        Glide.with(requireContext()).load(warranty.getImageUrl()).into(imgPreview);
                                        uploadedImageUrl[0] = warranty.getImageUrl();
                                    } else {
                                        imgPreview.setVisibility(View.GONE);
                                        uploadedImageUrl[0] = null;
                                    }
                                    selectedImageUri[0] = null;
                                });
                            }
                        }, false);
                    }
                };

                etStartDate.setOnClickListener(sv -> {
                    Calendar c = Calendar.getInstance();
                    if (warranty.getStart_date() > 0)
                        c.setTimeInMillis(warranty.getStart_date() * 1000L);
                    new DatePickerDialog(requireContext(), (view12, year, month, day) -> {
                        c.set(year, month, day, 0, 0, 0);
                        c.set(Calendar.MILLISECOND, 0);
                        startSeconds[0] = c.getTimeInMillis() / 1000L;
                        etStartDate.setText(sdf.format(c.getTime()));
                    }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show();
                });

                etEndDate.setOnClickListener(ev -> {
                    Calendar c = Calendar.getInstance();
                    if (warranty.getEnd_date() > 0)
                        c.setTimeInMillis(warranty.getEnd_date() * 1000L);
                    new DatePickerDialog(requireContext(), (view12, year, month, day) -> {
                        c.set(year, month, day, 0, 0, 0);
                        c.set(Calendar.MILLISECOND, 0);
                        endSeconds[0] = c.getTimeInMillis() / 1000L;
                        etEndDate.setText(sdf.format(c.getTime()));
                    }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show();
                });
            } else {
                String productName = etProductName.getText().toString().trim();
                if (productName.isEmpty()) {
                    etProductName.setError(getString(R.string.please_enter_product_name));
                    return;
                }
                warranty.setProduct_name(productName);
                warranty.setDescription(etDesc.getText().toString().trim());
                warranty.setStart_date(startSeconds[0]);
                warranty.setEnd_date(endSeconds[0]);
                warranty.setImageUrl(uploadedImageUrl[0]);

                Map<String, Object> updates = new HashMap<>();
                updates.put("product_name", productName);
                updates.put("description", etDesc.getText().toString().trim());
                updates.put("start_date", startSeconds[0]);
                updates.put("end_date", endSeconds[0]);
                updates.put("imageUrl", uploadedImageUrl[0]);
                updates.put("status", endSeconds[0] > (System.currentTimeMillis() / 1000L) ? "active" : "expired");

                btnEdit.setEnabled(false);
                btnEdit.setText(getString(R.string.saving_j));

                firebaseHelper.updateWarranty(warranty.getId(), updates,
                        () -> {
                            ToastUtils.showShort(getContext(), getString(R.string.warranty_updated_j));
                            btnEdit.setEnabled(true);
                            btnEdit.setText(getString(R.string.edit));
                            etProductName.setEnabled(false);
                            etDesc.setEnabled(false);
                            etStartDate.setEnabled(false);
                            etEndDate.setEnabled(false);
                            btnPickImage.setVisibility(View.GONE);
                            loadWarranties();
                        },
                        error -> {
                            ToastUtils.showShort(getContext(), getString(R.string.error_prefix_j) + error);
                            btnEdit.setEnabled(true);
                            btnEdit.setText(getString(R.string.edit));
                        });
            }
        });

        btnDelete.setOnClickListener(v -> {
            new AlertDialog.Builder(requireContext())
                    .setTitle(getString(R.string.delete_warranty_j))
                    .setMessage(getString(R.string.confirm_delete_warranty_prefix) + warranty.getProduct_name() + "\"?")
                    .setPositiveButton(getString(R.string.delete), (d, w) -> {
                        firebaseHelper.deleteWarranty(warranty.getId(),
                                () -> {
                                    ToastUtils.showShort(getContext(), getString(R.string.warranty_deleted_j));
                                    loadWarranties();
                                    dialog.dismiss();
                                },
                                error -> ToastUtils.showShort(getContext(),
                                        getString(R.string.error_prefix_j) + error));
                    })
                    .setNegativeButton(getString(R.string.cancel_action_j), null)
                    .show();
        });

        dialog.show();
    }

    private void openImagePicker(ActivityResultCallback callback) {
        String[] options = {getString(R.string.take_photo), getString(R.string.choose_from_gallery)};
        new AlertDialog.Builder(requireContext())
                .setTitle(getString(R.string.choose_image_source))
                .setItems(options, (dialog, which) -> {
                    if (which == 0) {
                        try {
                            File photoFile = new File(requireContext().getCacheDir(), "temp_camera_" + System.currentTimeMillis() + ".jpg");
                            cameraPhotoUri = FileProvider.getUriForFile(requireContext(), requireContext().getPackageName() + ".provider", photoFile);
                            Intent intent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
                            intent.putExtra(MediaStore.EXTRA_OUTPUT, cameraPhotoUri);
                            intent.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
                            
                            this.activityResultCallback = result -> {
                                if (result.getResultCode() == Activity.RESULT_OK) {
                                    Intent dataIntent = new Intent();
                                    dataIntent.setData(cameraPhotoUri);
                                    ActivityResult customResult = new ActivityResult(Activity.RESULT_OK, dataIntent);
                                    callback.onResult(customResult);
                                }
                            };
                            imagePickerLauncher.launch(intent);
                        } catch (Exception e) {
                            ToastUtils.showShort(requireContext(), "Lỗi camera: " + e.getMessage());
                        }
                    } else {
                        Intent intent = new Intent(Intent.ACTION_PICK);
                        intent.setType("image/*");
                        this.activityResultCallback = callback;
                        imagePickerLauncher.launch(intent);
                    }
                })
                .show();
    }
}