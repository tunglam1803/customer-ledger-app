package com.example.customer_ledger_app.fragment;

import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.graphics.Color;
import android.os.Bundle;
import androidx.core.util.Pair;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.customer_ledger_app.R;
import com.example.customer_ledger_app.ToastUtils;
import com.example.customer_ledger_app.helpers.FirebaseHelper;
import com.example.customer_ledger_app.helpers.PreferencesHelper;
import com.example.customer_ledger_app.models.Customer;
import com.example.customer_ledger_app.models.Debt;
import com.example.customer_ledger_app.models.Payment;
import com.github.mikephil.charting.charts.BarChart;
import com.github.mikephil.charting.charts.PieChart;
import com.github.mikephil.charting.components.Legend;
import com.github.mikephil.charting.components.XAxis;
import com.github.mikephil.charting.data.BarData;
import com.github.mikephil.charting.data.BarDataSet;
import com.github.mikephil.charting.data.BarEntry;
import com.github.mikephil.charting.data.PieData;
import com.github.mikephil.charting.data.PieDataSet;
import com.github.mikephil.charting.data.PieEntry;
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter;
import com.github.mikephil.charting.formatter.PercentFormatter;
import com.google.android.material.chip.ChipGroup;
import com.google.firebase.firestore.DocumentSnapshot;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

public class StatisticsFragment extends Fragment {

    // Views
    private TextView tvStatTotalDebt, tvStatTotalPaid, tvStatRemaining;
    private TextView tvNoDebtors, tvNoMonthly, tvDateRangeLabel;
    private ChipGroup chipGroupFilter;
    private RecyclerView rvTopDebtors;
    private PieChart pieChart;
    private BarChart barChart;

    // Data
    private FirebaseHelper firebaseHelper;
    private final List<Debt> allDebts = new ArrayList<>();
    private final List<Payment> allPayments = new ArrayList<>();
    private final Map<String, Customer> customerMap = new HashMap<>();

    // Filter
    private Long filterStart = null;
    private Long filterEnd = null;

    // Adapter
    private TopDebtorAdapter topDebtorAdapter;

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_statistics, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        PreferencesHelper prefs = new PreferencesHelper(requireContext());
        firebaseHelper = new FirebaseHelper(prefs.getUserId());

