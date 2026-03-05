package com.example.customer_ledger_app.fragment;

import android.annotation.SuppressLint;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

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
    private static final String[] SORT_OPTIONS = {
            "Mới nhất",
            "Cũ nhất",
            "Sắp hết hạn"
    };

    private FirebaseHelper firebaseHelper;
    private final Map<String, String> customerNameMap = new HashMap<>();
    private final Map<String, String> customerPhoneMap = new HashMap<>();

    // Danh sách customers để dùng trong dialog
    private final List<Customer> customerList = new ArrayList<>();
    private final List<String> customerIds = new ArrayList<>();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_warranties, container, false);

        rvAllWarranties = view.findViewById(R.id.rvAllWarranties);
        tvEmpty = view.findViewById(R.id.tvWarrantyEmpty);
        tvActiveCount = view.findViewById(R.id.tvActiveCount);
        tvExpiringSoonCount = view.findViewById(R.id.tvExpiringSoonCount);
        tvExpiredCount = view.findViewById(R.id.tvExpiredCount);
        etSearch = view.findViewById(R.id.etWarrantySearch);
        fabAddWarranty = view.findViewById(R.id.fabAddWarranty);
        btnSortWarranty = view.findViewById(R.id.btnSortWarranty);

        PreferencesHelper prefs = new PreferencesHelper(requireContext());
        firebaseHelper = new FirebaseHelper(prefs.getUserId());

        adapter = new WarrantiesGlobalAdapter(customerNameMap, customerPhoneMap);
        rvAllWarranties.setLayoutManager(new LinearLayoutManager(requireContext()));
        rvAllWarranties.setAdapter(adapter);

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
                ToastUtils.showShort(getContext(), "Đang tải danh sách khách hàng...");
            } else {
                showCreateWarrantyDialog();
            }
        });

        btnSortWarranty.setOnClickListener(v -> {
            new AlertDialog.Builder(requireContext())
                    .setTitle("Sắp xếp theo")
                    .setSingleChoiceItems(SORT_OPTIONS, sortMode, (dialog, which) -> {
                        sortMode = which;
                        dialog.dismiss();
                        applySort();
                    })
                    .setNegativeButton("Hủy", null)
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

    @SuppressLint("NotifyDataSetChanged")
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

    @SuppressLint("NotifyDataSetChanged")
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

    /** 0 = sắp hết hạn (ưu tiên cao), 1 = còn hạn, 2 = hết hạn */
    private int getStatusOrder(long endDate, long now) {
        long diff = endDate - now;
        if (diff < 0)
            return 2;
        if (diff <= 7 * 24 * 3600)
            return 0;
        return 1;
    }

    @SuppressLint("SimpleDateFormat")
    private void showCreateWarrantyDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(requireContext());
        LayoutInflater inflater = requireActivity().getLayoutInflater();
        View dialogView = inflater.inflate(R.layout.dialog_create_warranty_global, null);

        EditText etSelectCustomer = dialogView.findViewById(R.id.etSelectCustomer);
        EditText etProductName = dialogView.findViewById(R.id.etGlobalProductName);
        EditText etDesc = dialogView.findViewById(R.id.etGlobalWarrantyDescription);
        EditText etStartDate = dialogView.findViewById(R.id.etGlobalWarrantyStartDate);
        EditText etEndDate = dialogView.findViewById(R.id.etGlobalWarrantyEndDate);
        Button btnSave = dialogView.findViewById(R.id.btnGlobalSaveWarranty);
        Button btnCancel = dialogView.findViewById(R.id.btnGlobalCancelWarranty);

        // Danh sách tên hiển thị
        List<String> customerDisplayNames = new ArrayList<>();
        for (Customer c : customerList) {
            String phone = c.getPhone() != null && !c.getPhone().isEmpty() ? " (" + c.getPhone() + ")" : "";
            customerDisplayNames.add((c.getName() != null ? c.getName() : "Không tên") + phone);
        }
        final int[] selectedIndex = { -1 };

        etSelectCustomer.setOnClickListener(v -> {
            String[] items = customerDisplayNames.toArray(new String[0]);
            new AlertDialog.Builder(requireContext())
                    .setTitle("Chọn khách hàng")
                    .setSingleChoiceItems(items, selectedIndex[0], (d, which) -> {
                        selectedIndex[0] = which;
                        etSelectCustomer.setText(items[which]);
                        d.dismiss();
                    })
                    .setNegativeButton("Hủy", null)
                    .show();
        });

        // Mặc định ngày hôm nay và 1 năm sau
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

        builder.setView(dialogView);
        AlertDialog dialog = builder.create();

        btnCancel.setOnClickListener(v -> dialog.dismiss());

        btnSave.setOnClickListener(v -> {
            if (selectedIndex[0] < 0 || selectedIndex[0] >= customerIds.size()) {
                ToastUtils.showShort(getContext(), "Vui lòng chọn khách hàng");
                return;
            }
            String selectedCustomerId = customerIds.get(selectedIndex[0]);

            String productName = etProductName.getText().toString().trim();
            if (productName.isEmpty()) {
                etProductName.setError("Vui lòng nhập tên sản phẩm");
                return;
            }

            Warranty warranty = new Warranty();
            warranty.setCustomer_id(selectedCustomerId);
            warranty.setProduct_name(productName);
            warranty.setDescription(etDesc.getText().toString().trim());
            warranty.setStart_date(startSeconds[0]);
            warranty.setEnd_date(endSeconds[0]);

            firebaseHelper.addWarranty(warranty,
                    () -> {
                        ToastUtils.showShort(getContext(), "Đã tạo phiếu bảo hành");
                        loadAllWarranties();
                        dialog.dismiss();
                    },
                    error -> ToastUtils.showShort(getContext(), "Lỗi: " + error));
        });

        dialog.show();
    }

    @SuppressLint("SetTextI18n")
    private void updateStats() {
        tvActiveCount.setText(String.valueOf(adapter.countActive()));
        tvExpiringSoonCount.setText(String.valueOf(adapter.countExpiringSoon()));
        tvExpiredCount.setText(String.valueOf(adapter.countExpired()));
    }

    private void updateEmptyState() {
        tvEmpty.setVisibility(adapter.getItemCount() == 0 ? View.VISIBLE : View.GONE);
    }
}
