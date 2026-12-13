package com.crossborder.procurement.android.adapter;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.crossborder.procurement.android.databinding.ItemQuoteBinding;
import com.crossborder.procurement.android.model.Models;
import com.crossborder.procurement.android.util.Badge;
import com.crossborder.procurement.android.util.Fmt;

import java.util.ArrayList;
import java.util.List;

/**
 * Register-style adapter for the quotation list. Reuses the demand summary
 * payload but presents it as a ledger entry with the quotation stamp.
 */
public class QuoteAdapter extends RecyclerView.Adapter<QuoteAdapter.Holder> {

    public interface OnQuoteClick {
        void open(Models.DemandSummary demand);
    }

    private final List<Models.DemandSummary> items = new ArrayList<>();
    private final OnQuoteClick listener;

    public QuoteAdapter(OnQuoteClick listener) {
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
        return new Holder(ItemQuoteBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        Models.DemandSummary item = items.get(position);
        Context context = holder.itemView.getContext();
        holder.binding.quoteNoText.setText(item.demandNo == null ? "" : item.demandNo);
        String status = item.quoteStatus != null ? item.quoteStatus : item.status;
        Badge.apply(context, holder.binding.statusText, status);
        holder.binding.titleText.setText(item.title == null ? "-" : item.title);
        holder.binding.quantityText.setText(Fmt.quantity(item.quantity, item.unit));
        holder.binding.updatedText.setText(Fmt.date(item.updatedAt, null));
        holder.itemView.setOnClickListener(view -> listener.open(item));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class Holder extends RecyclerView.ViewHolder {
        final ItemQuoteBinding binding;

        Holder(ItemQuoteBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
