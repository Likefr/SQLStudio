package com.likefr.sqlstudio.adapter;

import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.likefr.sqlstudio.R;
import com.likefr.sqlstudio.data.SyncDiff;

import java.util.List;

public class SyncDiffAdapter extends RecyclerView.Adapter<SyncDiffAdapter.ViewHolder> {

    private List<SyncDiff> diffs;
    private OnItemClickListener listener;

    public interface OnItemClickListener {
        void onItemClick(int position, SyncDiff diff);
    }

    public SyncDiffAdapter(List<SyncDiff> diffs, OnItemClickListener listener) {
        this.diffs = diffs;
        this.listener = listener;
    }

    @NonNull @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_sync_diff, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        SyncDiff diff = diffs.get(position);
        holder.tvTableName.setText(diff.tableName);
        holder.tvDiffType.setText(diff.diffType.label);
        holder.tvDiffType.setTextColor(Color.parseColor(diff.diffType.color));

        // Field diffs
        holder.fieldContainer.removeAllViews();
        if (diff.sourceCreateSql != null && !diff.sourceCreateSql.isEmpty()) {
            TextView ddlTv = new TextView(holder.itemView.getContext());
            ddlTv.setText(diff.sourceCreateSql);
            ddlTv.setTextColor(Color.parseColor("#9ECE6A"));
            ddlTv.setTextSize(11);
            ddlTv.setTypeface(android.graphics.Typeface.MONOSPACE);
            holder.fieldContainer.addView(ddlTv);
        }
        for (SyncDiff.FieldDiff fd : diff.fieldDiffs) {
            TextView tv = new TextView(holder.itemView.getContext());
            tv.setText("  " + fd.type.label + ": " + fd.toDisplayString());
            tv.setTextColor(Color.parseColor(fd.type.color));
            tv.setTextSize(12);
            holder.fieldContainer.addView(tv);
        }
        holder.fieldContainer.setVisibility(diff.expanded ? View.VISIBLE : View.GONE);
        holder.arrow.setRotation(diff.expanded ? 90 : 0);

        holder.itemView.setOnClickListener(v -> {
            diff.expanded = !diff.expanded;
            notifyItemChanged(position);
            if (listener != null) listener.onItemClick(position, diff);
        });
    }

    @Override
    public int getItemCount() { return diffs.size(); }

    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvTableName, tvDiffType;
        ImageView arrow;
        LinearLayout fieldContainer;
        ViewHolder(View v) {
            super(v);
            tvTableName = v.findViewById(R.id.tvTableName);
            tvDiffType = v.findViewById(R.id.tvDiffType);
            arrow = v.findViewById(R.id.arrow);
            fieldContainer = v.findViewById(R.id.fieldContainer);
        }
    }
}
