package com.likefr.sqlstudio.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.likefr.sqlstudio.R;
import com.likefr.sqlstudio.data.SyncField;
import com.likefr.sqlstudio.data.SyncGroup;
import com.likefr.sqlstudio.data.SyncItem;

import java.util.ArrayList;
import java.util.List;

public class StructureTreeAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    private static final int TYPE_GROUP = 0;
    private static final int TYPE_TABLE = 1;
    private static final int TYPE_FIELD = 2;

    private List<SyncGroup> groups = new ArrayList<>();
    private List<Object> flatItems = new ArrayList<>();
    private SyncGroup.GroupType filterType = null;
    private OnItemClickListener clickListener;
    private OnCheckChangeListener checkListener;

    public interface OnItemClickListener {
        void onGroupClick(SyncGroup group);
        void onTableClick(SyncGroup group, SyncItem item);
    }

    public interface OnCheckChangeListener {
        void onCheckedChanged();
    }

    public void setOnItemClickListener(OnItemClickListener l) { this.clickListener = l; }
    public void setOnCheckChangeListener(OnCheckChangeListener l) { this.checkListener = l; }

    public void setData(List<SyncGroup> groups) {
        this.groups = groups;
        rebuildFlat();
        notifyDataSetChanged();
    }

    public void setFilter(SyncGroup.GroupType type) {
        this.filterType = type;
        rebuildFlat();
        notifyDataSetChanged();
    }

    private void rebuildFlat() {
        flatItems.clear();
        for (SyncGroup g : groups) {
            if (filterType != null && g.groupType != filterType) continue;
            if (g.items.isEmpty()) continue;
            flatItems.add(g);
            if (g.expanded) {
                for (SyncItem item : g.items) {
                    flatItems.add(item);
                    if (item.expanded) {
                        flatItems.addAll(item.fields);
                    }
                }
            }
        }
    }

    @Override
    public int getItemViewType(int position) {
        Object o = flatItems.get(position);
        if (o instanceof SyncGroup) return TYPE_GROUP;
        if (o instanceof SyncItem) return TYPE_TABLE;
        return TYPE_FIELD;
    }

    @Override
    public int getItemCount() {
        return flatItems.size();
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        switch (viewType) {
            case TYPE_GROUP:
                return new GroupHolder(inflater.inflate(R.layout.item_sync_group, parent, false));
            case TYPE_TABLE:
                return new TableHolder(inflater.inflate(R.layout.item_sync_table, parent, false));
            default:
                return new FieldHolder(inflater.inflate(R.layout.item_sync_field, parent, false));
        }
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        Object o = flatItems.get(position);
        switch (holder.getItemViewType()) {
            case TYPE_GROUP: bindGroup((GroupHolder) holder, (SyncGroup) o); break;
            case TYPE_TABLE: bindTable((TableHolder) holder, (SyncItem) o); break;
            case TYPE_FIELD: bindField((FieldHolder) holder, (SyncField) o); break;
        }
    }

    private SyncGroup findParentGroup(Object item) {
        for (SyncGroup g : groups) {
            if (g.items.contains(item)) return g;
            for (SyncItem si : g.items) {
                if (si.fields.contains(item)) return g;
            }
        }
        return null;
    }

    private void bindGroup(GroupHolder h, SyncGroup g) {
        try {
            h.colorDot.setBackgroundColor(android.graphics.Color.parseColor(g.groupType.color));
        } catch (Exception ignored) {}
        h.tvTitle.setText(g.groupType.label);
        int count = g.items.size();
        String unit = "个";
        // Use appropriate unit for different types
        switch (g.groupType) {
            case ADD: case DROP: case MODIFY:
                unit = "个表"; break;
            case EXTENSION:
                unit = "个扩展"; break;
            case SEQUENCE:
                unit = "个序列"; break;
            case INDEX:
                unit = "个索引"; break;
            case VIEW:
                unit = "个视图"; break;
            case FUNCTION:
                unit = "个函数"; break;
            case TRIGGER:
                unit = "个触发器"; break;
            case FK:
                unit = "个约束"; break;
            case COMMENT:
                unit = "条注释"; break;
        }
        h.tvCount.setText(count + unit);
        h.tvArrow.setText(g.expanded ? "\u25BE" : "\u25B8");

        h.itemView.setOnClickListener(v -> {
            g.expanded = !g.expanded;
            rebuildFlat();
            notifyDataSetChanged();
            if (clickListener != null) clickListener.onGroupClick(g);
        });
    }

    private void bindTable(TableHolder h, SyncItem item) {
        h.cbCheck.setOnCheckedChangeListener(null);
        h.cbCheck.setChecked(item.checked);
        h.tvTableName.setText(item.tableName);

        // Show arrow only for MODIFY type (which has expandable fields)
        boolean hasFields = item.diffType == SyncGroup.GroupType.MODIFY && !item.fields.isEmpty();
        h.tvArrow.setText(hasFields ? (item.expanded ? "\u25BE" : "\u25B8") : "");
        h.tvArrow.setVisibility(hasFields ? View.VISIBLE : View.GONE);

        // Pill
        String pillText, pillColor;
        switch (item.diffType) {
            case ADD:
                pillText = "\u65B0\u589E"; pillColor = "#9ECE6A"; break;
            case DROP:
                pillText = "\u5220\u9664"; pillColor = "#F7768E"; break;
            case MODIFY:
                pillText = "\u4FEE\u6539"; pillColor = "#E0AF68"; break;
            case EXTENSION:
                pillText = "\u6269\u5C55"; pillColor = "#BB9AF7"; break;
            case SEQUENCE:
                pillText = "\u5E8F\u5217"; pillColor = "#FF9E64"; break;
            case INDEX:
                pillText = "\u7D22\u5F15"; pillColor = "#7DCFFF"; break;
            case VIEW:
                pillText = "\u89C6\u56FE"; pillColor = "#9ECE6A"; break;
            case FUNCTION:
                pillText = "\u51FD\u6570"; pillColor = "#BB9AF7"; break;
            case TRIGGER:
                pillText = "\u89E6\u53D1\u5668"; pillColor = "#FF9E64"; break;
            case FK:
                pillText = "\u7EA6\u675F"; pillColor = "#F7768E"; break;
            case COMMENT:
                pillText = "\u6CE8\u91CA"; pillColor = "#565F89"; break;
            default:
                pillText = ""; pillColor = "#565F89";
        }
        h.tvPill.setText(pillText);
        try {
            android.graphics.drawable.GradientDrawable gd = new android.graphics.drawable.GradientDrawable();
            gd.setCornerRadius(8);
            gd.setColor(android.graphics.Color.parseColor(pillColor));
            h.tvPill.setBackground(gd);
        } catch (Exception ignored) {}

        h.itemView.setOnClickListener(v -> {
            if (hasFields) {
                item.expanded = !item.expanded;
                rebuildFlat();
                notifyDataSetChanged();
            }
            SyncGroup g = findParentGroup(item);
            if (clickListener != null && g != null) clickListener.onTableClick(g, item);
        });

        h.cbCheck.setOnCheckedChangeListener((btn, checked) -> {
            item.setAllChecked(checked);
            notifyDataSetChanged();
            if (checkListener != null) checkListener.onCheckedChanged();
        });
    }

    private void bindField(FieldHolder h, SyncField f) {
        h.cbCheck.setOnCheckedChangeListener(null);
        h.cbCheck.setChecked(f.checked);
        h.tvFieldName.setText(f.fieldName);
        h.tvDetail.setText(f.getDetail());

        String pillColor = "#565F89";
        try {
            pillColor = f.diffType.color;
        } catch (Exception ignored) {}
        h.tvPill.setText(f.diffType.label);
        try {
            android.graphics.drawable.GradientDrawable gd = new android.graphics.drawable.GradientDrawable();
            gd.setCornerRadius(6);
            gd.setColor(android.graphics.Color.parseColor(pillColor));
            h.tvPill.setBackground(gd);
        } catch (Exception ignored) {}

        h.cbCheck.setOnCheckedChangeListener((btn, checked) -> {
            f.checked = checked;
            if (checkListener != null) checkListener.onCheckedChanged();
        });
    }

    // -- ViewHolders --

    static class GroupHolder extends RecyclerView.ViewHolder {
        View colorDot;
        TextView tvTitle, tvCount, tvArrow;
        GroupHolder(View v) {
            super(v);
            colorDot = v.findViewById(R.id.colorDot);
            tvTitle = v.findViewById(R.id.tvTitle);
            tvCount = v.findViewById(R.id.tvCount);
            tvArrow = v.findViewById(R.id.tvArrow);
        }
    }

    static class TableHolder extends RecyclerView.ViewHolder {
        CheckBox cbCheck;
        TextView tvTableName, tvPill, tvArrow;
        TableHolder(View v) {
            super(v);
            cbCheck = v.findViewById(R.id.cbCheck);
            tvTableName = v.findViewById(R.id.tvTableName);
            tvPill = v.findViewById(R.id.tvPill);
            tvArrow = v.findViewById(R.id.tvArrow);
        }
    }

    static class FieldHolder extends RecyclerView.ViewHolder {
        CheckBox cbCheck;
        TextView tvFieldName, tvDetail, tvPill;
        FieldHolder(View v) {
            super(v);
            cbCheck = v.findViewById(R.id.cbCheck);
            tvFieldName = v.findViewById(R.id.tvFieldName);
            tvDetail = v.findViewById(R.id.tvDetail);
            tvPill = v.findViewById(R.id.tvPill);
        }
    }

    // -- Stats helpers for Activity --

    public int getTotalTableCount() {
        int count = 0;
        for (SyncGroup g : groups) {
            if (filterType != null && g.groupType != filterType) continue;
            count += g.items.size();
        }
        return count;
    }

    public int getCheckedTableCount() {
        int count = 0;
        for (SyncGroup g : groups) {
            if (filterType != null && g.groupType != filterType) continue;
            for (SyncItem i : g.items) {
                if (i.checked) count++;
            }
        }
        return count;
    }

    public List<SyncItem> getAllCheckedItems() {
        List<SyncItem> result = new ArrayList<>();
        for (SyncGroup g : groups) {
            for (SyncItem i : g.items) {
                if (i.checked) result.add(i);
            }
        }
        return result;
    }

    public void selectAll(boolean checked) {
        for (SyncGroup g : groups) {
            for (SyncItem i : g.items) {
                i.setAllChecked(checked);
            }
        }
        notifyDataSetChanged();
        if (checkListener != null) checkListener.onCheckedChanged();
    }
}
