package com.crossborder.procurement.android.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.crossborder.procurement.android.databinding.ItemDemandBinding;
import com.crossborder.procurement.android.model.Models;
import com.crossborder.procurement.android.util.Badge;
import com.crossborder.procurement.android.util.Fmt;

import java.util.ArrayList;
import java.util.List;

public class DemandAdapter extends RecyclerView.Adapter<DemandAdapter.Holder> {

    public interface OnDemandClick {
        void open(Models.DemandSummary demand);
    }

    private final List<Models.DemandSummary> items = new ArrayList<>();
    private final OnDemandClick listener;

    public DemandAdapter(OnDemandClick listener) {
        this.listener = listener;
    }

    public void submit(List<Models.DemandSummary> data) {
        items.clear();
        if (data != null) {
            items.addAll(data);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(ItemDemandBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        Models.DemandSummary item = items.get(position);
        holder.binding.titleText.setText(item.title == null ? "-" : item.title);
        Badge.apply(holder.itemView.getContext(), holder.binding.statusText, item.status);
        holder.binding.demandNoText.setText(item.demandNo);
        holder.binding.quantityText.setText(Fmt.quantity(item.quantity, item.unit));
        boolean hasDestination = item.destination != null && !item.destination.isBlank();
        holder.binding.destinationText.setVisibility(hasDestination ? View.VISIBLE : View.GONE);
        holder.binding.destinationText.setText(hasDestination ? item.destination : "");
        holder.binding.updatedText.setText(Fmt.date(item.updatedAt, null));
        if (item.quoteStatus != null) {
            holder.binding.quoteText.setText("Quote · " + item.quoteStatus);
            holder.binding.quoteText.setTextColor(
                    androidx.core.content.ContextCompat.getColor(holder.itemView.getContext(),
                            com.crossborder.procurement.android.R.color.brand_dark));
        } else {
            holder.binding.quoteText.setText("No quote");
            holder.binding.quoteText.setTextColor(
                    androidx.core.content.ContextCompat.getColor(holder.itemView.getContext(),
                            com.crossborder.procurement.android.R.color.ink_secondary));
        }
        holder.itemView.setOnClickListener(view -> listener.open(item));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class Holder extends RecyclerView.ViewHolder {
        final ItemDemandBinding binding;

        Holder(ItemDemandBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
