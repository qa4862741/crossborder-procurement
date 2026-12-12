package com.crossborder.procurement.android.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.crossborder.procurement.android.adapter.DemandAdapter;
import com.crossborder.procurement.android.data.ApiCallback;
import com.crossborder.procurement.android.data.ApiClient;
import com.crossborder.procurement.android.databinding.FragmentQuotesBinding;
import com.crossborder.procurement.android.model.Models;

import java.util.ArrayList;
import java.util.List;

public class QuotesFragment extends Fragment {

    private FragmentQuotesBinding binding;
    private DemandAdapter adapter;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentQuotesBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        adapter = new DemandAdapter(item -> {
            if (item.quoteId == null) {
                return;
            }
            Intent intent = new Intent(requireContext(), QuoteActivity.class);
            intent.putExtra("quoteId", item.quoteId);
            startActivity(intent);
        });
        binding.recyclerView.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.recyclerView.setAdapter(adapter);
        binding.swipeRefresh.setOnRefreshListener(this::load);
    }

    @Override
    public void onResume() {
        super.onResume();
        load();
    }

    private void load() {
        if (binding == null) {
            return;
        }
        binding.progress.setVisibility(View.VISIBLE);
        ApiClient.api().demands(null, 0, 100)
                .enqueue(new ApiCallback<Models.Page<Models.DemandSummary>>(requireContext()) {
                    @Override
                    public void onSuccess(Models.Page<Models.DemandSummary> data) {
                        if (binding == null) {
                            return;
                        }
                        binding.progress.setVisibility(View.GONE);
                        binding.swipeRefresh.setRefreshing(false);
                        List<Models.DemandSummary> quotes = new ArrayList<>();
                        if (data != null && data.items != null) {
                            for (Models.DemandSummary item : data.items) {
                                if (item.quoteId != null) {
                                    quotes.add(item);
                                }
                            }
                        }
                        adapter.submit(quotes);
                        binding.emptyState.setVisibility(
                                quotes.isEmpty() ? View.VISIBLE : View.GONE);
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
