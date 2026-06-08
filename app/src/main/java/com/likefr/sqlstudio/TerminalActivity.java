package com.likefr.sqlstudio;

import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.WindowManager;
import android.os.StrictMode;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.EditText;
import android.content.ClipData;
import android.content.Context;
import android.content.ClipboardManager;
import android.content.Intent;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import android.widget.AdapterView;
import java.io.File;
import java.io.FileWriter;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.drawerlayout.widget.DrawerLayout;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.navigation.NavigationView;
import com.likefr.sqlstudio.adapter.SqlAutoCompleteAdapter;
import com.likefr.sqlstudio.data.ConnectionManager;
import com.likefr.sqlstudio.data.DatabaseConnection;
import com.likefr.sqlstudio.engine.SqlEngine;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

public class TerminalActivity extends AppCompatActivity {

    private String pendingExportContent = null;

    private static final String BG="#0D0D0D", BG_CARD="#18181B", BG_HEADER="#18181B";
    private static final String FG="#A1A1AA", FG_DIM="#45565A", GREEN="#3ECF8E";
    private static final String RED="#EF4444", CYAN="#A1A1AA";

    private AutoCompleteTextView inputEditText;
    private ScrollView scrollView;
    private LinearLayout outputLayout;
    private DrawerLayout drawerLayout;
    private NavigationView navView;
    private String connectionId;
    private SqlEngine engine;
    private DatabaseConnection conn;
    private boolean alive = true;
    private int dp;
    private List<String> cachedTables = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        StrictMode.setThreadPolicy(new StrictMode.ThreadPolicy.Builder().permitAll().build());
        getWindow().setStatusBarColor(android.graphics.Color.parseColor("#0D0D0D"));
        getWindow().getDecorView().setSystemUiVisibility(
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
        getWindow().setNavigationBarColor(android.graphics.Color.parseColor("#0D0D0D"));
        setContentView(R.layout.activity_terminal);
        dp = (int) (getResources().getDisplayMetrics().density + 0.5f);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        inputEditText = findViewById(R.id.inputEditText);
        scrollView = findViewById(R.id.outputScrollView);
        outputLayout = findViewById(R.id.outputLayout);
        drawerLayout = findViewById(R.id.drawerLayout);
        navView = findViewById(R.id.navView);
        drawerLayout.setScrimColor(Color.parseColor("#0D0D0D"));

        connectionId = getIntent().getStringExtra("connectionId");
        if (connectionId == null) { toast("连接信息丢失"); finish(); return; }
        ConnectionManager mgr = new ConnectionManager(this);
        conn = mgr.getConnectionById(connectionId);
        if (conn == null) { toast("连接不存在"); finish(); return; }

        toolbar.setTitle(conn.getName());
        toolbar.setSubtitle(conn.getUser() + "@" + conn.getHost() + ":" + conn.getPort());
        toolbar.setTitleTextAppearance(this, com.google.android.material.R.style.TextAppearance_MaterialComponents_Body2);
        toolbar.setSubtitleTextAppearance(this, com.google.android.material.R.style.TextAppearance_MaterialComponents_Caption);
        toolbar.setNavigationOnClickListener(v -> drawerLayout.openDrawer(navView));

        View header = navView.getHeaderView(0);
        TextView navInfo = header.findViewById(R.id.navConnectionInfo);
        TextView navStatus = header.findViewById(R.id.navStatusText);
        navInfo.setText(conn.getUser() + "@" + conn.getDisplayHost());
        navStatus.setText("● 连接中…");
        navStatus.setTextColor(Color.parseColor("#F59E0B"));

        navView.setNavigationItemSelectedListener(item -> {
            drawerLayout.closeDrawer(navView);
            int id = item.getItemId();
            // 数据库
            if (id == R.id.nav_tables) runCmd("\\dt");
            else if (id == R.id.nav_schemas) runCmd("SELECT schema_name FROM information_schema.schemata ORDER BY schema_name;");
            else if (id == R.id.nav_users) runCmd("SELECT current_user, current_database();");
            else if (id == R.id.nav_version) runCmd("SELECT version();");
            // 备份导出（弹窗选择方式）
            else if (id == R.id.nav_export_ddl) showExportDialog("导出结构 (DDL)", "ddl");
            else if (id == R.id.nav_export_data) showExportDialog("导出数据 (INSERT)", "data");
            else if (id == R.id.nav_export_full) showExportDialog("导出结构+数据", "full");
            // 表管理
            else if (id == R.id.nav_create_table) {
                Intent intent = new Intent(TerminalActivity.this, CreateTableActivity.class);
                intent.putExtra("connectionId", connectionId);
                startActivityForResult(intent, 1001);
            }
            else if (id == R.id.nav_alter_table) pickTableThen("修改表结构", this::showAlterTableDialog);
            else if (id == R.id.nav_drop_table) pickTableThen("删除表", this::confirmDropTable);
            else if (id == R.id.nav_truncate_table) pickTableThen("清空表", this::confirmTruncateTable);
            // 同步
            else if (id == R.id.nav_sync_schema) {
                Intent intent = new Intent(TerminalActivity.this, StructureSyncActivity.class);
                startActivity(intent);
            }
            else if (id == R.id.nav_sync_data) {
                Intent intent = new Intent(TerminalActivity.this, DataSyncActivity.class);
                startActivity(intent);
            }
            // 数据操作
            else if (id == R.id.nav_browse_table) pickTableThen("查看数据", t -> runCmd("SELECT * FROM " + t + " LIMIT 100;"));
            else if (id == R.id.nav_export_table) pickTableThen("导出表数据", this::exportTableData);
            // 工具
            else if (id == R.id.nav_disconnect || id == R.id.nav_back) finishSafe();
            return true;
        });

        toolbar.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == R.id.action_clear) { outputLayout.removeAllViews(); return true; }
            return false;
        });

        engine = new SqlEngine(conn);
        printInfo("Connecting to " + conn.getDisplayHost() + "…");
        engine.connect(new SqlEngine.ConnectCallback() {
            @Override public void onSuccess() {
                if (!alive) return;
                runOnUiThread(() -> {
                    if (!alive) return;
                    navStatus.setText("● Connected");
                    navStatus.setTextColor(Color.parseColor(GREEN));
                    outputLayout.removeAllViews();
                    String banner = "  ╔══════════════════════════════════════╗\n"
                        + "  ║       SQL Studio              ║\n"
                        + "  ╚══════════════════════════════════════╝\n\n"
                        + "  Host     " + conn.getDisplayHost() + "\n"
                        + "  User     " + conn.getUser() + "\n"
                        + "  Database " + conn.getDatabase() + "\n"
                        + "  Time     " + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")) + "\n\n"
                        + "  Type SQL or 'help'";
                    printInfo(banner);
                    refreshTableCache();
                });
            }
            @Override public void onError(Exception e) {
                if (!alive) return;
                runOnUiThread(() -> {
                    if (!alive) return;
                    navStatus.setText("● Failed");
                    navStatus.setTextColor(Color.parseColor(RED));
                    outputLayout.removeAllViews();
                    printError(e.getMessage());
                });
            }
        });

        findViewById(R.id.btnExecute).setOnClickListener(v -> executeSql());

        // ── SQL 自动补全 ──
        SqlAutoCompleteAdapter autoCompleteAdapter = new SqlAutoCompleteAdapter(this, android.R.layout.simple_dropdown_item_1line);
        inputEditText.setAdapter(autoCompleteAdapter);
        inputEditText.setThreshold(1);
        inputEditText.setOnItemClickListener((parent, view, position, id) -> {
            String keyword = (String) parent.getItemAtPosition(position);
            String text = inputEditText.getText().toString();
            int lastSpace = Math.max(text.lastIndexOf(' '), text.lastIndexOf('\n'));
            String prefix = lastSpace >= 0 ? text.substring(0, lastSpace + 1) : "";
            inputEditText.setText(prefix + keyword + " ");
            inputEditText.setSelection(inputEditText.getText().length());
        });
        inputEditText.setOnKeyListener((v, kc, ev) -> {
            if (ev.getAction() == android.view.KeyEvent.ACTION_DOWN) {
                if (kc == android.view.KeyEvent.KEYCODE_ENTER && !ev.isShiftPressed()) {
                    executeSql();
                    return true;
                }
                if (kc == android.view.KeyEvent.KEYCODE_TAB) {
                    if (autoCompleteAdapter != null && autoCompleteAdapter.getCount() > 0) {
                        Object first = autoCompleteAdapter.getItem(0);
                        if (first != null) {
                            String keyword = first.toString();
                            String text = inputEditText.getText().toString();
                            int lastSpace = Math.max(text.lastIndexOf(' '), text.lastIndexOf('\n'));
                            String prefix = lastSpace >= 0 ? text.substring(0, lastSpace + 1) : "";
                            inputEditText.setText(prefix + keyword + " ");
                            inputEditText.setSelection(inputEditText.getText().length());
                        }
                    }
                    return true;
                }
            }
            return false;
        });
    }

    // ── 缓存表列表 ──────────────────────
    private void refreshTableCache() {
        runCmdSilent("SELECT table_name FROM information_schema.tables WHERE table_schema='public' ORDER BY table_name", r -> {
            if (r.isSuccess()) { cachedTables.clear(); for (List<String> row : r.rows) cachedTables.add(row.get(0)); }
        });
    }

    // ── 侧边栏功能 ──────────────────────

    private void exportDDL() {
        printInfo("正在生成 DDL…");
        String sql = "SELECT table_name, 'CREATE TABLE ' || table_name || ' (' || "
            + "string_agg(column_name || ' ' || data_type || "
            + "CASE WHEN character_maximum_length IS NOT NULL THEN '(' || character_maximum_length || ')' ELSE '' END || "
            + "CASE WHEN is_nullable='NO' THEN ' NOT NULL' ELSE '' END, ', ' ORDER BY ordinal_position) || ');' AS ddl "
            + "FROM information_schema.columns WHERE table_schema='public' GROUP BY table_name ORDER BY table_name;";
        runCmd(sql);
    }

    private void exportData() {
        pickTableThen("导出数据", table -> {
            printInfo("正在生成 INSERT 语句…");
            String sql = "SELECT * FROM " + table + ";";
            engine.execute(sql, r -> {
                if (!alive) return;
                runOnUiThread(() -> {
                    if (!alive) return;
                    if (!r.isSuccess()) { printError(r.error); return; }
                    StringBuilder sb = new StringBuilder();
                    for (List<String> row : r.rows) {
                        sb.append("INSERT INTO ").append(table).append(" VALUES (");
                        for (int i = 0; i < row.size(); i++) {
                            if (i > 0) sb.append(", ");
                            String v = row.get(i);
                            if (v == null || v.equals("NULL")) sb.append("NULL");
                            else sb.append("'").append(v.replace("'", "''")).append("'");
                        }
                        sb.append(");\n");
                    }
                    printInfo("-- " + table + " (" + r.rows.size() + " rows)\n" + sb);
                });
            });
        });
    }

    private void exportFull() {
        printInfo("正在导出完整备份…");
        String ddl = "SELECT 'CREATE TABLE ' || table_name || ' (' || "
            + "string_agg(column_name || ' ' || data_type || "
            + "CASE WHEN character_maximum_length IS NOT NULL THEN '(' || character_maximum_length || ')' ELSE '' END || "
            + "CASE WHEN is_nullable='NO' THEN ' NOT NULL' ELSE '' END, ', ' ORDER BY ordinal_position) || ');' AS ddl "
            + "FROM information_schema.columns WHERE table_schema='public' GROUP BY table_name ORDER BY table_name;";
        engine.execute(ddl, r -> {
            if (!alive) return;
            StringBuilder sb = new StringBuilder("-- SQL Studio Full Backup\n-- " + LocalDateTime.now() + "\n-- Database: " + conn.getDatabase() + "\n\n");
            if (r.isSuccess()) {
                for (List<String> row : r.rows) sb.append(row.get(row.size()-1)).append("\n\n");
            }
            String finalDdl = sb.toString();
            if (cachedTables.isEmpty()) {
                runOnUiThread(() -> printInfo(finalDdl + "\n-- No table data to export."));
                return;
            }
            exportTableDataRecursive(new ArrayList<>(cachedTables), finalDdl, new StringBuilder());
        });
    }

    private void exportTableDataRecursive(List<String> tables, String ddl, StringBuilder data) {
        if (tables.isEmpty()) {
            runOnUiThread(() -> printInfo(ddl + "\n" + data));
            return;
        }
        String table = tables.remove(0);
        String sql = "SELECT * FROM " + table + ";";
        engine.execute(sql, r -> {
            StringBuilder sb = new StringBuilder(data);
            sb.append("\n-- Data: ").append(table).append("\n");
            if (r.isSuccess()) {
                for (List<String> row : r.rows) {
                    sb.append("INSERT INTO ").append(table).append(" VALUES (");
                    for (int i = 0; i < row.size(); i++) {
                        if (i > 0) sb.append(", ");
                        String v = row.get(i);
                        if (v == null || v.equals("NULL")) sb.append("NULL");
                        else sb.append("'").append(v.replace("'", "''")).append("'");
                    }
                    sb.append(");\n");
                }
            }
            exportTableDataRecursive(tables, ddl, sb);
        });
    }


    // ── 备份导出弹窗 ───────────────────

    private void showExportDialog(String title, String mode) {
        if ("ddl".equals(mode)) {
            pickTableThen(title, table -> doExport(title, "ddl", table));
        } else if ("data".equals(mode)) {
            pickTableThen(title, table -> doExport(title, "data", table));
        } else {
            doExportFullDialog(title);
        }
    }

    private void doExport(String title, String mode, String table) {
        String sql;
        if ("ddl".equals(mode)) {
            sql = "SELECT 'CREATE TABLE ' || table_name || ' (' || string_agg(column_name || ' ' || data_type || "
                + "CASE WHEN character_maximum_length IS NOT NULL THEN '(' || character_maximum_length || ')' ELSE '' END || "
                + "CASE WHEN is_nullable='NO' THEN ' NOT NULL' ELSE '' END, ', ' ORDER BY ordinal_position) || ');' AS ddl "
                + "FROM information_schema.columns WHERE table_schema='public' AND table_name='" + table + "' GROUP BY table_name;";
        } else {
            sql = "SELECT * FROM " + table + ";";
        }
        printInfo("正在生成 " + title + "…");
        engine.execute(sql, r -> runOnUiThread(() -> {
            if (!r.isSuccess()) { printError(r.error); return; }
            String text;
            if ("ddl".equals(mode)) {
                StringBuilder sb = new StringBuilder("-- " + table + " DDL\n\n");
                for (List<String> row : r.rows) sb.append(row.get(row.size()-1)).append("\n");
                text = sb.toString();
            } else {
                StringBuilder sb = new StringBuilder("-- " + table + " INSERT\n\n");
                for (List<String> row : r.rows) {
                    sb.append("INSERT INTO ").append(table).append(" VALUES (");
                    for (int i = 0; i < row.size(); i++) {
                        if (i > 0) sb.append(", ");
                        String v = row.get(i);
                        if (v == null || v.equals("NULL")) sb.append("NULL");
                        else sb.append("'").append(v.replace("'", "''")).append("'");
                    }
                    sb.append(");\n");
                }
                text = sb.toString();
            }
            showExportChoice(title, text);
        }));
    }

    private void doExportFullDialog(String title) {
        printInfo("正在生成完整备份…");
        String ddl = "SELECT 'CREATE TABLE ' || table_name || ' (' || string_agg(column_name || ' ' || data_type || "
            + "CASE WHEN character_maximum_length IS NOT NULL THEN '(' || character_maximum_length || ')' ELSE '' END || "
            + "CASE WHEN is_nullable='NO' THEN ' NOT NULL' ELSE '' END, ', ' ORDER BY ordinal_position) || ');' AS ddl "
            + "FROM information_schema.columns WHERE table_schema='public' GROUP BY table_name ORDER BY table_name;";
        engine.execute(ddl, r -> {
            if (!alive) return;
            StringBuilder sb = new StringBuilder("-- SQL Studio Full Backup\n-- " + LocalDateTime.now() + "\n-- Database: " + conn.getDatabase() + "\n\n");
            if (r.isSuccess()) { for (List<String> row : r.rows) sb.append(row.get(row.size()-1)).append("\n\n"); }
            showExportChoice(title, sb.toString());
        });
    }

    private void showExportChoice(String title, String text) {
        runOnUiThread(() -> new MaterialAlertDialogBuilder(this)
            .setTitle(title)
            .setItems(new String[]{"保存到文件", "显示文本（可复制）"}, (d, which) -> {
                if (which == 0) {
                    String filename = "export_" + System.currentTimeMillis() + ".sql";
                    java.io.File dir = new java.io.File(getExternalFilesDir(null), "exports");
                    dir.mkdirs();
                    java.io.File file = new java.io.File(dir, filename);
                    try {
                        java.io.FileWriter fw = new java.io.FileWriter(file);
                        fw.write(text);
                        fw.close();
                        toast("已保存: " + file.getAbsolutePath());
                        printSuccess("已导出到 " + file.getAbsolutePath());
                    } catch (Exception e) {
                        toast("保存失败: " + e.getMessage());
                    }
                } else {
                    showTextPreview(title, text);
                }
            })
            .show());
    }

    // ── 文本预览弹窗 ───────────────────

    private void showTextPreview(String title, String text) {
        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
            .setTitle(title)
            .setView(R.layout.dialog_text_preview)
            .setPositiveButton("关闭", null)
            .show();
        EditText etPreview = dialog.findViewById(R.id.etPreview);
        if (etPreview != null) etPreview.setText(text);
        MaterialButton btnCopy = dialog.findViewById(R.id.btnCopyAll);
        if (btnCopy != null) {
            btnCopy.setOnClickListener(v -> {
                ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                cm.setPrimaryClip(ClipData.newPlainText("sql", text));
                toast("已复制到剪贴板");
            });
        }
    }

    // ── 同步功能 ───────────────────────

    private void syncSchema(String table) {
        printInfo("正在获取 " + table + " 结构信息…");
        String sql = "SELECT column_name, data_type, character_maximum_length, is_nullable, column_default, "
            + "col_description((table_schema||'.'||table_name)::regclass, ordinal_position) AS comment "
            + "FROM information_schema.columns WHERE table_schema='public' AND table_name='" + table + "' ORDER BY ordinal_position;";
        engine.execute(sql, r -> runOnUiThread(() -> {
            if (!r.isSuccess()) { printError(r.error); return; }
            StringBuilder sb = new StringBuilder(table + " 结构同步报告\n\n");
            sb.append("-- 生成 DDL\n\n");
            sb.append("CREATE TABLE ").append(table).append(" (\n");
            for (int i = 0; i < r.rows.size(); i++) {
                List<String> row = r.rows.get(i);
                String colName = row.get(0), dataType = row.get(1), maxLen = row.get(2);
                String nullable = row.get(3), defVal = row.get(4), comment = row.get(5);
                sb.append("  ").append(colName).append(" ").append(dataType);
                if (maxLen != null && !maxLen.equals("NULL")) sb.append("(").append(maxLen).append(")");
                if ("NO".equals(nullable)) sb.append(" NOT NULL");
                if (defVal != null && !defVal.equals("NULL")) sb.append(" DEFAULT ").append(defVal);
                if (i < r.rows.size() - 1) sb.append(",");
                sb.append("\n");
                if (comment != null && !comment.equals("NULL"))
                    sb.append("  -- ").append(comment).append("\n");
            }
            sb.append(");\n");

            String idxSql = "SELECT indexname, indexdef FROM pg_indexes WHERE tablename='" + table + "';";
            engine.execute(idxSql, ir -> runOnUiThread(() -> {
                if (ir.isSuccess() && !ir.rows.isEmpty()) {
                    StringBuilder idxSb = new StringBuilder(sb);
                    idxSb.append("\n-- 索引\n");
                    for (List<String> idx : ir.rows) {
                        idxSb.append(idx.get(1)).append(";\n");
                    }
                    showExportChoice(table + " 结构同步", idxSb.toString());
                } else {
                    showExportChoice(table + " 结构同步", sb.toString());
                }
            }));
        }));
    }

    private void syncData(String table) {
        printInfo("正在同步 " + table + " 数据…");
        engine.execute("SELECT * FROM " + table + ";", r -> runOnUiThread(() -> {
            if (!r.isSuccess()) { printError(r.error); return; }
            StringBuilder sb = new StringBuilder("-- " + table + " 数据同步\n-- " + r.rows.size() + " rows\n\n");
            sb.append("TRUNCATE TABLE ").append(table).append(";\n\n");
            for (List<String> row : r.rows) {
                sb.append("INSERT INTO ").append(table).append(" VALUES (");
                for (int i = 0; i < row.size(); i++) {
                    if (i > 0) sb.append(", ");
                    String v = row.get(i);
                    if (v == null || v.equals("NULL")) sb.append("NULL");
                    else sb.append("'").append(v.replace("'", "''")).append("'");
                }
                sb.append(");\n");
            }
            showExportChoice(table + " 数据同步", sb.toString());
        }));
    }

    private final ActivityResultLauncher<Intent> saveFileLauncher =
        registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
            if (result.getResultCode() == RESULT_OK && result.getData() != null && pendingExportContent != null) {
                try {
                    android.net.Uri uri = result.getData().getData();
                    java.io.OutputStream os = getContentResolver().openOutputStream(uri);
                    os.write(pendingExportContent.getBytes("UTF-8"));
                    os.close();
                    printSuccess("已保存到: " + uri.getLastPathSegment());
                } catch (Exception e) {
                    toast("保存失败: " + e.getMessage());
                }
                pendingExportContent = null;
            }
        });

    // ── Activity Result ─────────────────

    @Override
    protected void onActivityResult(int requestCode, int resultCode, android.content.Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == 1001 && resultCode == RESULT_OK && data != null) {
            String sql = data.getStringExtra("sql");
            if (sql != null) { printSuccess("表已创建"); printInfo(sql); refreshTableCache(); }
        }
    }

    private void showAlterTableDialog(String table) {
        runCmdSilent("SELECT column_name, data_type, character_maximum_length, is_nullable, column_default FROM information_schema.columns WHERE table_name='" + table + "' AND table_schema='public' ORDER BY ordinal_position;", r -> {
            runOnUiThread(() -> {
                if (!r.isSuccess()) { printError(r.error); return; }
                StringBuilder info = new StringBuilder(table + " 当前结构:\n\n");
                for (List<String> row : r.rows) {
                    info.append("  ").append(row.get(0)).append("  ").append(row.get(1));
                    if (row.get(2) != null && !row.get(2).equals("NULL")) info.append("(").append(row.get(2)).append(")");
                    info.append("  ").append(row.get(3).equals("NO") ? "NOT NULL" : "NULLABLE");
                    if (row.get(4) != null && !row.get(4).equals("NULL")) info.append("  DEFAULT ").append(row.get(4));
                    info.append("\n");
                }
                info.append("\n输入 ALTER TABLE 语句，例如:\n");
                info.append("  ALTER TABLE ").append(table).append(" ADD COLUMN new_col VARCHAR(255);\n");
                info.append("  ALTER TABLE ").append(table).append(" DROP COLUMN old_col;\n");
                info.append("  ALTER TABLE ").append(table).append(" ALTER COLUMN col TYPE TEXT;");
                printInfo(info.toString());
                inputEditText.requestFocus();
            });
        });
    }

    private void confirmDropTable(String table) {
        new MaterialAlertDialogBuilder(this)
            .setTitle("删除表")
            .setMessage("确定要删除表 \"" + table + "\" 吗？\n此操作不可撤销！")
            .setPositiveButton("删除", (d, w) -> {
                String sql = "DROP TABLE " + table + ";";
                printPrompt(sql);
                engine.execute(sql, r -> runOnUiThread(() -> {
                    renderResult(r);
                    if (r.isSuccess()) { printSuccess("Table " + table + " dropped"); refreshTableCache(); }
                }));
            })
            .setNegativeButton("取消", null)
            .show();
    }

    private void confirmTruncateTable(String table) {
        new MaterialAlertDialogBuilder(this)
            .setTitle("清空表")
            .setMessage("确定要清空表 \"" + table + "\" 的所有数据吗？")
            .setPositiveButton("清空", (d, w) -> {
                String sql = "TRUNCATE TABLE " + table + ";";
                printPrompt(sql);
                engine.execute(sql, r -> runOnUiThread(() -> renderResult(r)));
            })
            .setNegativeButton("取消", null)
            .show();
    }

    private void exportTableData(String table) {
        printInfo("正在导出 " + table + " 数据…");
        engine.execute("SELECT * FROM " + table + ";", r -> {
            if (!alive) return;
            runOnUiThread(() -> {
                if (!r.isSuccess()) { printError(r.error); return; }
                StringBuilder sb = new StringBuilder("-- " + table + " (" + r.rows.size() + " rows)\n");
                for (List<String> row : r.rows) {
                    sb.append("INSERT INTO ").append(table).append(" VALUES (");
                    for (int i = 0; i < row.size(); i++) {
                        if (i > 0) sb.append(", ");
                        String v = row.get(i);
                        if (v == null || v.equals("NULL")) sb.append("NULL");
                        else sb.append("'").append(v.replace("'", "''")).append("'");
                    }
                    sb.append(");\n");
                }
                printInfo(sb.toString());
            });
        });
    }

    // ── 表选择弹窗 ──────────────────────
    private void pickTableThen(String title, TableAction action) {
        if (cachedTables.isEmpty()) {
            runCmdSilent("SELECT table_name FROM information_schema.tables WHERE table_schema='public' ORDER BY table_name;", r -> {
                runOnUiThread(() -> {
                    if (!r.isSuccess()) { printError(r.error); return; }
                    cachedTables.clear();
                    for (List<String> row : r.rows) cachedTables.add(row.get(0));
                    showTablePicker(title, action);
                });
            });
        } else {
            showTablePicker(title, action);
        }
    }

    private void showTablePicker(String title, TableAction action) {
        if (cachedTables.isEmpty()) { printInfo("没有找到表"); return; }
        String[] tables = cachedTables.toArray(new String[0]);
        new MaterialAlertDialogBuilder(this)
            .setTitle(title)
            .setItems(tables, (d, which) -> action.run(tables[which]))
            .setNegativeButton("取消", null)
            .show();
    }

    interface TableAction { void run(String table); }

    // ── SQL 执行 ─────────────────────────

    private interface SafeAction { void run(); }

    private void runCmd(String sql) {
        printPrompt(sql);
        if (engine == null || !engine.isConnected()) { printError("Not connected"); return; }
        checkDangerousSql(sql, () -> engine.execute(sql, r -> { if (alive) runOnUiThread(() -> { if (alive) { renderResult(r); scrollToBottom(); } }); }));
    }

    private void runCmdSilent(String sql, SqlEngine.QueryCallback cb) {
        if (engine == null || !engine.isConnected()) return;
        engine.execute(sql, cb);
    }

    private void executeSql() {
        String sql = inputEditText.getText().toString().trim();
        if (sql.isEmpty()) return;
        inputEditText.setText("");
        printPrompt(sql);
        if (sql.equalsIgnoreCase("help")) { printInfo("Commands: \\dt \\d<table> help clear quit"); return; }
        if (sql.equalsIgnoreCase("clear")) { outputLayout.removeAllViews(); return; }
        if (sql.equalsIgnoreCase("quit")) { finishSafe(); return; }
        if (engine == null || !engine.isConnected()) { printError("Not connected"); return; }
        checkDangerousSql(sql, () -> engine.execute(sql, r -> { if (alive) runOnUiThread(() -> { if (alive) { renderResult(r); scrollToBottom(); } }); }));
    }

    // ── 危险 SQL 检测 ───────────────────

    private void checkDangerousSql(String sql, SafeAction action) {
        String upper = sql.toUpperCase().trim();
        String warning = null;

        if (upper.startsWith("DELETE") && !upper.contains("WHERE")) {
            warning = "DELETE 没有 WHERE 条件\n将删除该表所有数据！";
        }
        else if (upper.startsWith("UPDATE") && !upper.contains("WHERE")) {
            warning = "UPDATE 没有 WHERE 条件\n将更新该表所有数据！";
        }
        else if (upper.startsWith("TRUNCATE")) {
            warning = "TRUNCATE 将清空表数据\n不可回滚！";
        }
        else if (upper.startsWith("DROP ")) {
            warning = "DROP 操作将永久删除对象\n不可撤销！";
        }
        else if (upper.startsWith("ALTER ") && upper.contains("DROP COLUMN")) {
            warning = "将删除列及其所有数据\n不可撤销！";
        }

        if (warning != null) {
            String w = warning;
            runOnUiThread(() -> new MaterialAlertDialogBuilder(this)
                .setTitle("确认执行")
                .setMessage(w + "\n\n" + sql)
                .setPositiveButton("执行", (d, v) -> action.run())
                .setNegativeButton("取消", (d, v) -> printInfo("已取消"))
                .show());
        } else {
            action.run();
        }
    }

    // ── 渲染 ─────────────────────────────

    private void renderResult(SqlEngine.QueryResult r) {
        try {
            if (!r.isSuccess()) { printError(r.error); return; }
            if (r.columns.isEmpty() && r.rows.isEmpty()) {
                String msg = r.affectedRows > 0 ? r.affectedRows + " rows affected" : "Query OK";
                printSuccess(msg + "  " + r.executionTimeMs + "ms");
            } else {
                printSuccess(r.rowCount + " rows  " + r.executionTimeMs + "ms");
                renderTable(r);
            }
        } catch (Exception e) { printError("Render: " + e.getMessage()); }
    }

    private void renderTable(SqlEngine.QueryResult r) {
        if (r.columns.isEmpty()) return;
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setColor(Color.parseColor(BG_CARD));
        cardBg.setCornerRadius(8*dp);
        cardBg.setStroke(1*dp, Color.parseColor("#2A2A2E"));
        card.setBackground(cardBg);

        LinearLayout headerRow = new LinearLayout(this);
        headerRow.setOrientation(LinearLayout.HORIZONTAL);
        GradientDrawable hBg = new GradientDrawable();
        hBg.setColor(Color.parseColor(BG_HEADER));
        hBg.setCornerRadii(new float[]{8*dp,8*dp,8*dp,8*dp,0,0,0,0});
        headerRow.setBackground(hBg);
        headerRow.setPadding(4*dp,8*dp,4*dp,8*dp);
        for (String col : r.columns) { TextView tv = mkCell(col, GREEN, true); headerRow.addView(tv, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT)); }
        card.addView(headerRow);

        for (int i = 0; i < r.rows.size(); i++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setBackgroundColor(Color.parseColor(i%2==0 ? BG : "#111113"));
            row.setPadding(4*dp,6*dp,4*dp,6*dp);
            for (String val : r.rows.get(i)) {
                String c = (val==null||val.equals("NULL")) ? FG_DIM : FG;
                TextView tv = mkCell(val!=null?val:"NULL", c, false);
                row.addView(tv, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));
            }
            card.addView(row);
        }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = 4*dp; lp.bottomMargin = 8*dp;
        card.setLayoutParams(lp);
        HorizontalScrollView hScroll = new HorizontalScrollView(this);
        hScroll.addView(card);
        outputLayout.addView(hScroll);
    }

    private TextView mkCell(String t, String c, boolean bold) {
        TextView tv = new TextView(this);
        tv.setText(t); tv.setTextColor(Color.parseColor(c));
        tv.setTypeface(Typeface.MONOSPACE, bold ? Typeface.BOLD : Typeface.NORMAL);
        tv.setTextSize(12); tv.setPadding(8*dp,4*dp,8*dp,4*dp);
        tv.setMaxLines(10); tv.setEllipsize(android.text.TextUtils.TruncateAt.END);
        tv.setMinWidth(120*dp);
        return tv;
    }

    // ── 输出 ─────────────────────────────
    private void printPrompt(String sql) { outputLayout.addView(mkBlock("→ "+sql, GREEN, null)); scrollToBottom(); }
    private void printInfo(String t) { outputLayout.addView(mkBlock(t, FG, null)); scrollToBottom(); }
    private void printError(String t) { outputLayout.addView(mkBlock("✗ "+t, RED, "#1AEF4444")); scrollToBottom(); }
    private void printSuccess(String t) { outputLayout.addView(mkBlock("✓ "+t, GREEN, "#1A3ECF8E")); scrollToBottom(); }

    private TextView mkBlock(String text, String fg, String bg) {
        TextView tv = new TextView(this);
        tv.setText(text); tv.setTextColor(Color.parseColor(fg));
        tv.setTypeface(Typeface.MONOSPACE); tv.setTextSize(13); tv.setLineSpacing(4f,1f);
        tv.setPadding(14*dp,10*dp,14*dp,10*dp);
        GradientDrawable d = new GradientDrawable();
        d.setCornerRadius(8*dp);
        d.setColor(Color.parseColor(bg != null ? bg : BG_CARD));
        tv.setBackground(d);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = 3*dp; lp.bottomMargin = 3*dp;
        tv.setLayoutParams(lp);
        return tv;
    }

    // ── 工具 ─────────────────────────────
    private void scrollToBottom() { if (scrollView!=null) scrollView.post(() -> scrollView.fullScroll(ScrollView.FOCUS_DOWN)); }
    private void toast(String m) { runOnUiThread(() -> Toast.makeText(this,m,Toast.LENGTH_LONG).show()); }
    private void finishSafe() { if (engine!=null) engine.disconnect(); finish(); }

    @Override protected void onDestroy() { alive=false; super.onDestroy(); if(engine!=null) engine.disconnect(); }

    @Override public void onBackPressed() {
        if (drawerLayout!=null && drawerLayout.isDrawerOpen(navView)) drawerLayout.closeDrawer(navView);
        else new MaterialAlertDialogBuilder(this).setTitle("断开连接").setMessage("是否断开？")
            .setPositiveButton("断开",(d,w)->finishSafe()).setNegativeButton("取消",null).show();
    }
}
