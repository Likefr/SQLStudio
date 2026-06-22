package com.likefr.sqlstudio;

import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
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
import java.io.File;
import java.io.FileWriter;
import java.io.OutputStream;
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

import java.io.BufferedWriter;
import java.io.OutputStreamWriter;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import com.likefr.sqlstudio.widget.DraggableTableView;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

public class TerminalActivity extends AppCompatActivity {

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

    private final ActivityResultLauncher<Intent> saveFileLauncher =
        registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
            if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                Uri uri = result.getData().getData();
                onSaveFileResult(uri);
            }
        });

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
            if (id == R.id.nav_tables) runCmd("\\dt");
            else if (id == R.id.nav_schemas) runCmd("SELECT schema_name FROM information_schema.schemata ORDER BY schema_name;");
            else if (id == R.id.nav_users) runCmd("SELECT current_user, current_database();");
            else if (id == R.id.nav_version) runCmd("SELECT version();");
            else if (id == R.id.nav_create_table) {
                Intent intent = new Intent(TerminalActivity.this, CreateTableActivity.class);
                intent.putExtra("connectionId", connectionId);
                startActivityForResult(intent, 1001);
            }
            else if (id == R.id.nav_alter_table) pickTableThen("修改表结构", this::showAlterTableDialog);
            else if (id == R.id.nav_drop_table) pickTableThen("删除表", this::confirmDropTable);
            else if (id == R.id.nav_truncate_table) pickTableThen("清空表", this::confirmTruncateTable);
            else if (id == R.id.nav_browse_table) pickTableThen("查看数据", t -> runCmd("SELECT * FROM " + t + " LIMIT 100;"));
            else if (id == R.id.nav_export_ddl) pickTableThen("导出结构 (DDL)", table -> doExport("导出结构 (DDL)", "ddl", table));
            else if (id == R.id.nav_export_data) pickTableThen("导出数据 (INSERT)", table -> doExport("导出数据 (INSERT)", "data", table));
            else if (id == R.id.nav_export_full) doExportFull();
            else if (id == R.id.nav_sync_schema) startActivity(new Intent(TerminalActivity.this, StructureSyncActivity.class));
            else if (id == R.id.nav_sync_data) startActivity(new Intent(TerminalActivity.this, DataSyncActivity.class));
            else if (id == R.id.nav_er_diagram) {
                Intent erIntent = new Intent(TerminalActivity.this, ErDiagramActivity.class);
                erIntent.putExtra("connectionId", connectionId);
                startActivity(erIntent);
            }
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
                if (kc == android.view.KeyEvent.KEYCODE_ENTER && !ev.isShiftPressed()) { executeSql(); return true; }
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

    private void refreshTableCache() {
        runCmdSilent("SELECT table_name FROM information_schema.tables WHERE table_schema='public' ORDER BY table_name", r -> {
            if (r.isSuccess()) { cachedTables.clear(); for (List<String> row : r.rows) cachedTables.add(row.get(0)); }
        });
    }

    // ── 导出备份（流式写入，支持大数据）─────

    private static final int BATCH_SIZE = 1000;
    private int exportTotal = 0;
    private int exportDone = 0;
    private String exportMode = "";  // "single" or "full"
    private String exportSubMode = "";  // "ddl" or "data"
    private String exportTableName = "";
    private Uri exportUri = null;

    /** 先选文件，再后台流式写入 */
    private void doExport(String title, String mode, String table) {
        exportMode = "single";
        exportSubMode = mode;
        exportTableName = table;
        String filename = table + "_" + mode + "_" + System.currentTimeMillis() + ".sql";
        askSaveFile(filename);
    }

    private void doExportFull() {
        exportMode = "full";
        String filename = conn.getDatabase() + "_full_backup_" + System.currentTimeMillis() + ".sql";
        askSaveFile(filename);
    }

    private void askSaveFile(String filename) {
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/sql");
        intent.putExtra(Intent.EXTRA_TITLE, filename);
        saveFileLauncher.launch(intent);
    }

    /** File picker result → start streaming export */
    private void onSaveFileResult(Uri uri) {
        exportUri = uri;
        exportDone = 0;
        if ("single".equals(exportMode)) {
            printInfo("正在备份: " + exportTableName + "…");
            new Thread(() -> streamExportSingle(exportTableName, uri)).start();
        } else {
            printInfo("正在备份: 获取表列表…");
            new Thread(() -> streamExportFull(uri)).start();
        }
    }

    /** Single table streaming export */
    private void streamExportSingle(String table, Uri uri) {
        try {
            Connection jdbc = engine.getConnection();
            if (jdbc == null) { runOnUiThread(() -> printError("未连接")); return; }

            OutputStream os = getContentResolver().openOutputStream(uri);
            BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(os, "UTF-8"));

            writer.write("-- SQL Studio Export\n");
            writer.write("-- Table: " + table + "\n");
            writer.write("-- Time: " + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")) + "\n\n");

            if ("ddl".equals(exportSubMode)) {
                // DDL only
                String ddlSql = "SELECT 'CREATE TABLE ' || table_name || ' (' || string_agg(column_name || ' ' || data_type || "
                    + "CASE WHEN character_maximum_length IS NOT NULL THEN '(' || character_maximum_length || ')' ELSE '' END || "
                    + "CASE WHEN is_nullable='NO' THEN ' NOT NULL' ELSE '' END, ', ' ORDER BY ordinal_position) || ');' AS ddl "
                    + "FROM information_schema.columns WHERE table_schema='public' AND table_name='" + table + "' GROUP BY table_name;";
                try (Statement ds = jdbc.createStatement(); ResultSet drs = ds.executeQuery(ddlSql)) {
                    while (drs.next()) writer.write(drs.getString(1) + "\n");
                }
                writer.flush(); writer.close(); os.close();
                runOnUiThread(() -> { printSuccess("备份完成: " + table + " 结构"); toast("已保存"); });
                return;
            }

            // Data export - count first
            long totalRows = 0;
            try (Statement cs = jdbc.createStatement();
                 ResultSet crs = cs.executeQuery("SELECT COUNT(*) FROM " + table)) {
                if (crs.next()) totalRows = crs.getLong(1);
            }
            writer.write("-- Rows: " + totalRows + "\n\n");

            // Stream data in batches
            long exported = 0;
            Statement stmt = jdbc.createStatement(ResultSet.TYPE_FORWARD_ONLY, ResultSet.CONCUR_READ_ONLY);
            stmt.setFetchSize(BATCH_SIZE);
            ResultSet rs = stmt.executeQuery("SELECT * FROM " + table);
            java.sql.ResultSetMetaData meta = rs.getMetaData();
            int colCount = meta.getColumnCount();

            while (rs.next()) {
                StringBuilder sb = new StringBuilder();
                sb.append("INSERT INTO ").append(table).append(" VALUES (");
                for (int i = 1; i <= colCount; i++) {
                    if (i > 1) sb.append(", ");
                    String v = rs.getString(i);
                    if (rs.wasNull() || v == null) {
                        sb.append("NULL");
                    } else {
                        sb.append("'").append(v.replace("'", "''")).append("'");
                    }
                }
                sb.append(");\n");
                writer.write(sb.toString());

                exported++;
                if (exported % BATCH_SIZE == 0) {
                    writer.flush();
                    long e = exported;
                    long t = totalRows;
                    runOnUiThread(() -> printInfo("正在备份: " + table + " " + e + "/" + t + " 行"));
                }
            }

            rs.close();
            stmt.close();
            writer.flush();
            writer.close();
            os.close();

            long finalExported = exported;
            runOnUiThread(() -> {
                printSuccess("备份完成: " + table + " (" + finalExported + " 行)");
                toast("已保存: " + finalExported + " 行");
            });
        } catch (Exception e) {
            runOnUiThread(() -> printError("备份失败: " + e.getMessage()));
        }
    }

    /** Full backup streaming export */
    private void streamExportFull(Uri uri) {
        try {
            Connection jdbc = engine.getConnection();
            if (jdbc == null) { runOnUiThread(() -> printError("未连接")); return; }

            OutputStream os = getContentResolver().openOutputStream(uri);
            BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(os, "UTF-8"));

            writer.write("-- SQL Studio Full Backup\n");
            writer.write("-- Database: " + conn.getDatabase() + "\n");
            writer.write("-- Time: " + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")) + "\n\n");

            // 1. DDL for all tables
            String ddlSql = "SELECT table_name, 'CREATE TABLE ' || table_name || ' (' || "
                + "string_agg(column_name || ' ' || data_type || "
                + "CASE WHEN character_maximum_length IS NOT NULL THEN '(' || character_maximum_length || ')' ELSE '' END || "
                + "CASE WHEN is_nullable='NO' THEN ' NOT NULL' ELSE '' END, ', ' ORDER BY ordinal_position) || ');' AS ddl "
                + "FROM information_schema.columns WHERE table_schema='public' GROUP BY table_name ORDER BY table_name;";
            try (Statement ds = jdbc.createStatement(); ResultSet drs = ds.executeQuery(ddlSql)) {
                while (drs.next()) {
                    writer.write("-- DDL: " + drs.getString(1) + "\n");
                    writer.write(drs.getString(2) + "\n\n");
                }
            }

            // 2. Data for each table, streamed
            int totalTables = cachedTables.size();
            for (int i = 0; i < totalTables; i++) {
                if (!alive) break;
                String table = cachedTables.get(i);
                int idx = i + 1;
                runOnUiThread(() -> printInfo("正在备份: " + table + " (" + idx + "/" + totalTables + ")"));

                writer.write("-- Data: " + table + "\n");

                long exported = 0;
                Statement stmt = jdbc.createStatement(ResultSet.TYPE_FORWARD_ONLY, ResultSet.CONCUR_READ_ONLY);
                stmt.setFetchSize(BATCH_SIZE);
                ResultSet rs;
                try {
                    rs = stmt.executeQuery("SELECT * FROM " + table);
                } catch (Exception e) {
                    writer.write("-- Error: " + e.getMessage() + "\n\n");
                    stmt.close();
                    continue;
                }

                java.sql.ResultSetMetaData meta = rs.getMetaData();
                int colCount = meta.getColumnCount();
                boolean hasData = false;

                while (rs.next()) {
                    hasData = true;
                    StringBuilder sb = new StringBuilder();
                    sb.append("INSERT INTO ").append(table).append(" VALUES (");
                    for (int c = 1; c <= colCount; c++) {
                        if (c > 1) sb.append(", ");
                        String v = rs.getString(c);
                        if (rs.wasNull() || v == null) {
                            sb.append("NULL");
                        } else {
                            sb.append("'").append(v.replace("'", "''")).append("'");
                        }
                    }
                    sb.append(");\n");
                    writer.write(sb.toString());

                    exported++;
                    if (exported % BATCH_SIZE == 0) {
                        writer.flush();
                        long e = exported;
                        runOnUiThread(() -> printInfo("正在备份: " + table + " " + e + " 行"));
                    }
                }

                if (!hasData) writer.write("-- (empty)\n");
                writer.write("\n");

                rs.close();
                stmt.close();

                long finalExported = exported;
                runOnUiThread(() -> printSuccess("✓ " + table + " (" + finalExported + " 行)"));
            }

            writer.flush();
            writer.close();
            os.close();

            runOnUiThread(() -> {
                printSuccess("备份完成! 共 " + totalTables + " 张表");
                toast("全量备份完成");
            });
        } catch (Exception e) {
            runOnUiThread(() -> printError("备份失败: " + e.getMessage()));
        }
    }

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
            .setTitle("删除表").setMessage("确定要删除表 \"" + table + "\" 吗？\n此操作不可撤销！")
            .setPositiveButton("删除", (d, w) -> {
                String sql = "DROP TABLE " + table + ";";
                printPrompt(sql);
                engine.execute(sql, r -> runOnUiThread(() -> { renderResult(r); if (r.isSuccess()) { printSuccess("Table " + table + " dropped"); refreshTableCache(); } }));
            }).setNegativeButton("取消", null).show();
    }

    private void confirmTruncateTable(String table) {
        new MaterialAlertDialogBuilder(this)
            .setTitle("清空表").setMessage("确定要清空表 \"" + table + "\" 的所有数据吗？")
            .setPositiveButton("清空", (d, w) -> {
                String sql = "TRUNCATE TABLE " + table + ";";
                printPrompt(sql);
                engine.execute(sql, r -> runOnUiThread(() -> renderResult(r)));
            }).setNegativeButton("取消", null).show();
    }

    // ── 表选择弹窗 ──────────────────────
    private void pickTableThen(String title, TableAction action) {
        if (cachedTables.isEmpty()) {
            runCmdSilent("SELECT table_name FROM information_schema.tables WHERE table_schema='public' ORDER BY table_name;", r -> runOnUiThread(() -> {
                if (!r.isSuccess()) { printError(r.error); return; }
                cachedTables.clear();
                for (List<String> row : r.rows) cachedTables.add(row.get(0));
                showTablePicker(title, action);
            }));
        } else showTablePicker(title, action);
    }

    private void showTablePicker(String title, TableAction action) {
        if (cachedTables.isEmpty()) { printInfo("没有找到表"); return; }
        new MaterialAlertDialogBuilder(this).setTitle(title)
            .setItems(cachedTables.toArray(new String[0]), (d, which) -> action.run(cachedTables.get(which)))
            .setNegativeButton("取消", null).show();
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

    private void checkDangerousSql(String sql, SafeAction action) {
        String upper = sql.toUpperCase().trim();
        String warning = null;
        if (upper.startsWith("DELETE") && !upper.contains("WHERE")) warning = "DELETE 没有 WHERE 条件\n将删除该表所有数据！";
        else if (upper.startsWith("UPDATE") && !upper.contains("WHERE")) warning = "UPDATE 没有 WHERE 条件\n将更新该表所有数据！";
        else if (upper.startsWith("TRUNCATE")) warning = "TRUNCATE 将清空表数据\n不可回滚！";
        else if (upper.startsWith("DROP ")) warning = "DROP 操作将永久删除对象\n不可撤销！";
        else if (upper.startsWith("ALTER ") && upper.contains("DROP COLUMN")) warning = "将删除列及其所有数据\n不可撤销！";
        if (warning != null) {
            String w = warning;
            runOnUiThread(() -> new MaterialAlertDialogBuilder(this).setTitle("确认执行").setMessage(w + "\n\n" + sql)
                .setPositiveButton("执行", (d, v) -> action.run()).setNegativeButton("取消", (d, v) -> printInfo("已取消")).show());
        } else action.run();
    }

    // ── 渲染 ─────────────────────────────

    private void renderResult(SqlEngine.QueryResult r) {
        try {
            if (!r.isSuccess()) { printError(r.error); return; }
            if (r.columns.isEmpty() && r.rows.isEmpty()) {
                String msg = r.affectedRows > 0 ? r.affectedRows + " rows affected" : "Query OK";
                printSuccess(msg + "  " + r.executionTimeMs + "ms");
            } else { printSuccess(r.rowCount + " rows  " + r.executionTimeMs + "ms"); renderTable(r); }
        } catch (Exception e) { printError("Render: " + e.getMessage()); }
    }

    private void renderTable(SqlEngine.QueryResult r) {
        if (r.columns.isEmpty()) return;
        // 限制行数，避免过多渲染
        int maxRows = Math.min(r.rows.size(), 500);
        List<List<String>> displayRows = r.rows.subList(0, maxRows);
        DraggableTableView tableView = new DraggableTableView(this);
        tableView.setData(r.columns, displayRows);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = 4*dp; lp.bottomMargin = 8*dp;
        tableView.setLayoutParams(lp);
        HorizontalScrollView hScroll = new HorizontalScrollView(this);
        hScroll.addView(tableView); outputLayout.addView(hScroll);
        if (maxRows < r.rows.size()) printInfo("(仅显示前 " + maxRows + " 行)");
    }

    private TextView mkCell(String t, String c, boolean bold) {
        TextView tv = new TextView(this);
        tv.setText(t); tv.setTextColor(Color.parseColor(c));
        tv.setTypeface(Typeface.MONOSPACE, bold ? Typeface.BOLD : Typeface.NORMAL);
        tv.setTextSize(12); tv.setPadding(8*dp,4*dp,8*dp,4*dp);
        tv.setMaxLines(10); tv.setEllipsize(android.text.TextUtils.TruncateAt.END); tv.setMinWidth(120*dp);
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
        GradientDrawable d = new GradientDrawable(); d.setCornerRadius(8*dp);
        d.setColor(Color.parseColor(bg != null ? bg : BG_CARD)); tv.setBackground(d);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = 3*dp; lp.bottomMargin = 3*dp; tv.setLayoutParams(lp);
        return tv;
    }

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
