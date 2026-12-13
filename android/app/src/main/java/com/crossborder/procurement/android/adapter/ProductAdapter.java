package com.crossborder.procurement.android.adapter;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.crossborder.procurement.android.R;
import com.crossborder.procurement.android.databinding.ItemProductBinding;
import com.crossborder.procurement.android.model.Models;
import com.crossborder.procurement.android.util.Fmt;
import com.crossborder.procurement.android.util.ImageLoader;

import java.util.ArrayList;
import java.util.List;

public class ProductAdapter extends RecyclerView.Adapter<ProductAdapter.Holder> {

    public interface OnProductClick {
        void open(Models.Product product);
    }

    private final List<Models.Product> items = new ArrayList<>();
    private final OnProductClick listener;

    public ProductAdapter(OnProductClick listener) {
        this.listener = listener;
    }

    public void submit(List<Models.Product> data) {
        items.clear();
        if (data != null) {
            items.addAll(data);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(ItemProductBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        Models.Product item = items.get(position);
        Context context = holder.itemView.getContext();
        holder.binding.nameText.setText(item.name);
        holder.binding.categoryText.setText(item.category == null ? "" : item.category);

        String subtitle = item.subtitle;
        if (subtitle == null || subtitle.isBlank()) {
            subtitle = item.brand;
        }
        holder.binding.subtitleText.setText(subtitle == null ? "" : subtitle);

        String sku = item.sku != null && !item.sku.isBlank() ? item.sku : item.productNo;
        holder.binding.skuText.setText(context.getString(R.string.sku) + " "
                + (sku == null ? "-" : sku));

        holder.binding.priceText.setText(Fmt.money(item.priceAmount, item.currency));
        holder.binding.moqText.setText(context.getString(R.string.moq_short) + " "
                + Fmt.quantity(item.moq, item.unit));
        if (item.imageUrl == null || item.imageUrl.isBlank()) {
            holder.binding.productImage.setVisibility(View.INVISIBLE);
            holder.binding.imageFallback.setVisibility(View.VISIBLE);
            String name = item.name == null || item.name.isBlank() ? "R" : item.name;
            holder.binding.imageFallback.setText(name.substring(0, 1).toUpperCase());
        } else {
            holder.binding.imageFallback.setVisibility(View.GONE);
            holder.binding.productImage.setVisibility(View.VISIBLE);
            ImageLoader.load(holder.binding.productImage, item.imageUrl);
        }
        holder.itemView.setOnClickListener(view -> listener.open(item));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class Holder extends RecyclerView.ViewHolder {
        final ItemProductBinding binding;

        Holder(ItemProductBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