        initViews(view);
        setupFilterChips();
        loadAllData();
    }

    private void initViews(View view) {
        view.findViewById(R.id.btnBack).setOnClickListener(v -> requireActivity().onBackPressed());

        tvStatTotalDebt = view.findViewById(R.id.tvStatTotalDebt);
        tvStatTotalPaid = view.findViewById(R.id.tvStatTotalPaid);
        tvStatRemaining = view.findViewById(R.id.tvStatRemaining);
        tvNoDebtors = view.findViewById(R.id.tvNoDebtors);
        tvNoMonthly = view.findViewById(R.id.tvNoMonthly);
        tvDateRangeLabel = view.findViewById(R.id.tvDateRangeLabel);
        chipGroupFilter = view.findViewById(R.id.chipGroupFilter);
        pieChart = view.findViewById(R.id.pieChart);
        barChart = view.findViewById(R.id.barChart);

        // Nhấn vào dòng ngày → mở lại dialog chọn ngày
        tvDateRangeLabel.setOnClickListener(v -> showDateRangePicker());

        // Nhấn lại chip "Tuỳ chọn" khi đang chọn → vẫn mở dialog
        view.findViewById(R.id.chipCustom).setOnClickListener(v -> {
            if (chipGroupFilter.getCheckedChipId() == R.id.chipCustom) {
                showDateRangePicker();
            }
        });

        rvTopDebtors = view.findViewById(R.id.rvTopDebtors);
        rvTopDebtors.setLayoutManager(new LinearLayoutManager(requireContext()));
        topDebtorAdapter = new TopDebtorAdapter();
        rvTopDebtors.setAdapter(topDebtorAdapter);

        setupPieChart();
        setupBarChart();
    }

    // ===== CHART SETUP =====

    private boolean isDarkMode() {
        int nightModeFlags = requireContext().getResources().getConfiguration().uiMode
                & android.content.res.Configuration.UI_MODE_NIGHT_MASK;
        return nightModeFlags == android.content.res.Configuration.UI_MODE_NIGHT_YES;
    }

    private int textColor() {
        return isDarkMode() ? Color.parseColor("#E0E0E0") : Color.parseColor("#212121");
    }

    private void setupPieChart() {
        pieChart.setUsePercentValues(true);
        pieChart.getDescription().setEnabled(false);
        pieChart.setDrawHoleEnabled(true);
        pieChart.setHoleRadius(55f);
        pieChart.setTransparentCircleRadius(60f);
        pieChart.setHoleColor(Color.TRANSPARENT);
        pieChart.setDrawEntryLabels(false);
        pieChart.setRotationEnabled(false);
        pieChart.setHighlightPerTapEnabled(false);
        pieChart.setExtraOffsets(8f, 8f, 8f, 8f);

        Legend legend = pieChart.getLegend();
        legend.setTextColor(textColor());
        legend.setTextSize(12f);
        legend.setFormSize(12f);
        legend.setXEntrySpace(16f);
        legend.setHorizontalAlignment(Legend.LegendHorizontalAlignment.CENTER);
        legend.setVerticalAlignment(Legend.LegendVerticalAlignment.BOTTOM);
        legend.setOrientation(Legend.LegendOrientation.HORIZONTAL);
        legend.setDrawInside(false);
    }

    private void setupBarChart() {
        barChart.getDescription().setEnabled(false);
        barChart.setDrawGridBackground(false);
        barChart.setDrawBarShadow(false);
        barChart.setPinchZoom(false);
        barChart.setDoubleTapToZoomEnabled(false);
        barChart.setScaleEnabled(false);
        barChart.setExtraBottomOffset(8f);
        barChart.setExtraTopOffset(8f);
        barChart.getLegend().setTextColor(textColor());
        barChart.getLegend().setTextSize(11f);
        barChart.getAxisRight().setEnabled(false);
        barChart.getAxisLeft().setTextColor(textColor());
        barChart.getAxisLeft().setGridColor(isDarkMode() ? Color.parseColor("#333333") : Color.parseColor("#EEEEEE"));
        barChart.getAxisLeft().setAxisMinimum(0f);
        barChart.getAxisLeft().setValueFormatter(new com.github.mikephil.charting.formatter.LargeValueFormatter());
        barChart.getXAxis().setPosition(XAxis.XAxisPosition.BOTTOM);
        barChart.getXAxis().setTextColor(textColor());
        barChart.getXAxis().setGridColor(Color.TRANSPARENT);
        barChart.getXAxis().setGranularity(1f);
    }

    private void updatePieChart(long totalPaid, long remaining) {
        if (totalPaid <= 0 && remaining <= 0) {
            pieChart.setVisibility(View.GONE);
            return;
        }
        pieChart.setVisibility(View.VISIBLE);

        List<PieEntry> entries = new ArrayList<>();
        if (totalPaid > 0)
            entries.add(new PieEntry(totalPaid, getString(R.string.stats_total_paid)));
        if (remaining > 0)
            entries.add(new PieEntry(remaining, getString(R.string.stats_remaining)));

        int colorPaid = isDarkMode() ? Color.parseColor("#81C784") : Color.parseColor("#2E7D32");
        int colorRemaining = isDarkMode() ? Color.parseColor("#EF9A9A") : Color.parseColor("#C62828");

        PieDataSet dataSet = new PieDataSet(entries, "");
        dataSet.setColors(colorPaid, colorRemaining);
        dataSet.setSliceSpace(3f);
        dataSet.setSelectionShift(5f);

        PieData pieData = new PieData(dataSet);
        pieData.setValueFormatter(new PercentFormatter(pieChart));
        pieData.setValueTextSize(13f);
        pieData.setValueTextColor(Color.WHITE);

        pieChart.setData(pieData);
        pieChart.setCenterText(getString(R.string.stats_chart_ratio));
        pieChart.setCenterTextSize(12f);
        pieChart.setCenterTextColor(textColor());
        pieChart.invalidate();
        pieChart.animateY(600);
    }

    private void updateBarChart(TreeMap<String, long[]> monthlyMap) {
        if (monthlyMap.isEmpty()) {
            barChart.setVisibility(View.GONE);
            tvNoMonthly.setVisibility(View.VISIBLE);
            return;
        }

        barChart.setVisibility(View.VISIBLE);
        tvNoMonthly.setVisibility(View.GONE);

        List<BarEntry> debtEntries = new ArrayList<>();
        List<BarEntry> paidEntries = new ArrayList<>();
        List<String> labels = new ArrayList<>();

        // Lấy tối đa 6 tháng, đảo lại để cũ → mới (trái → phải)
        List<Map.Entry<String, long[]>> entries = new ArrayList<>(monthlyMap.entrySet());
        Collections.reverse(entries);
        if (entries.size() > 6)
            entries = entries.subList(entries.size() - 6, entries.size());

        SimpleDateFormat inFmt = new SimpleDateFormat("yyyy-MM", Locale.getDefault());
        SimpleDateFormat outFmt = new SimpleDateFormat("MM/yy", Locale.getDefault());

        for (int i = 0; i < entries.size(); i++) {
            Map.Entry<String, long[]> e = entries.get(i);
            debtEntries.add(new BarEntry(i, e.getValue()[0]));
            paidEntries.add(new BarEntry(i, e.getValue()[1]));
            try {
                Date d = inFmt.parse(e.getKey());
                labels.add(outFmt.format(d));
            } catch (Exception ex) {
                labels.add(e.getKey());
            }
        }

        int colorDebt = isDarkMode() ? Color.parseColor("#FFB74D") : Color.parseColor("#E65100");
        int colorPaid = isDarkMode() ? Color.parseColor("#81C784") : Color.parseColor("#2E7D32");

        BarDataSet debtSet = new BarDataSet(debtEntries, getString(R.string.stats_debt_label));
        debtSet.setColor(colorDebt);
        debtSet.setDrawValues(false);

        BarDataSet paidSet = new BarDataSet(paidEntries, getString(R.string.stats_paid_label));
        paidSet.setColor(colorPaid);
        paidSet.setDrawValues(false);

        BarData barData = new BarData(debtSet, paidSet);
        float groupSpace = 0.2f;
        float barSpace = 0.02f;
        float barWidth = 0.38f;
        barData.setBarWidth(barWidth);

        barChart.setData(barData);
        barChart.getXAxis().setValueFormatter(new IndexAxisValueFormatter(labels));
        barChart.getXAxis().setLabelCount(labels.size());
        barChart.groupBars(0f, groupSpace, barSpace);
        barChart.getXAxis().setAxisMinimum(0f);
        barChart.getXAxis()
                .setAxisMaximum(0f + barChart.getBarData().getGroupWidth(groupSpace, barSpace) * labels.size());
        barChart.invalidate();
        barChart.animateY(600);
    }

    // ===== FILTER LOGIC =====

    private void setupFilterChips() {
        chipGroupFilter.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty())
                return;
            int id = checkedIds.get(0);

            tvDateRangeLabel.setVisibility(View.GONE);

            if (id == R.id.chipAll) {
                filterStart = null;
                filterEnd = null;
                processData();
            } else if (id == R.id.chipThisMonth) {
                Calendar cal = Calendar.getInstance();
                cal.set(Calendar.DAY_OF_MONTH, 1);
                cal.set(Calendar.HOUR_OF_DAY, 0);
                cal.set(Calendar.MINUTE, 0);
                cal.set(Calendar.SECOND, 0);
                filterStart = cal.getTimeInMillis() / 1000L;
                cal.add(Calendar.MONTH, 1);
                cal.add(Calendar.SECOND, -1);
                filterEnd = cal.getTimeInMillis() / 1000L;
                processData();
            } else if (id == R.id.chipLastMonth) {
                Calendar cal = Calendar.getInstance();
                cal.add(Calendar.MONTH, -1);
                cal.set(Calendar.DAY_OF_MONTH, 1);
                cal.set(Calendar.HOUR_OF_DAY, 0);
                cal.set(Calendar.MINUTE, 0);
                cal.set(Calendar.SECOND, 0);
                filterStart = cal.getTimeInMillis() / 1000L;
                cal.add(Calendar.MONTH, 1);
                cal.add(Calendar.SECOND, -1);
                filterEnd = cal.getTimeInMillis() / 1000L;
                processData();
            } else if (id == R.id.chipCustom) {
                showDateRangePicker();
            }
        });
    }

    private void showDateRangePicker() {
        AlertDialog.Builder builder = new AlertDialog.Builder(requireContext());
        View dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_date_range, null);

        android.widget.EditText etFromDate = dialogView.findViewById(R.id.etFromDate);
        android.widget.EditText etToDate = dialogView.findViewById(R.id.etToDate);

        SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
        Calendar calFrom = Calendar.getInstance();
        Calendar calTo = Calendar.getInstance();

        calFrom.set(Calendar.DAY_OF_MONTH, 1);
        etFromDate.setText(sdf.format(calFrom.getTime()));
        etToDate.setText(sdf.format(calTo.getTime()));

        final long[] fromSeconds = { calFrom.getTimeInMillis() / 1000L };
        final long[] toSeconds = { calTo.getTimeInMillis() / 1000L };

        etFromDate.setOnClickListener(v -> {
            Calendar c = Calendar.getInstance();
            c.setTimeInMillis(fromSeconds[0] * 1000L);
            new DatePickerDialog(requireContext(), (view, year, month, day) -> {
                c.set(year, month, day, 0, 0, 0);
                fromSeconds[0] = c.getTimeInMillis() / 1000L;
                etFromDate.setText(sdf.format(c.getTime()));
            }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show();
        });

        etToDate.setOnClickListener(v -> {
            Calendar c = Calendar.getInstance();
            c.setTimeInMillis(toSeconds[0] * 1000L);
            new DatePickerDialog(requireContext(), (view, year, month, day) -> {
                c.set(year, month, day, 23, 59, 59);
                toSeconds[0] = c.getTimeInMillis() / 1000L;
                etToDate.setText(sdf.format(c.getTime()));
            }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show();
        });

        builder.setView(dialogView);
        builder.setTitle(getString(R.string.stats_select_date_range));
        builder.setPositiveButton(getString(R.string.stats_filter_apply), (dialog, which) -> {
            filterStart = fromSeconds[0];
            filterEnd = toSeconds[0];
            String label = etFromDate.getText().toString() + " - " + etToDate.getText().toString();
            tvDateRangeLabel.setText(label);
            tvDateRangeLabel.setVisibility(View.VISIBLE);
            processData();
        });
        builder.setNegativeButton(getString(R.string.cancel), (dialog, which) -> {
            chipGroupFilter.check(R.id.chipAll);
        });
        builder.show();
    }

    // ===== DATA LOADING =====

    private void loadAllData() {
        firebaseHelper.getCustomers(customersSnap -> {
            customerMap.clear();
            for (DocumentSnapshot doc : customersSnap) {
                Customer c = doc.toObject(Customer.class);
                if (c != null) {
                    c.id = doc.getId();
                    customerMap.put(c.id, c);
                }
            }
            firebaseHelper.getAllDebts(debtsSnap -> {
                allDebts.clear();
                for (DocumentSnapshot doc : debtsSnap) {
                    Debt d = doc.toObject(Debt.class);
                    if (d != null) {
                        d.setId(doc.getId());
                        allDebts.add(d);
                    }
                }
                firebaseHelper.getAllPayments(paymentsSnap -> {
                    allPayments.clear();
                    for (DocumentSnapshot doc : paymentsSnap) {
                        Payment p = doc.toObject(Payment.class);
                        if (p != null) {
                            p.setId(doc.getId());
                            allPayments.add(p);
                        }
                    }
                    processData();
                }, e -> showError(getString(R.string.fetch_payments_error) + e));
            }, e -> showError(getString(R.string.fetch_debts_error) + e));
        }, e -> showError(getString(R.string.fetch_customers_error_j) + e));
    }

    private void showError(String msg) {
        if (getContext() != null)
            ToastUtils.showShort(requireContext(), msg);
    }

    // ===== DATA PROCESSING =====

    private void processData() {
        long totalDebt = 0;
        long totalPaid = 0;

        Map<String, Long> debtByCustomer = new HashMap<>();
        Map<String, Long> paidByCustomer = new HashMap<>();
        TreeMap<String, long[]> monthlyMap = new TreeMap<>(Collections.reverseOrder());
        SimpleDateFormat monthFmt = new SimpleDateFormat("yyyy-MM", Locale.getDefault());

        for (Debt d : allDebts) {
            long ts = d.getCreated_at();
            if (!isInRange(ts))
                continue;
            totalDebt += d.getAmount();
            String cid = d.getCustomer_id();
            if (cid != null)
                debtByCustomer.put(cid, debtByCustomer.getOrDefault(cid, 0L) + d.getAmount());
            String key = monthFmt.format(new Date(ts * 1000L));
            long[] m = monthlyMap.getOrDefault(key, new long[] { 0, 0 });
            m[0] += d.getAmount();
            monthlyMap.put(key, m);
        }

        for (Payment p : allPayments) {
            long ts = p.getPaidDate();
            if (!isInRange(ts))
                continue;
            totalPaid += p.getAmount();
            String cid = p.getCustomerId();
            if (cid != null)
                paidByCustomer.put(cid, paidByCustomer.getOrDefault(cid, 0L) + p.getAmount());
            String key = monthFmt.format(new Date(ts * 1000L));
            long[] m = monthlyMap.getOrDefault(key, new long[] { 0, 0 });
            m[1] += p.getAmount();
            monthlyMap.put(key, m);
        }

        long remaining = totalDebt - totalPaid;
        tvStatTotalDebt.setText(formatCurrency(totalDebt));
        tvStatTotalPaid.setText(formatCurrency(totalPaid));
        tvStatRemaining.setText(formatCurrency(remaining));

        // Charts
        updatePieChart(totalPaid, remaining > 0 ? remaining : 0);
        updateBarChart(monthlyMap);

        // Top debtors
        Map<String, Long> remainByCustomer = new HashMap<>();
        for (String cid : debtByCustomer.keySet()) {
            long rem = debtByCustomer.getOrDefault(cid, 0L) - paidByCustomer.getOrDefault(cid, 0L);
            if (rem > 0)
                remainByCustomer.put(cid, rem);
        }
        List<Map.Entry<String, Long>> sorted = new ArrayList<>(remainByCustomer.entrySet());
        sorted.sort((a, b) -> Long.compare(b.getValue(), a.getValue()));

        List<TopDebtorItem> topList = new ArrayList<>();
        for (int i = 0; i < Math.min(5, sorted.size()); i++) {
            Customer c = customerMap.get(sorted.get(i).getKey());
            if (c != null)
                topList.add(new TopDebtorItem(i + 1, c.name, c.phone, sorted.get(i).getValue()));
        }
        topDebtorAdapter.setData(topList);
        tvNoDebtors.setVisibility(topList.isEmpty() ? View.VISIBLE : View.GONE);
        rvTopDebtors.setVisibility(topList.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private boolean isInRange(long ts) {
        if (filterStart == null || filterEnd == null)
            return true;
        return ts >= filterStart && ts <= filterEnd;
    }

    private static String formatCurrency(long amount) {
        return String.format(Locale.getDefault(), "%,dđ", amount);
    }

    // ===== INNER CLASSES =====

    private static class TopDebtorItem {
        final int rank;
        final String name, phone;
        final long debt;

        TopDebtorItem(int rank, String name, String phone, long debt) {
            this.rank = rank;
            this.name = name;
            this.phone = phone;
            this.debt = debt;
        }
    }

    private class TopDebtorAdapter extends RecyclerView.Adapter<TopDebtorAdapter.VH> {
        private final List<TopDebtorItem> items = new ArrayList<>();

        void setData(List<TopDebtorItem> newItems) {
            items.clear();
            items.addAll(newItems);
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_top_debtor, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int pos) {
            TopDebtorItem item = items.get(pos);
            h.tvRank.setText(String.valueOf(item.rank));
            h.tvName.setText(item.name != null ? item.name : "");
            h.tvPhone.setText(item.phone != null ? item.phone : "");
            h.tvDebt.setText(formatCurrency(item.debt));
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        class VH extends RecyclerView.ViewHolder {
            TextView tvRank, tvName, tvPhone, tvDebt;

            VH(View v) {
                super(v);
                tvRank = v.findViewById(R.id.tvRank);
                tvName = v.findViewById(R.id.tvCustomerName);
                tvPhone = v.findViewById(R.id.tvPhone);
                tvDebt = v.findViewById(R.id.tvDebtAmount);
            }
        }
    }
}
