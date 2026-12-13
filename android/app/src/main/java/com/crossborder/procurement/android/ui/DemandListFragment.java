package com.crossborder.procurement.android.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.crossborder.procurement.android.R;
import com.crossborder.procurement.android.adapter.DemandAdapter;
import com.crossborder.procurement.android.data.ApiCallback;
import com.crossborder.procurement.android.data.ApiClient;
import com.crossborder.procurement.android.data.SessionManager;
import com.crossborder.procurement.android.databinding.FragmentDemandListBinding;
import com.crossborder.procurement.android.model.Models;
import com.crossborder.procurement.android.util.Fmt;
import com.crossborder.procurement.android.util.StatusText;
import com.google.android.material.chip.Chip;

import java.util.ArrayList;
import java.util.List;

public class DemandListFragment extends Fragment {

    private static final String[] STATUS_VALUES = {
            null, "SUBMITTED", "NEED_INFO", "PROCESSING", "QUOTED", "GROUP_INTENT",
            "INTENT_CONFIRMED", "FOLLOW_UP", "COMPLETED", "CANCELLED", "CLOSED_LOST"
    };

    private FragmentDemandListBinding binding;
    private DemandAdapter adapter;
    private String status;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentDemandListBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        adapter = new DemandAdapter(item -> {
            Intent intent = new Intent(requireContext(), DemandDetailActivity.class);
            intent.putExtra("demandId", item.id);
            startActivity(intent);
        });
        binding.recyclerView.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.recyclerView.setAdapter(adapter);
        binding.swipeRefresh.setOnRefreshListener(() -> load(false));
        binding.notificationButton.setOnClickListener(v -> {
            if (requireActivity() instanceof MainActivity) {
                ((MainActivity) requireActivity()).openNotifications();
            }
        });
        binding.searchBar.setOnClickListener(v -> openTab(R.id.nav_products));
        binding.promoButton.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), DemandCreateActivity.class)));
        binding.seeAllText.setOnClickListener(v -> resetStatusFilter());

        binding.dateText.setText(Fmt.today());
        bindGreeting();
        buildStatusChips();
        binding.homeScroll.setFocusableInTouchMode(true);
        binding.homeScroll.requestFocus();
        binding.homeScroll.post(() -> {
            binding.promoButton.clearFocus();
            binding.homeScroll.scrollTo(0, 0);
        });
        binding.homeScroll.postDelayed(() -> binding.homeScroll.scrollTo(0, 0), 600);
    }

    private void openTab(int itemId) {
        if (requireActivity() instanceof MainActivity) {
            ((MainActivity) requireActivity()).selectTab(itemId);
        }
    }

    private void bindGreeting() {
        Models.User user = SessionManager.get().getUser();
        Models.Customer customer = SessionManager.get().getCustomer();
        String name = null;
        if (customer != null && customer.contactName != null && !customer.contactName.isBlank()) {
            name = customer.contactName;
        }
        if (name == null && user != null) {
            if (user.displayName != null && !user.displayName.isBlank()) {
                name = user.displayName.split("\\s+")[0];
            } else {
                name = user.username;
            }
        }
        name = cleanDisplayName(name);
        if (name == null && user != null) {
            name = user.username;
        }
        if (name == null || name.isBlank()) {
            name = getString(R.string.app_name);
        }
        binding.greetingText.setText(R.string.home_good_morning);
        binding.homeTitle.setText(getString(R.string.home_hello, name));
    }

    /**
     * Legacy demo data was written through an ASCII-only path, so some rows carry
     * literal '?' placeholders where CJK characters used to be. Showing glyph
     * noise in the greeting is worse than falling back to the account name.
     * (The underlying row is repaired through PUT /api/auth/me; this guard only
     * protects the first frame on an un-repaired database.)
     */
    private String cleanDisplayName(String raw) {
        if (raw == null) {
            return null;
        }
        String cleaned = raw.replaceAll("\\s*\\?{2,}\\s*$", "").trim();
        return cleaned.isEmpty() ? null : cleaned;
    }

    private void resetStatusFilter() {
        if (binding.statusChips.getChildCount() == 0) {
            return;
        }
        android.view.View first = binding.statusChips.getChildAt(0);
        if (first instanceof Chip) {
            ((Chip) first).setChecked(true);
        }
    }

    private void buildStatusChips() {
        List<String> labels = new ArrayList<>();
        labels.add(getString(R.string.all_status));
        for (int i = 1; i < STATUS_VALUES.length; i++) {
            labels.add(StatusText.of(requireContext(), STATUS_VALUES[i]));
        }
        for (int i = 0; i < labels.size(); i++) {
            Chip chip = new Chip(requireContext());
            chip.setText(labels.get(i));
            chip.setCheckable(true);
            chip.setChecked(i == 0);
            chip.setId(View.generateViewId());
            chip.setTag(i);
            chip.setChipBackgroundColor(ContextCompat.getColorStateList(requireContext(), R.color.home_chip_bg));
            chip.setTextColor(ContextCompat.getColorStateList(requireContext(), R.color.home_chip_text));
            chip.setChipStrokeColorResource(R.color.home_line);
            chip.setChipStrokeWidth(getResources().getDisplayMetrics().density);
            chip.setChipCornerRadius(getResources().getDimension(R.dimen.radius_field));
            chip.setCheckedIconVisible(false);
            chip.setEnsureMinTouchTargetSize(true);
            chip.setFocusable(false);
            chip.setFocusableInTouchMode(false);
            chip.setTextSize(12.5f);
            binding.statusChips.addView(chip);
        }
        binding.statusChips.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) {
                return;
            }
            Chip selected = group.findViewById(checkedIds.get(0));
            if (selected == null || !(selected.getTag() instanceof Integer)) {
                return;
            }
            status = STATUS_VALUES[(Integer) selected.getTag()];
            load(false);
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        load(false);
    }

    private void load(boolean fromPull) {
        binding.emptyState.setVisibility(View.GONE);
        ApiClient.api().demands(status, 0, 50)
                .enqueue(new ApiCallback<Models.Page<Models.DemandSummary>>(requireContext()) {
                    @Override
                    public void onSuccess(Models.Page<Models.DemandSummary> data) {
                        if (binding == null) {
                            return;
                        }
                        binding.swipeRefresh.setRefreshing(false);
                        List<Models.DemandSummary> items = data == null || data.items == null
                                ? java.util.Collections.emptyList() : data.items;
                        adapter.submit(items);
                        updateLedger(items);
                        binding.emptyState.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
                    }

                    @Override
                    public void onError(String message) {
                        if (binding == null) {
                            return;
                        }
                        binding.swipeRefresh.setRefreshing(false);
                        super.onError(message);
                    }
                });
    }

    /**
     * The folio ledger is derived from the loaded page; no API contract change.
     * "Active" excludes closed states, "quoted" counts rows with a quotation,
     * "group" counts group intents.
     */
    private void updateLedger(List<Models.DemandSummary> items) {
        int active = 0;
        int quoted = 0;
        int group = 0;
        if (items != null) {
            for (Models.DemandSummary item : items) {
                String s = item.status;
                boolean closed = "COMPLETED".equals(s) || "CANCELLED".equals(s)
                        || "CLOSED_LOST".equals(s);
                if (s != null && !closed) {
                    active++;
                }
                if (item.quoteId != null || "QUOTED".equals(s)) {
                    quoted++;
                }
                if ("GROUP_INTENT".equals(s)) {
                    group++;
                }
            }
        }
        binding.activeCountText.setText(Fmt.count(active));
        binding.quotedCountText.setText(Fmt.count(quoted));
        binding.groupCountText.setText(Fmt.count(group));
        int percent = active == 0 ? 0 : Math.round(quoted * 100f / active);
        binding.quoteProgress.setProgressCompat(percent, true);
        binding.quoteProgressText.setText(getString(R.string.home_quote_progress, percent));
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
