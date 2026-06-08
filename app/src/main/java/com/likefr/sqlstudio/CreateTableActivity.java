package com.likefr.sqlstudio;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.StrictMode;
import android.widget.EditText;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.likefr.sqlstudio.adapter.FieldAdapter;
import com.likefr.sqlstudio.data.ConnectionManager;
import com.likefr.sqlstudio.data.DatabaseConnection;
import com.likefr.sqlstudio.data.TableField;
import com.likefr.sqlstudio.engine.SqlEngine;

import java.util.ArrayList;
import java.util.List;

public class CreateTableActivity extends AppCompatActivity {

    private EditText etTableName, etTableComment;
    private RecyclerView recyclerFields;
    private FieldAdapter adapter;
    private List<TableField> fields = new ArrayList<>();
    private SqlEngine engine;
    private String connectionId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        StrictMode.setThreadPolicy(new StrictMode.ThreadPolicy.Builder().permitAll().build());
        setContentView(R.layout.dialog_create_table_visual);

        connectionId = getIntent().getStringExtra("connectionId");
        ConnectionManager mgr = new ConnectionManager(this);
        DatabaseConnection conn = mgr.getConnectionById(connectionId);
        if (conn == null) { toast("连接不存在"); finish(); return; }
        engine = new SqlEngine(conn);

        MaterialToolbar toolbar = findViewById(R.id.createTableToolbar);
        etTableName = findViewById(R.id.etTableName);
        etTableComment = findViewById(R.id.etTableComment);
        recyclerFields = findViewById(R.id.recyclerFields);
        findViewById(R.id.btnAddField);

        toolbar.setNavigationOnClickListener(v -> finish());

        // 初始 3 个空字段
        fields.add(new TableField());
        fields.add(new TableField());
        fields.add(new TableField());

        adapter = new FieldAdapter(fields);
        recyclerFields.setLayoutManager(new LinearLayoutManager(this));
        recyclerFields.setAdapter(adapter);

        // 添加字段
        findViewById(R.id.btnAddField).setOnClickListener(v -> {
            fields.add(new TableField());
            adapter.notifyItemInserted(fields.size() - 1);
            recyclerFields.scrollToPosition(fields.size() - 1);
        });

        // Toolbar 菜单
        toolbar.setOnMenuItemClickListener(item -> {
            int id = item.getItemId();
            if (id == R.id.action_preview_sql) {
                String sql = generateSQL();
                showTextPreview("SQL 预览", sql);
            } else if (id == R.id.action_save_table) {
                saveTable();
            }
            return true;
        });
    }

    private String generateSQL() {
        String tableName = etTableName.getText().toString().trim();
        if (tableName.isEmpty()) tableName = "untitled_table";

        StringBuilder sb = new StringBuilder();
        sb.append("CREATE TABLE ").append(tableName).append(" (\n");

        List<String> pks = new ArrayList<>();
        List<String> uqs = new ArrayList<>();
        List<String> cols = new ArrayList<>();

        for (int i = 0; i < fields.size(); i++) {
            TableField f = fields.get(i);
            String name = f.name.trim();
            if (name.isEmpty()) continue;

            StringBuilder col = new StringBuilder("  ");
            col.append(name).append(" ").append(f.type);
            if (!f.length.isEmpty()) col.append("(").append(f.length).append(")");
            if (f.notNull) col.append(" NOT NULL");
            if (!f.defaultValue.isEmpty()) col.append(" DEFAULT ").append(f.defaultValue);
            cols.add(col.toString());

            if (f.key.startsWith("PK")) pks.add(name);
            if (f.key.startsWith("UQ")) uqs.add(name);
        }

        sb.append(String.join(",\n", cols));

        if (!pks.isEmpty()) {
            sb.append(",\n  CONSTRAINT pk_").append(tableName)
              .append(" PRIMARY KEY (").append(String.join(", ", pks)).append(")");
        }
        for (String uq : uqs) {
            sb.append(",\n  CONSTRAINT uq_").append(tableName).append("_").append(uq)
              .append(" UNIQUE (").append(uq).append(")");
        }

        sb.append("\n)");

        String comment = etTableComment.getText().toString().trim();
        if (!comment.isEmpty()) {
            sb.append(";\n\nCOMMENT ON TABLE ").append(tableName).append(" IS '").append(comment).append("';");
        }

        return sb.toString();
    }

    private void saveTable() {
        String tableName = etTableName.getText().toString().trim();
        if (tableName.isEmpty()) { toast("请输入表名"); return; }

        int validCount = 0;
        for (TableField f : fields) { if (!f.name.trim().isEmpty()) validCount++; }
        if (validCount == 0) { toast("请至少添加一个字段"); return; }

        String sql = generateSQL();
        new MaterialAlertDialogBuilder(this)
            .setTitle("确认创建")
            .setMessage("将执行以下 SQL：\n\n" + sql)
            .setPositiveButton("创建", (d, w) -> {
                engine.execute(sql, r -> runOnUiThread(() -> {
                    if (r.isSuccess()) {
                        toast("表 " + tableName + " 创建成功 ✓");
                        // 返回终端并刷新
                        Intent intent = new Intent();
                        intent.putExtra("sql", sql);
                        setResult(RESULT_OK, intent);
                        finish();
                    } else {
                        toast("创建失败: " + r.error);
                        new MaterialAlertDialogBuilder(this)
                            .setTitle("创建失败")
                            .setMessage(r.error)
                            .setPositiveButton("确定", null)
                            .show();
                    }
                }));
            })
            .setNegativeButton("取消", null)
            .show();
    }

    private void showTextPreview(String title, String text) {
        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
            .setTitle(title)
            .setView(R.layout.dialog_text_preview)
            .setPositiveButton("关闭", null)
            .show();

        EditText etPreview = dialog.findViewById(R.id.etPreview);
        if (etPreview != null) {
            etPreview.setText(text);
        }

        com.google.android.material.button.MaterialButton btnCopy = dialog.findViewById(R.id.btnCopyAll);
        if (btnCopy != null) {
            btnCopy.setOnClickListener(v -> {
                ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                cm.setPrimaryClip(ClipData.newPlainText("sql", text));
                toast("已复制到剪贴板");
            });
        }
    }

    private void toast(String msg) { Toast.makeText(this, msg, Toast.LENGTH_LONG).show(); }
}
