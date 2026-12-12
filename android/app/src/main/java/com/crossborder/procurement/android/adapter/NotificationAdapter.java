package com.crossborder.procurement.android.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.crossborder.procurement.android.databinding.ItemNotificationBinding;
import com.crossborder.procurement.android.model.Models;
import com.crossborder.procurement.android.util.Fmt;

import java.util.ArrayList;
import java.util.List;

public class NotificationAdapter extends RecyclerView.Adapter<NotificationAdapter.Holder> {

    public interface OnNotificationClick {
        void open(Models.NotificationView notification);
    }

    private final List<Models.NotificationView> items = new ArrayList<>();
    private final OnNotificationClick listener;

    public NotificationAdapter(OnNotificationClick listener) {
        this.listener = listener;
    }

    public void submit(List<Models.NotificationView> data) {
        items.clear();
        if (data != null) {
            items.addAll(data);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(ItemNotificationBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        Models.NotificationView item = items.get(position);
        holder.binding.titleText.setText(item.title);
        holder.binding.bodyText.setText(item.body);
        holder.binding.timeText.setText(Fmt.date(item.createdAt, null));
        holder.binding.unreadDot.setVisibility(item.read ? View.INVISIBLE : View.VISIBLE);
        holder.itemView.setOnClickListener(view -> listener.open(item));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class Holder extends RecyclerView.ViewHolder {
        final ItemNotificationBinding binding;

        Holder(ItemNotificationBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
