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
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.crossborder.procurement.android.R;
import com.crossborder.procurement.android.adapter.GroupAdapter;
import com.crossborder.procurement.android.data.ApiCallback;
import com.crossborder.procurement.android.data.ApiClient;
import com.crossborder.procurement.android.databinding.FragmentGroupListBinding;
import com.crossborder.procurement.android.model.Models;
import com.crossborder.procurement.android.util.StatusText;

import java.util.ArrayList;
import java.util.List;

public class GroupListFragment extends Fragment {

    private static final String[] STATUS_VALUES = {
            null, "RECRUITING", "CLOSED_PENDING_VERIFICATION", "FORMED", "FAILED", "CANCELLED"
    };

    private FragmentGroupListBinding binding;
    private GroupAdapter adapter;
    private String status;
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
        ApiClient.api().groupBuys(status, 0, 50)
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
