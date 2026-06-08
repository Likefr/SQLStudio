package com.likefr.sqlstudio.adapter;

import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.likefr.sqlstudio.R;
import com.likefr.sqlstudio.data.DatabaseConnection;
import java.util.ArrayList;
import java.util.List;

public class ConnectionAdapter extends RecyclerView.Adapter<ConnectionAdapter.VH> {

    private List<DatabaseConnection> data = new ArrayList<>();
    private OnItemClick listener;

    public interface OnItemClick {
        void onClick(DatabaseConnection c, int pos);
        void onEdit(DatabaseConnection c, int pos);
        void onDelete(DatabaseConnection c, int pos);
    }

    public ConnectionAdapter(List<DatabaseConnection> data, OnItemClick listener) {
        this.data = data;
        this.listener = listener;
    }

    @NonNull @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new VH(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_connection, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int pos) {
        DatabaseConnection c = data.get(pos);
        h.tvName.setText(c.getName());
        h.tvHost.setText(c.getDisplayHost());
        h.tvDb.setText(c.getDatabase());
        h.tvUser.setText(c.getUser());
        // Status dot: green if has recent connection, gray otherwise
        h.statusDot.setBackgroundColor(Color.parseColor("#3ECF8E"));
        h.itemView.setOnClickListener(v -> listener.onClick(c, pos));
        h.btnEdit.setOnClickListener(v -> listener.onEdit(c, pos));
        h.btnDel.setOnClickListener(v -> listener.onDelete(c, pos));
    }

    @Override public int getItemCount() { return data.size(); }

    public void update(List<DatabaseConnection> list) {
        this.data = list;
        notifyDataSetChanged();
    }

    static class VH extends RecyclerView.ViewHolder {
        View statusDot;
        TextView tvName, tvHost, tvDb, tvUser;
        TextView btnEdit, btnDel;
        VH(View v) {
            super(v);
            statusDot = v.findViewById(R.id.statusDot);
            tvName = v.findViewById(R.id.tvName);
            tvHost = v.findViewById(R.id.tvHost);
            tvDb = v.findViewById(R.id.tvDatabase);
            tvUser = v.findViewById(R.id.tvUser);
            btnEdit = v.findViewById(R.id.btnEdit);
            btnDel = v.findViewById(R.id.btnDelete);
        }
    }
}
