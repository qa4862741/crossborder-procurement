package com.crossborder.procurement.android.ui;

import android.content.Intent;
import android.graphics.Rect;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.crossborder.procurement.android.R;
import com.crossborder.procurement.android.adapter.ProductAdapter;
import com.crossborder.procurement.android.data.ApiCallback;
import com.crossborder.procurement.android.data.ApiClient;
import com.crossborder.procurement.android.databinding.FragmentProductListBinding;
import com.crossborder.procurement.android.model.Models;
import com.google.android.material.chip.Chip;

import java.util.ArrayList;
import java.util.List;

public class ProductListFragment extends Fragment {

    private FragmentProductListBinding binding;
    private ProductAdapter adapter;
    private final List<String> categories = new ArrayList<>();
    private String category;
    private String query = "";

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentProductListBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        adapter = new ProductAdapter(item -> {
            Intent intent = new Intent(requireContext(), ProductDetailActivity.class);
            intent.putExtra("productId", item.id);
            startActivity(intent);
        });
        binding.recyclerView.setLayoutManager(new GridLayoutManager(requireContext(), 2));
        int spacing = Math.round(getResources().getDisplayMetrics().density * 6);
        binding.recyclerView.addItemDecoration(new RecyclerView.ItemDecoration() {
            @Override
            public void getItemOffsets(@NonNull Rect outRect, @NonNull View itemView,
                                       @NonNull RecyclerView parent,
                                       @NonNull RecyclerView.State state) {
                outRect.left = spacing;
                outRect.right = spacing;
                outRect.top = spacing;
                outRect.bottom = spacing;
            }
        });
        binding.recyclerView.setAdapter(adapter);
        binding.swipeRefresh.setOnRefreshListener(() -> load(false));
        binding.searchButton.setOnClickListener(v -> search());
        binding.searchInput.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                search();
                return true;
            }
            return false;
        });
        loadCategories();
    }

    @Override
    public void onResume() {
        super.onResume();
        binding.getRoot().post(() -> {
            binding.searchInput.clearFocus();
            hideKeyboard();
        });
        load(false);
    }

    private void hideKeyboard() {
        InputMethodManager manager = (InputMethodManager) requireContext()
                .getSystemService(android.content.Context.INPUT_METHOD_SERVICE);
        manager.hideSoftInputFromWindow(binding.searchInput.getWindowToken(), 0);
    }

    private void search() {
        query = binding.searchInput.getText() == null ? "" : binding.searchInput.getText().toString().trim();
        hideKeyboard();
        binding.searchInput.clearFocus();
        load(false);
    }

    private void loadCategories() {
        ApiClient.api().productCategories().enqueue(new ApiCallback<List<String>>(requireContext()) {
            @Override
            public void onSuccess(List<String> data) {
                if (binding == null) {
                    return;
                }
                categories.clear();
                categories.add(getString(R.string.all_categories));
                if (data != null) {
                    categories.addAll(data);
                }
                binding.categoryChips.removeAllViews();
                for (int i = 0; i < categories.size(); i++) {
                    Chip chip = new Chip(requireContext());
                    chip.setText(categories.get(i));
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
                    chip.setChipCornerRadius(getResources().getDisplayMetrics().density * 24);
                    chip.setCheckedIconVisible(false);
                    chip.setEnsureMinTouchTargetSize(false);
                    chip.setTextSize(12.5f);
                    binding.categoryChips.addView(chip);
                }
                binding.categoryChips.setOnCheckedStateChangeListener((group, checkedIds) -> {
                    if (checkedIds.isEmpty()) {
                        return;
                    }
                    Chip selected = group.findViewById(checkedIds.get(0));
                    if (selected == null || !(selected.getTag() instanceof Integer)) {
                        return;
                    }
                    int index = (Integer) selected.getTag();
                    category = index == 0 ? null : categories.get(index);
                    hideKeyboard();
                    binding.searchInput.clearFocus();
                    load(false);
                });
            }
        });
    }

    private void load(boolean fromPull) {
        if (!fromPull) {
            binding.progress.setVisibility(View.VISIBLE);
        }
        binding.emptyState.setVisibility(View.GONE);
        ApiClient.api().products(query, category, 0, 50)
                .enqueue(new ApiCallback<Models.Page<Models.Product>>(requireContext()) {
                    @Override
                    public void onSuccess(Models.Page<Models.Product> data) {
                        if (binding == null) {
                            return;
                        }
                        binding.progress.setVisibility(View.GONE);
                        binding.swipeRefresh.setRefreshing(false);
                        List<Models.Product> items = data == null || data.items == null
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
