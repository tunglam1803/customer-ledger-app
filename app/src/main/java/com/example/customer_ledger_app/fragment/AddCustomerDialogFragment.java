package com.example.customer_ledger_app.fragment;

import android.app.Activity;
import android.app.Dialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;

import androidx.activity.result.ActivityResult;
import androidx.activity.result.ActivityResultCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.FileProvider;
import androidx.fragment.app.DialogFragment;
import android.provider.MediaStore;
import java.io.File;


import com.example.customer_ledger_app.BuildConfig;
import com.example.customer_ledger_app.R;
import com.example.customer_ledger_app.ToastUtils;
import com.example.customer_ledger_app.helpers.FirebaseHelper;
import com.example.customer_ledger_app.helpers.PreferencesHelper;
import com.example.customer_ledger_app.models.Customer;
import com.google.firebase.firestore.DocumentSnapshot;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;

public class AddCustomerDialogFragment extends DialogFragment {
    private EditText etName, etPhone, etPhone2, etAddress, etDescription;
    private Button btnAdd, btnCancel, btnPickAvatar;
    private ImageView imgAvatar;
    private FirebaseHelper firebaseHelper;
    private OnCustomerAddedListener listener;
    private Uri selectedAvatarUri = null;
    private String uploadedAvatarUrl = null;
    private ActivityResultLauncher<Intent> imagePickerLauncher;
    private Uri cameraPhotoUri = null;
    private ActivityResultCallback<ActivityResult> activityResultCallback = null;


    private final String SUPABASE_URL = BuildConfig.SUPABASE_URL;
    private final String SUPABASE_ANON_KEY = BuildConfig.SUPABASE_ANON_KEY;
    private final String BUCKET = "uploads";
    private final String fileName = "customer_avatar_" + (System.currentTimeMillis() / 1000) + ".jpg";
    private final String uploadUrl = SUPABASE_URL + "/storage/v1/object/" + BUCKET + "/" + fileName;

    public interface OnCustomerAddedListener {
        void onCustomerAdded();
    }

    public void setOnCustomerAddedListener(OnCustomerAddedListener listener) {
        this.listener = listener;
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(Bundle savedInstanceState) {
        AlertDialog.Builder builder = new AlertDialog.Builder(requireActivity());

        View view = requireActivity().getLayoutInflater()
                .inflate(R.layout.dialog_add_customer, null);

        etName = view.findViewById(R.id.etName);
        etPhone = view.findViewById(R.id.etPhone);
        etPhone2 = view.findViewById(R.id.etPhone2);
        etAddress = view.findViewById(R.id.etAddress);
        etDescription = view.findViewById(R.id.etDescription);
        btnAdd = view.findViewById(R.id.btnAdd);
        btnCancel = view.findViewById(R.id.btnCancel);
        btnPickAvatar = view.findViewById(R.id.btnPickAvatar);
        imgAvatar = view.findViewById(R.id.imgAvatar);
        imagePickerLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (activityResultCallback != null) {
                        activityResultCallback.onActivityResult(result);
                    }
                });

