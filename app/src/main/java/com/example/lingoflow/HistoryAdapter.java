package com.example.lingoflow;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;

/**
 * RecyclerView Adapter for displaying recent translations.
 * Follows the ViewHolder pattern: onCreateViewHolder -> onBindViewHolder -> getItemCount.
 */
public class HistoryAdapter extends RecyclerView.Adapter<HistoryAdapter.ViewHolder> {

    public interface OnItemActionListener {
        void onItemClick(HistoryItem item);
        void onDeleteClick(int position);
    }

    private final List<HistoryItem> listData;
    private final OnItemActionListener listener;

    public HistoryAdapter(List<HistoryItem> listData, OnItemActionListener listener) {
        this.listData = listData;
        this.listener = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        View itemView = inflater.inflate(R.layout.item_history, parent, false);
        return new ViewHolder(itemView);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        HistoryItem item = listData.get(position);

        String pair = item.getSourceLangName() + "  ->  " + item.getTargetLangName();
        holder.tvLangPair.setText(pair);
        holder.tvSource.setText(item.getSourceText());
        holder.tvTranslated.setText(item.getTranslatedText());

        // Tapping a row loads that translation back into the screen
        holder.itemView.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                listener.onItemClick(item);
            }
        });

        // Tapping the trash icon deletes just that row
        holder.btnDelete.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                int currentPos = holder.getBindingAdapterPosition();
                if (currentPos != RecyclerView.NO_POSITION) {
                    listener.onDeleteClick(currentPos);
                }
            }
        });
    }

    @Override
    public int getItemCount() {
        return listData.size();
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvLangPair;
        TextView tvSource;
        TextView tvTranslated;
        ImageButton btnDelete;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvLangPair = itemView.findViewById(R.id.tvHistoryLangPair);
            tvSource = itemView.findViewById(R.id.tvHistorySource);
            tvTranslated = itemView.findViewById(R.id.tvHistoryTranslated);
            btnDelete = itemView.findViewById(R.id.btnDeleteHistoryItem);
        }
    }
}
