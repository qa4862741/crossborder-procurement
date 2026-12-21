package com.crossborder.procurement.android.adapter;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.crossborder.procurement.android.R;
import com.crossborder.procurement.android.databinding.ItemGroupBinding;
import com.crossborder.procurement.android.model.Models;
import com.crossborder.procurement.android.util.Badge;
import com.crossborder.procurement.android.util.Fmt;
import com.crossborder.procurement.android.util.ScopeText;

import java.util.ArrayList;
import java.util.List;

public class GroupAdapter extends RecyclerView.Adapter<GroupAdapter.Holder> {

    public interface OnGroupClick {
        void open(Models.GroupSummary group);
    }

    private final List<Models.GroupSummary> items = new ArrayList<>();
    private final OnGroupClick listener;

    public GroupAdapter(OnGroupClick listener) {
        this.listener = listener;
    }

    public void submit(List<Models.GroupSummary> data) {
        items.clear();
        if (data != null) {
            items.addAll(data);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(ItemGroupBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        Models.GroupSummary item = items.get(position);
        android.content.Context context = holder.itemView.getContext();
        holder.binding.titleText.setText(item.title);
        holder.binding.scopeText.setText(ScopeText.groupLabel(context, item.scope));
        Badge.apply(context, holder.binding.statusText, item.status);
        holder.binding.priceText.setText(context.getString(R.string.unit_price) + "  "
                + Fmt.money(item.priceAmount, item.currency) + " / " + item.unit);
        java.math.BigDecimal displayTotal = item.frozenTotalQty != null
                ? item.frozenTotalQty : item.totalQuantity;
        holder.binding.progressBar.setProgress(Fmt.progress(displayTotal, item.moq));
        holder.binding.totalText.setText(context.getString(
                        item.frozenTotalQty != null ? R.string.frozen_total : R.string.total_intent) + "  "
                + Fmt.quantity(displayTotal, item.unit) + "   " + context.getString(R.string.group_moq)
                + " " + Fmt.quantity(item.moq, item.unit));
        holder.binding.deadlineText.setText(Fmt.date(item.deadlineAt, item.deadlineTimezone));
        if (item.myQuantity != null) {
            holder.binding.myQuantityText.setVisibility(android.view.View.VISIBLE);
            holder.binding.myQuantityText.setText(context.getString(R.string.my_quantity) + ": "
                    + Fmt.quantity(item.myQuantity, item.unit) + "   "
                    + com.crossborder.procurement.android.util.StatusText.of(context, item.myStatus));
        } else {
            holder.binding.myQuantityText.setVisibility(android.view.View.GONE);
        }
        holder.itemView.setOnClickListener(view -> listener.open(item));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class Holder extends RecyclerView.ViewHolder {
        final ItemGroupBinding binding;

        Holder(ItemGroupBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
