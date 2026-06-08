package com.likefr.sqlstudio.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.Spinner;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.likefr.sqlstudio.R;
import com.likefr.sqlstudio.data.PgTypes;
import com.likefr.sqlstudio.data.TableField;

import java.util.List;

public class FieldAdapter extends RecyclerView.Adapter<FieldAdapter.VH> {

    private final List<TableField> fields;

    public FieldAdapter(List<TableField> fields) {
        this.fields = fields;
    }

    @NonNull @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new VH(LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_field_row, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int pos) {
        TableField f = fields.get(pos);

        h.etName.setText(f.name);

        // 类型 Spinner
        ArrayAdapter<String> typeAdapter = new ArrayAdapter<>(h.itemView.getContext(),
                android.R.layout.simple_spinner_item, PgTypes.ALL);
        typeAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        h.spinnerType.setAdapter(typeAdapter);
        int typeIdx = PgTypes.ALL.indexOf(f.type);
        if (typeIdx >= 0) h.spinnerType.setSelection(typeIdx);

        h.etLength.setText(f.length);

        // 键 Spinner
        ArrayAdapter<String> keyAdapter = new ArrayAdapter<>(h.itemView.getContext(),
                android.R.layout.simple_spinner_item, PgTypes.KEY_TYPES);
        keyAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        h.spinnerKey.setAdapter(keyAdapter);

        h.cbNotNull.setChecked(f.notNull);

        // 监听保存回数据
        h.etName.setOnFocusChangeListener((v, hasFocus) -> {
            if (!hasFocus) f.name = h.etName.getText().toString().trim();
        });
        h.spinnerType.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(android.widget.AdapterView<?> p, View v, int i, long id) { f.type = PgTypes.ALL.get(i); }
            @Override public void onNothingSelected(android.widget.AdapterView<?> p) {}
        });
        h.etLength.setOnFocusChangeListener((v, hasFocus) -> {
            if (!hasFocus) f.length = h.etLength.getText().toString().trim();
        });
        h.spinnerKey.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(android.widget.AdapterView<?> p, View v, int i, long id) { f.key = PgTypes.KEY_TYPES.get(i); }
            @Override public void onNothingSelected(android.widget.AdapterView<?> p) {}
        });
        h.cbNotNull.setOnCheckedChangeListener((btn, checked) -> f.notNull = checked);

        h.btnDelete.setOnClickListener(v -> {
            int p2 = h.getAdapterPosition();
            if (p2 >= 0 && p2 < fields.size()) {
                fields.remove(p2);
                notifyItemRemoved(p2);
                notifyItemRangeChanged(p2, fields.size());
            }
        });
    }

    @Override public int getItemCount() { return fields.size(); }

    public void saveCurrentState() {
        // force save all visible fields
    }

    static class VH extends RecyclerView.ViewHolder {
        EditText etName, etLength;
        Spinner spinnerType, spinnerKey;
        CheckBox cbNotNull;
        ImageButton btnDelete;

        VH(View v) {
            super(v);
            etName = v.findViewById(R.id.etFieldName);
            etLength = v.findViewById(R.id.etLength);
            spinnerType = v.findViewById(R.id.spinnerType);
            spinnerKey = v.findViewById(R.id.spinnerKey);
            cbNotNull = v.findViewById(R.id.cbNotNull);
            btnDelete = v.findViewById(R.id.btnDeleteField);
        }
    }
}
