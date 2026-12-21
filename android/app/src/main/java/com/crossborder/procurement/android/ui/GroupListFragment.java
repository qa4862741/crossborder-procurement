package com.crossborder.procurement.android.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.crossborder.procurement.android.R;
import com.crossborder.procurement.android.adapter.GroupAdapter;
import com.crossborder.procurement.android.data.ApiCallback;
import com.crossborder.procurement.android.data.ApiClient;
import com.crossborder.procurement.android.databinding.FragmentGroupListBinding;
import com.crossborder.procurement.android.model.Models;
import com.crossborder.procurement.android.util.StatusText;
import com.google.android.material.chip.Chip;

import java.util.ArrayList;
import java.util.List;

public class GroupListFragment extends Fragment {

    private static final String[] STATUS_VALUES = {
            null, "RECRUITING", "CLOSED_PENDING_VERIFICATION", "FORMED", "FAILED", "CANCELLED"
    };
    private static final String[] SCOPE_VALUES = {null, "DOMESTIC", "OVERSEAS"};

    private FragmentGroupListBinding binding;
    private GroupAdapter adapter;
    private String status;
    private String scope;
    private boolean firstLoad = true;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentGroupListBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        adapter = new GroupAdapter(item -> {
            Intent intent = new Intent(requireContext(), GroupDetailActivity.class);
            intent.putExtra("groupId", item.id);
            startActivity(intent);
        });
        binding.recyclerView.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.recyclerView.setAdapter(adapter);
        binding.swipeRefresh.setOnRefreshListener(() -> load(false));

        List<String> labels = new ArrayList<>();
        labels.add(getString(R.string.all_status));
        for (int i = 1; i < STATUS_VALUES.length; i++) {
            labels.add(StatusText.of(requireContext(), STATUS_VALUES[i]));
        }
        ArrayAdapter<String> spinnerAdapter = new ArrayAdapter<>(requireContext(),
                android.R.layout.simple_spinner_item, labels);
        spinnerAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        binding.statusSpinner.setAdapter(spinnerAdapter);
        binding.statusSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View selected, int position, long id) {
                status = STATUS_VALUES[position];
                load(false);
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        String[] scopeLabels = {
                getString(R.string.group_scope_all),
                getString(R.string.group_scope_domestic),
                getString(R.string.group_scope_overseas)
        };
        binding.scopeChips.removeAllViews();
        for (int i = 0; i < SCOPE_VALUES.length; i++) {
            Chip chip = new Chip(requireContext());
            chip.setText(scopeLabels[i]);
            chip.setCheckable(true);
            chip.setChecked(i == 0);
            chip.setId(View.generateViewId());
            chip.setTag(i);
            chip.setChipBackgroundColor(ContextCompat.getColorStateList(
                    requireContext(), R.color.chip_bg));
            chip.setTextColor(ContextCompat.getColorStateList(
                    requireContext(), R.color.chip_text));
            chip.setChipStrokeColorResource(R.color.line);
            chip.setChipStrokeWidth(getResources().getDisplayMetrics().density);
            chip.setChipCornerRadius(getResources().getDimension(R.dimen.radius_field));
            chip.setCheckedIconVisible(false);
            chip.setEnsureMinTouchTargetSize(true);
            chip.setTextSize(12.5f);
            binding.scopeChips.addView(chip);
        }
        binding.scopeChips.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) {
                return;
            }
            Chip selected = group.findViewById(checkedIds.get(0));
            if (selected == null || !(selected.getTag() instanceof Integer)) {
                return;
            }
            scope = SCOPE_VALUES[(Integer) selected.getTag()];
            load(false);
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        if (!firstLoad) {
            load(false);
        }
        firstLoad = false;
    }

    private void load(boolean fromPull) {
        if (!fromPull) {
            binding.progress.setVisibility(View.VISIBLE);
        }
        ApiClient.api().groupBuys(status, scope, 0, 50)
                .enqueue(new ApiCallback<Models.Page<Models.GroupSummary>>(requireContext()) {
                    @Override
                    public void onSuccess(Models.Page<Models.GroupSummary> data) {
                        if (binding == null) {
                            return;
                        }
                        binding.progress.setVisibility(View.GONE);
                        binding.swipeRefresh.setRefreshing(false);
                        List<Models.GroupSummary> items = data == null || data.items == null
                                ? java.util.Collections.emptyList() : data.items;
                        adapter.submit(items);
                        binding.emptyState.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
                    }

                    @Override
                    public void onError(String message) {
                        if (binding == null) {
                            return;
                        }
                        binding.progress.setVisibility(View.GONE);
                        binding.swipeRefresh.setRefreshing(false);
                        super.onError(message);
                    }
                });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
