package com.example.customer_ledger_app.fragment;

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
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.DisplayMetrics;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.provider.MediaStore;
import androidx.core.content.FileProvider;
import java.io.File;
import androidx.activity.result.ActivityResult;

import androidx.activity.result.ActivityResultCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.bumptech.glide.request.target.CustomTarget;
import com.bumptech.glide.request.transition.Transition;
import com.example.customer_ledger_app.BuildConfig;
import com.example.customer_ledger_app.R;
import com.example.customer_ledger_app.ToastUtils;
import com.example.customer_ledger_app.adapters.WarrantiesGlobalAdapter;
import com.example.customer_ledger_app.helpers.FirebaseHelper;
import com.example.customer_ledger_app.helpers.PreferencesHelper;
import com.example.customer_ledger_app.models.Customer;
import com.example.customer_ledger_app.models.Warranty;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class WarrantiesFragment extends Fragment {

    private RecyclerView rvAllWarranties;
    private WarrantiesGlobalAdapter adapter;
    private TextView tvEmpty, tvActiveCount, tvExpiringSoonCount, tvExpiredCount;
    private EditText etSearch;
    private FloatingActionButton fabAddWarranty;
    private ImageButton btnSortWarranty;
    private int sortMode = 0;
    private String[] SORT_OPTIONS;
    private FirebaseHelper firebaseHelper;
    private final Map<String, String> customerNameMap = new HashMap<>();
    private final Map<String, String> customerPhoneMap = new HashMap<>();
    private final List<Customer> customerList = new ArrayList<>();
    private final List<String> customerIds = new ArrayList<>();

    private ActivityResultLauncher<Intent> imagePickerLauncher;
    private ActivityResultCallback<ActivityResult> activityResultCallback;
    private Uri cameraPhotoUri = null;


    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {

        imagePickerLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (activityResultCallback != null) {
                        activityResultCallback.onActivityResult(result);
                    }
                });

        View view = inflater.inflate(R.layout.fragment_warranties, container, false);
        SORT_OPTIONS = new String[] {
                getString(R.string.newest),
                getString(R.string.oldest),
                getString(R.string.expiring_soon_j)
        };

        rvAllWarranties = view.findViewById(R.id.rvAllWarranties);
        tvEmpty = view.findViewById(R.id.tvWarrantyEmpty);
        tvActiveCount = view.findViewById(R.id.tvActiveCount);
        tvExpiringSoonCount = view.findViewById(R.id.tvExpiringSoonCount);
        tvExpiredCount = view.findViewById(R.id.tvExpiredCount);
        etSearch = view.findViewById(R.id.etWarrantySearch);
        fabAddWarranty = view.findViewById(R.id.fabAddWarranty);
        btnSortWarranty = view.findViewById(R.id.btnSortWarranty);
        ImageButton btnBack = view.findViewById(R.id.btnBack);

        if (btnBack != null) {
            btnBack.setOnClickListener(v -> requireActivity().getSupportFragmentManager().popBackStack());
        }

        PreferencesHelper prefs = new PreferencesHelper(requireContext());
        firebaseHelper = new FirebaseHelper(prefs.getUserId());

        adapter = new WarrantiesGlobalAdapter(customerNameMap, customerPhoneMap, this::showEditWarrantyDialog);
        rvAllWarranties.setLayoutManager(new LinearLayoutManager(requireContext()));
        rvAllWarranties.setAdapter(adapter);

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
                Warranty warranty = adapter.getItem(position);
                adapter.notifyItemChanged(position);
                new AlertDialog.Builder(requireContext())
                        .setTitle(getString(R.string.delete_warranty_j))
                        .setMessage(getString(R.string.del_confirm_warranty))
                        .setPositiveButton(getString(R.string.delete_j), (dialog, which) -> {
                            firebaseHelper.deleteWarranty(warranty.getId(),
                                    () -> {
                                        ToastUtils.showShort(requireContext(), getString(R.string.warranty_deleted));
                                        loadAllWarranties();
                                    },
                                    error -> ToastUtils.showShort(requireContext(),
                                            getString(R.string.delete_error_prefix) + error));
                        })
                        .setNegativeButton(getString(R.string.cancel_action_j), null)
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
        new ItemTouchHelper(swipeWarrantyCallback).attachToRecyclerView(rvAllWarranties);

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                adapter.filter(s.toString());
                updateEmptyState();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        fabAddWarranty.setOnClickListener(v -> {
            if (customerList.isEmpty()) {
                ToastUtils.showShort(getContext(), getString(R.string.loading_customers));
            } else {
                showCreateWarrantyDialog();
            }
        });

        btnSortWarranty.setOnClickListener(v -> {
            new AlertDialog.Builder(requireContext())
                    .setTitle(getString(R.string.sort_by))
                    .setSingleChoiceItems(SORT_OPTIONS, sortMode, (dialog, which) -> {
                        sortMode = which;
                        dialog.dismiss();
                        applySort();
                    })
                    .setNegativeButton(getString(R.string.cancel), null)
                    .show();
        });

        loadAllWarranties();
        return view;
    }

    @Override
    public void onResume() {
        super.onResume();
        loadAllWarranties();
    }

    private void loadAllWarranties() {
        firebaseHelper.getCustomers(customersSnapshot -> {
            customerNameMap.clear();
            customerPhoneMap.clear();
            customerList.clear();
            customerIds.clear();

            if (customersSnapshot != null) {
                for (DocumentSnapshot doc : customersSnapshot.getDocuments()) {
                    Customer c = doc.toObject(Customer.class);
                    if (c != null) {
                        c.setId(doc.getId());
                        customerNameMap.put(doc.getId(), c.getName() != null ? c.getName() : "");
                        customerPhoneMap.put(doc.getId(), c.getPhone() != null ? c.getPhone() : "");
                        customerList.add(c);
                        customerIds.add(doc.getId());
                    }
                }
            }

            String userId = new PreferencesHelper(requireContext()).getUserId();
            FirebaseFirestore.getInstance()
                    .collection("warranties")
                    .whereEqualTo("user_id", userId)
                    .get()
                    .addOnSuccessListener(querySnapshot -> {
                        List<Warranty> list = new ArrayList<>();
                        if (querySnapshot != null) {
                            for (DocumentSnapshot doc : querySnapshot.getDocuments()) {
                                Warranty w = doc.toObject(Warranty.class);
                                if (w != null) {
                                    w.setId(doc.getId());
                                    list.add(w);
                                }
                            }
                        }
                        applySort(list);
                    });
        }, error -> {
        });
    }

    private List<Warranty> cachedList = new ArrayList<>();

    private void applySort(List<Warranty> list) {
        cachedList = list;
        applySort();
    }

    private void applySort() {
        List<Warranty> list = cachedList;
        switch (sortMode) {
            case 0:
                list.sort((a, b) -> Long.compare(b.getCreated_at(), a.getCreated_at()));
                break;
            case 1:
                list.sort(Comparator.comparingLong(Warranty::getCreated_at));
                break;
            case 2:
                long now = System.currentTimeMillis() / 1000L;
                list.sort((a, b) -> {
                    int statusA = getStatusOrder(a.getEnd_date(), now);
                    int statusB = getStatusOrder(b.getEnd_date(), now);
                    if (statusA != statusB)
                        return Integer.compare(statusA, statusB);
                    return Long.compare(a.getEnd_date(), b.getEnd_date());
                });
                break;
        }
        adapter.setData(list);
        updateStats();
        updateEmptyState();
    }

    private int getStatusOrder(long endDate, long now) {
        long diff = endDate - now;
        if (diff < 0)
            return 2;
        if (diff <= 7 * 24 * 3600)
            return 0;
        return 1;
    }

    private void uploadImageToSupabase(Uri uri, OnImageUploadListener listener) {
        String SUPABASE_URL = BuildConfig.SUPABASE_URL;
        String SUPABASE_ANON_KEY = BuildConfig.SUPABASE_ANON_KEY;
        String BUCKET = "uploads";
        String fileName = "warranty_" + (System.currentTimeMillis() / 1000) + ".jpg";
        String uploadUrl = SUPABASE_URL + "/storage/v1/object/" + BUCKET + "/" + fileName;

        try {
            InputStream inputStream = requireContext().getContentResolver().openInputStream(uri);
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
                public void onFailure(@NonNull okhttp3.Call call, @NonNull IOException e) {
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
                        listener.onFailure("Upload failed: " + response.message());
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

    private void showCreateWarrantyDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(requireContext());
        LayoutInflater inflater = requireActivity().getLayoutInflater();
        View dialogView = inflater.inflate(R.layout.dialog_create_warranty_global, null);

        EditText etSelectCustomer = dialogView.findViewById(R.id.etSelectCustomer);
        EditText etProductName = dialogView.findViewById(R.id.etGlobalProductName);
        EditText etDesc = dialogView.findViewById(R.id.etGlobalWarrantyDescription);
        EditText etStartDate = dialogView.findViewById(R.id.etGlobalWarrantyStartDate);
        EditText etEndDate = dialogView.findViewById(R.id.etGlobalWarrantyEndDate);
        ImageView imgPreview = dialogView.findViewById(R.id.imgGlobalWarrantyPreview);
        Button btnPickImage = dialogView.findViewById(R.id.btnGlobalPickWarrantyImage);
        Button btnSave = dialogView.findViewById(R.id.btnGlobalSaveWarranty);
        Button btnCancel = dialogView.findViewById(R.id.btnGlobalCancelWarranty);

        final String[] uploadedImageUrl = { null };
        final Uri[] selectedImageUri = { null };

        List<String> customerDisplayNames = new ArrayList<>();
        for (Customer c : customerList) {
            String phone = c.getPhone() != null && !c.getPhone().isEmpty() ? " (" + c.getPhone() + ")" : "";
            customerDisplayNames.add((c.getName() != null ? c.getName() : getString(R.string.unnamed)) + phone);
        }
        final int[] selectedIndex = { -1 };

        etSelectCustomer.setOnClickListener(v -> {
            String[] items = customerDisplayNames.toArray(new String[0]);
            new AlertDialog.Builder(requireContext())
                    .setTitle(getString(R.string.choose_customer_j))
                    .setSingleChoiceItems(items, selectedIndex[0], (d, which) -> {
                        selectedIndex[0] = which;
                        etSelectCustomer.setText(items[which]);
                        d.dismiss();
                    })
                    .setNegativeButton(getString(R.string.cancel), null)
                    .show();
        });

        SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
        Calendar calStart = Calendar.getInstance();
        Calendar calEnd = Calendar.getInstance();
        calEnd.add(Calendar.YEAR, 1);
        etStartDate.setText(sdf.format(calStart.getTime()));
        etEndDate.setText(sdf.format(calEnd.getTime()));
        final long[] startSeconds = { calStart.getTimeInMillis() / 1000L };
        final long[] endSeconds = { calEnd.getTimeInMillis() / 1000L };

        etStartDate.setOnClickListener(v -> {
            Calendar c = Calendar.getInstance();
            new DatePickerDialog(requireContext(), (view, year, month, day) -> {
                c.set(year, month, day, 0, 0, 0);
                c.set(Calendar.MILLISECOND, 0);
                startSeconds[0] = c.getTimeInMillis() / 1000L;
                etStartDate.setText(sdf.format(c.getTime()));
            }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show();
        });

        etEndDate.setOnClickListener(v -> {
            Calendar c = Calendar.getInstance();
            new DatePickerDialog(requireContext(), (view, year, month, day) -> {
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
                            ToastUtils.showShort(getContext(), getString(R.string.upload_success));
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
                });
            }
        };

        builder.setView(dialogView);
        AlertDialog dialog = builder.create();

        btnCancel.setOnClickListener(v -> dialog.dismiss());

        btnSave.setOnClickListener(v -> {
            if (selectedIndex[0] < 0 || selectedIndex[0] >= customerIds.size()) {
                ToastUtils.showShort(getContext(), getString(R.string.please_select_customer));
                return;
            }
            String selectedCustomerId = customerIds.get(selectedIndex[0]);

            String productName = etProductName.getText().toString().trim();
            if (productName.isEmpty()) {
                etProductName.setError(getString(R.string.enter_product_name));
                return;
            }

            Warranty warranty = new Warranty();
            warranty.setCustomer_id(selectedCustomerId);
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
                        ToastUtils.showShort(getContext(), getString(R.string.warranty_created));
                        loadAllWarranties();
                        dialog.dismiss();
                    },
                    error -> ToastUtils.showShort(getContext(), getString(R.string.error_prefix_j) + error));
        });

        dialog.show();
    }

    private void showEditWarrantyDialog(Warranty warranty) {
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
        etStartDate.setText(
                warranty.getStart_date() > 0 ? sdf.format(new Date(warranty.getStart_date() * 1000L)) : "");
        etEndDate.setText(
                warranty.getEnd_date() > 0 ? sdf.format(new Date(warranty.getEnd_date() * 1000L)) : "");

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
                                    ToastUtils.showShort(getContext(), getString(R.string.upload_success));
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
                        });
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

                etEndDate.setOnClickListener(sv -> {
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
                    etProductName.setError(getString(R.string.enter_product_name));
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
                            ToastUtils.showShort(getContext(), getString(R.string.warranty_updated));
                            btnEdit.setEnabled(true);
                            btnEdit.setText(getString(R.string.edit));
                            etProductName.setEnabled(false);
                            etDesc.setEnabled(false);
                            etStartDate.setEnabled(false);
                            etEndDate.setEnabled(false);
                            btnPickImage.setVisibility(View.GONE);
                            loadAllWarranties();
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
                    .setMessage(getString(R.string.del_confirm_warranty))
                    .setPositiveButton(getString(R.string.delete), (d, which) -> {
                        firebaseHelper.deleteWarranty(warranty.getId(),
                                () -> {
                                    ToastUtils.showShort(getContext(), getString(R.string.warranty_deleted));
                                    loadAllWarranties();
                                    dialog.dismiss();
                                },
                                error -> ToastUtils.showShort(getContext(),
                                        getString(R.string.error_prefix_j) + error));
                    })
                    .setNegativeButton(getString(R.string.cancel), null)
                    .show();
        });

        dialog.show();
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

    private void updateStats() {
        tvActiveCount.setText(String.valueOf(adapter.countActive()));
        tvExpiringSoonCount.setText(String.valueOf(adapter.countExpiringSoon()));
        tvExpiredCount.setText(String.valueOf(adapter.countExpired()));
    }

    private void updateEmptyState() {
        tvEmpty.setVisibility(adapter.getItemCount() == 0 ? View.VISIBLE : View.GONE);
    }

    private void openImagePicker(ActivityResultCallback<ActivityResult> callback) {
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
                                    callback.onActivityResult(customResult);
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

