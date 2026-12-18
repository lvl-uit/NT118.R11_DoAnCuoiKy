package com.example.lab06_doancuoiky.ui;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.example.lab06_doancuoiky.R;
import com.example.lab06_doancuoiky.databinding.ItemRankingBinding;
import com.example.lab06_doancuoiky.model.DiseaseInfo;

import java.util.List;
import java.util.Locale;

/**
 * Adapter hiển thị danh sách 6 nhóm bệnh theo thứ hạng lây lan & nguy hại
 */
public class RankingAdapter extends RecyclerView.Adapter<RankingAdapter.ViewHolder> {

    public interface OnDiseaseClickListener {
        void onDiseaseClick(DiseaseInfo disease);
    }

    private final List<DiseaseInfo> items;
    private final OnDiseaseClickListener listener;

    public RankingAdapter(List<DiseaseInfo> items, OnDiseaseClickListener listener) {
        this.items = items;
        this.listener = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemRankingBinding binding = ItemRankingBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new ViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        DiseaseInfo info = items.get(position);
        Context ctx = holder.itemView.getContext();

        // Hiển thị thứ hạng (#1..#5) hoặc ký hiệu lá khỏe
        String badgeText = info.spreadRank <= 5 ? "#" + info.spreadRank : "✓";
        holder.binding.tvRankBadge.setText(badgeText);

        // Đổi màu cảnh báo theo mức độ lây lan
        int colorRes;
        if (info.spreadRank == 1) {
            colorRes = R.color.risk_very_high;
        } else if (info.spreadRank == 2) {
            colorRes = R.color.risk_high;
        } else if (info.spreadRank == 3 || info.spreadRank == 4) {
            colorRes = R.color.risk_medium;
        } else {
            colorRes = R.color.risk_low;
        }
        int color = ContextCompat.getColor(ctx, colorRes);
        holder.binding.tvRankBadge.setBackgroundColor(color);
        holder.binding.tvRankMeta.setTextColor(color);

        holder.binding.tvDiseaseNameVi.setText(info.vietnameseName);
        holder.binding.tvDiseaseNameEn.setText(info.englishName);
        holder.binding.tvRankMeta.setText(String.format(
                Locale.getDefault(),
                "Lây lan: %s  •  Nguy hại: %.1f/5.0",
                info.spreadLevelLabel, info.severityScore
        ));

        holder.itemView.setOnClickListener(v -> listener.onDiseaseClick(info));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final ItemRankingBinding binding;

        ViewHolder(ItemRankingBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}