        if (btnPickAvatar != null) {
            btnPickAvatar.setOnClickListener(v -> {
                openImagePicker(result -> {
                    if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null
                            && result.getData().getData() != null) {
                        selectedAvatarUri = result.getData().getData();
                        imgAvatar.setImageURI(selectedAvatarUri);
                        btnPickAvatar.setEnabled(false);
                        btnPickAvatar.setText(getString(R.string.uploading));
                        uploadImageToSupabase(selectedAvatarUri, new OnImageUploadListener() {
                            @Override
                            public void onSuccess(String url) {
                                requireActivity().runOnUiThread(() -> {
                                    uploadedAvatarUrl = url;
                                    btnPickAvatar.setEnabled(true);
                                    btnPickAvatar.setText(getString(R.string.choose_avatar_j));
                                    ToastUtils.showShort(getContext(), getString(R.string.upload_avatar_success));
                                });
                            }

                            @Override
                            public void onFailure(String error) {
                                requireActivity().runOnUiThread(() -> {
                                    btnPickAvatar.setEnabled(true);
                                    btnPickAvatar.setText(getString(R.string.choose_avatar_j));
                                    ToastUtils.showShort(getContext(), getString(R.string.upload_avatar_failed));
                                });
                            }
                        });
                    }
                });
            });
        }


        PreferencesHelper preferencesHelper = new PreferencesHelper(requireContext());
        firebaseHelper = new FirebaseHelper(preferencesHelper.getUserId());

        if (btnAdd != null) {
            btnAdd.setOnClickListener(v -> saveCustomer());
        }
        if (btnCancel != null) {
            btnCancel.setOnClickListener(v -> dismiss());
        }

        builder.setView(view);
        AlertDialog dialog = builder.create();

        if (dialog.getWindow() != null) {
            dialog.getWindow().setLayout(
                    (int) (getResources().getDisplayMetrics().widthPixels * 0.9),
                    ViewGroup.LayoutParams.WRAP_CONTENT);
        }

        return dialog;
    }

    private void saveCustomer() {
        String name = etName.getText().toString().trim();
        String phone = etPhone.getText().toString().trim();
        String address = etAddress.getText().toString().trim();
        String description = etDescription.getText().toString().trim();

        if (name.isEmpty()) {
            etName.setError(getString(R.string.please_enter_name));
            return;
        }
        if (phone.isEmpty()) {
            etPhone.setError(getString(R.string.please_enter_phone));
            return;
        }
        if (!phone.matches("^\\d{10}$")) {
            etPhone.setError(getString(R.string.phone_must_be_10_digits));
            etPhone.requestFocus();
            return;
        }

        String phone2 = etPhone2.getText().toString().trim();
        if (!phone2.isEmpty() && !phone2.matches("^\\d{10}$")) {
            etPhone2.setError(getString(R.string.phone_must_be_10_digits_2));
            etPhone2.requestFocus();
            return;
        }
        if (address.isEmpty()) {
            etAddress.setError(getString(R.string.please_enter_address));
            return;
        }
        if (description.isEmpty()) {
            etDescription.setError(getString(R.string.please_enter_description));
            return;
        }

        btnAdd.setEnabled(false);
        btnAdd.setText(getString(R.string.checking));
        firebaseHelper.getCustomers(querySnapshot -> {
            boolean existed = false;
            if (querySnapshot != null) {
                for (DocumentSnapshot doc : querySnapshot) {
                    Customer c = doc.toObject(Customer.class);
                    if (c != null) {
                        String existingP1 = c.getPhone();
                        String existingP2 = c.getPhone2();

                        // Kiểm tra nếu Số 1 mới trùng với bất kỳ số nào cũ
                        boolean matchP1 = (phone.equals(existingP1)
                                || (existingP2 != null && phone.equals(existingP2)));

                        // Kiểm tra nếu Số 2 mới trùng với bất kỳ số nào cũ
                        boolean matchP2 = (!phone2.isEmpty()
                                && (phone2.equals(existingP1) || (existingP2 != null && phone2.equals(existingP2))));

                        if (matchP1 || matchP2) {
                            existed = true;
                            break;
                        }
                    }
                }
            }
            if (existed) {
                ToastUtils.showLong(getContext(), getString(R.string.phone_already_saved));
                btnAdd.setEnabled(true);
                btnAdd.setText(getString(R.string.add_action_j));
            } else {
                btnAdd.setText(getString(R.string.saving));
                firebaseHelper.addCustomer(
                        name, phone, phone2, address, description, uploadedAvatarUrl,
                        (customerId) -> {
                            ToastUtils.showShort(getContext(), getString(R.string.add_success));
                            if (listener != null)
                                listener.onCustomerAdded();
                            dismiss();
                        },
                        error -> {
                            ToastUtils.showShort(getContext(), "❌ " + error);
                            btnAdd.setEnabled(true);
                            btnAdd.setText(getString(R.string.add_action_j));
                        });
            }
        }, error -> {
            ToastUtils.showShort(getContext(), "❌ " + error);
            btnAdd.setEnabled(true);
            btnAdd.setText(getString(R.string.add_action_j));
        });
    }

    private void uploadImageToSupabase(Uri uri, OnImageUploadListener listener) {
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
                public void onFailure(@NonNull okhttp3.Call call, IOException e) {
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
                        listener.onFailure("Upload failed: " + response.message() + ", body: " + errorBody);
                    }
                }
            });
        } catch (Exception e) {
            listener.onFailure(e.getMessage());
        }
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

    private interface OnImageUploadListener {
        void onSuccess(String url);

        void onFailure(String error);
    }
}