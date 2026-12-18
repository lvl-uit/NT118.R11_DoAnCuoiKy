package com.example.lab06_doancuoiky.ui;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.lab06_doancuoiky.databinding.ItemHistoryBinding;
import com.example.lab06_doancuoiky.model.ScanHistoryItem;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Adapter hiển thị danh sách lịch sử các lần nhận diện lá lúa
 */
public class HistoryAdapter extends RecyclerView.Adapter<HistoryAdapter.ViewHolder> {

    public interface OnHistoryActionListener {
        void onItemClick(ScanHistoryItem item);
        void onDeleteClick(ScanHistoryItem item);
    }

    private List<ScanHistoryItem> items;
    private final OnHistoryActionListener listener;
    private final SimpleDateFormat dateFormat = new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault());

    public HistoryAdapter(List<ScanHistoryItem> items, OnHistoryActionListener listener) {
        this.items = items;
        this.listener = listener;
    }

    public void updateData(List<ScanHistoryItem> newItems) {
        this.items = newItems;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemHistoryBinding binding = ItemHistoryBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new ViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        ScanHistoryItem item = items.get(position);

        holder.binding.tvHistoryDisease.setText(item.vietnameseName + " (" + item.label + ")");
        holder.binding.tvHistoryConfidence.setText(String.format(
                Locale.getDefault(),
                "Tin cậy: %.1f%%  •  Lây lan: %s",
                item.confidence * 100f, item.spreadLevel
        ));

        String timeText = dateFormat.format(new Date(item.timestamp));
        String stageText = (item.growthStage != null && !item.growthStage.isEmpty())
                ? " • " + item.growthStage : "";
        holder.binding.tvHistoryMeta.setText(timeText + stageText);

        // Nạp ảnh thumbnail từ bộ nhớ trong
        if (item.imagePath != null && new File(item.imagePath).exists()) {
            Bitmap bmp = BitmapFactory.decodeFile(item.imagePath);
            holder.binding.ivHistoryThumb.setImageBitmap(bmp);
        } else {
            holder.binding.ivHistoryThumb.setImageResource(android.R.drawable.ic_menu_gallery);
        }

        holder.itemView.setOnClickListener(v -> listener.onItemClick(item));
        holder.binding.btnDeleteHistoryItem.setOnClickListener(v -> listener.onDeleteClick(item));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final ItemHistoryBinding binding;

        ViewHolder(ItemHistoryBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}