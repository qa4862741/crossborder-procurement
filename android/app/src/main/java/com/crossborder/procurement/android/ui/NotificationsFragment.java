package com.crossborder.procurement.android.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.crossborder.procurement.android.R;
import com.crossborder.procurement.android.adapter.NotificationAdapter;
import com.crossborder.procurement.android.data.ApiCallback;
import com.crossborder.procurement.android.data.ApiClient;
import com.crossborder.procurement.android.databinding.FragmentNotificationsBinding;
import com.crossborder.procurement.android.model.Models;

import java.util.List;
import java.util.Map;

public class NotificationsFragment extends Fragment {

    private FragmentNotificationsBinding binding;
    private NotificationAdapter adapter;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentNotificationsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        adapter = new NotificationAdapter(item -> {
            markRead(item);
            openTarget(item);
        });
        binding.recyclerView.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.recyclerView.setAdapter(adapter);
        binding.swipeRefresh.setOnRefreshListener(() -> load(false));
        binding.markAllButton.setOnClickListener(v -> markAllRead());
    }

    @Override
    public void onResume() {
        super.onResume();
        load(false);
    }

    private void load(boolean fromPull) {
        if (!fromPull) {
            binding.progress.setVisibility(View.VISIBLE);
        }
        ApiClient.api().notifications(false, 0, 50)
                .enqueue(new ApiCallback<Models.Page<Models.NotificationView>>(requireContext()) {
                    @Override
                    public void onSuccess(Models.Page<Models.NotificationView> data) {
                        if (binding == null) {
                            return;
                        }
                        binding.progress.setVisibility(View.GONE);
                        binding.swipeRefresh.setRefreshing(false);
                        List<Models.NotificationView> items = data == null || data.items == null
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

    private void markRead(Models.NotificationView item) {
        if (item.read) {
            return;
        }
        item.read = true;
        adapter.notifyDataSetChanged();
        ApiClient.api().markRead(item.id).enqueue(new ApiCallback<Models.NotificationView>(requireContext()) {
            @Override
            public void onSuccess(Models.NotificationView data) {
            }
        });
    }

    private void markAllRead() {
        ApiClient.api().markAllRead().enqueue(new ApiCallback<Map<String, Integer>>(requireContext()) {
            @Override
            public void onSuccess(Map<String, Integer> data) {
                Toast.makeText(requireContext(), R.string.all_read, Toast.LENGTH_SHORT).show();
                load(false);
            }
        });
    }

    private void openTarget(Models.NotificationView item) {
        if (item.actionPath == null) {
            return;
        }
        String path = item.actionPath;
        try {
            if (path.startsWith("/demands/")) {
                Intent intent = new Intent(requireContext(), DemandDetailActivity.class);
                intent.putExtra("demandId", Long.parseLong(path.substring("/demands/".length())));
                startActivity(intent);
            } else if (path.startsWith("/quotes/")) {
                Intent intent = new Intent(requireContext(), QuoteActivity.class);
                intent.putExtra("quoteId", Long.parseLong(path.substring("/quotes/".length())));
                startActivity(intent);
            } else if (path.startsWith("/group-buys/")) {
                Intent intent = new Intent(requireContext(), GroupDetailActivity.class);
                intent.putExtra("groupId", Long.parseLong(path.substring("/group-buys/".length())));
                startActivity(intent);
            } else if (path.startsWith("/follow-ups/")) {
                Intent intent = new Intent(requireContext(), FollowUpActivity.class);
                intent.putExtra("followUpId", Long.parseLong(path.substring("/follow-ups/".length())));
                startActivity(intent);
            } else {
                Toast.makeText(requireContext(), item.body, Toast.LENGTH_LONG).show();
            }
        } catch (NumberFormatException ex) {
            Toast.makeText(requireContext(), item.body, Toast.LENGTH_LONG).show();
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
