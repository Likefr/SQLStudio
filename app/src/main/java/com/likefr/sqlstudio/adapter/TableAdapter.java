package com.likefr.sqlstudio.adapter;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class TableAdapter extends RecyclerView.Adapter<TableAdapter.TableViewHolder> {
    private List<Map<String, Object>> data;
    private List<String> columns;
    private Context context;
    private List<Integer> columnWidths = new ArrayList<>();

    public TableAdapter(Context context, List<Map<String, Object>> data, List<String> columns) {
        this.context = context;
        this.data = data;
        this.columns = columns;

        // 初始化默认列宽
        for (int i = 0; i < columns.size(); i++) {
            columnWidths.add(200); // 默认每列宽度 200px
        }
    }

    @NonNull
    @Override
    public TableViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        return new TableViewHolder(row);
    }

    @Override
    public void onBindViewHolder(@NonNull TableViewHolder holder, int position) {
        LinearLayout rowLayout = (LinearLayout) holder.itemView;
        rowLayout.removeAllViews();

        if (position == 0) {
            // 表头
            for (int i = 0; i < columns.size(); i++) {
                TextView tv = createCell(columns.get(i), i, true);
                rowLayout.addView(tv, createLayoutParams(i));
            }
        } else {
            // 数据行
            Map<String, Object> rowData = data.get(position - 1);
            for (int i = 0; i < columns.size(); i++) {
                TextView tv = createCell(rowData.get(columns.get(i)) == null ? "NULL" : rowData.get(columns.get(i)).toString(), i, false);
                rowLayout.addView(tv, createLayoutParams(i));
            }
        }
    }
public void updateData(List<Map<String, Object>> newData, List<String> newColumns) {
    this.data.clear();
    this.columns.clear();
    this.columnWidths.clear();

    this.data.addAll(newData);
    this.columns.addAll(newColumns);

    // 初始化列宽
    for (int i = 0; i < columns.size(); i++) {
        columnWidths.add(200); // 默认宽度
    }

    notifyDataSetChanged();
}

    private TextView createCell(String text, int colIndex, boolean isHeader) {
        TextView tv = new TextView(context);
        tv.setText(text);
        tv.setTextSize(14);
        tv.setTextColor(isHeader ? Color.parseColor("#00ff88") : Color.parseColor("#cccccc"));
        tv.setPadding(8, 4, 8, 4);
        tv.setSingleLine(false);
        tv.setHorizontallyScrolling(false);
        tv.setBackground(createCellBackground());
        tv.setGravity(Gravity.CENTER_VERTICAL);
        return tv;
    }

    private Drawable createCellBackground() {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(Color.parseColor("#1e1e1e"));
        drawable.setStroke(1, Color.parseColor("#444444"));
        return drawable;
    }

    private LinearLayout.LayoutParams createLayoutParams(int colIndex) {
        return new LinearLayout.LayoutParams(columnWidths.get(colIndex), LinearLayout.LayoutParams.WRAP_CONTENT);
    }

    public void setColumnWidth(int colIndex, int width) {
        if (colIndex >= 0 && colIndex < columnWidths.size()) {
            columnWidths.set(colIndex, width);
            notifyDataSetChanged();
        }
    }

    @Override
    public int getItemCount() {
        return data.size() + 1;
    }
    public int getColumnWidth(int colIndex) {
        if (colIndex >= 0 && colIndex < columnWidths.size()) {
            return columnWidths.get(colIndex);
        }
        return 200; // 默认宽度
    }

    static class TableViewHolder extends RecyclerView.ViewHolder {
        public TableViewHolder(@NonNull View itemView) {
            super(itemView);
        }
    }
}
