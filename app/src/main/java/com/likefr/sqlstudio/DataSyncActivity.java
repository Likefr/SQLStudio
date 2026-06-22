package com.likefr.sqlstudio;

import android.app.AlertDialog;
import android.content.ClipboardManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.MenuItem;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.likefr.sqlstudio.data.ConnectionManager;
import com.likefr.sqlstudio.data.DatabaseConnection;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.Statement;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class DataSyncActivity extends AppCompatActivity {

    private Spinner spSource, spTarget;
    private LinearLayout tableListLayout, optionBar, bottomBar;
    private ProgressBar progressBar;
    private CheckBox cbSelectAll, cbSyncDelete, cbBulkInsert;
    private AlertDialog progressDialog;
    private TextView progressText;
    private ProgressBar progressPBar;
    private float density;

    private List<DatabaseConnection> connections;
    private List<TableCompareResult> compareResults = new ArrayList<>();
    private Map<String, CheckBox> tableCheckBoxes = new LinkedHashMap<>();
    private boolean syncDelete = false;
    private boolean useBulkInsert = true;

    // Execution state (instance fields to avoid lambda capture issues)
    private int execDone = 0;
    private int execFailed = 0;
    private int execTotal = 0;
    private StringBuilder execFailMsg = new StringBuilder();

    // Colors (Tokyo Night)
    private static final int C_SURFACE = 0xFF24283B;
    private static final int C_TEXT = 0xFFC0CAF5;
    private static final int C_TEXT_DIM = 0xFF565F89;
    private static final int C_GREEN = 0xFF9ECE6A;
    private static final int C_RED = 0xFFF7768E;
    private static final int C_YELLOW = 0xFFE0AF68;

    // Data class for table comparison result
    private static class TableCompareResult {
        String tableName;
        String sourceDb;
        String targetDb;
        long sourceRowCount;
        long targetRowCount;
        List<String> pkColumns = new ArrayList<>();
        boolean hasPk;
        int insertCount;
        int updateCount;
        int deleteCount;
        int sameCount;
        boolean error;
        String errorMsg;
        boolean useFallback; // no PK -> truncate+insert
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        density = getResources().getDisplayMetrics().density;
        setContentView(R.layout.activity_data_sync);

        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle("数据同步");
        }

        spSource = findViewById(R.id.spSource);
        spTarget = findViewById(R.id.spTarget);
        progressBar = findViewById(R.id.progressBar);
        tableListLayout = findViewById(R.id.tableListLayout);
        optionBar = findViewById(R.id.optionBar);
        cbSelectAll = findViewById(R.id.cbSelectAll);
        cbSyncDelete = findViewById(R.id.cbSyncDelete);
        bottomBar = findViewById(R.id.bottomBar);

        connections = new ConnectionManager(this).getConnections();
        if (connections.isEmpty()) {
            Toast.makeText(this, "没有已保存的连接", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        List<String> names = new ArrayList<>();
        for (DatabaseConnection c : connections) {
            names.add(c.getName() + " (" + c.getDisplayHost() + ")");
        }
        ArrayAdapter<String> srcAdapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, names);
        srcAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spSource.setAdapter(srcAdapter);

        List<String> tgtNames = new ArrayList<>();
        tgtNames.add("-- 请选择目标连接 --");
        tgtNames.addAll(names);
        ArrayAdapter<String> tgtAdapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, tgtNames);
        tgtAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spTarget.setAdapter(tgtAdapter);
        spTarget.setSelection(0);

        cbSyncDelete.setOnCheckedChangeListener((btn, checked) -> syncDelete = checked);
        cbSelectAll.setOnCheckedChangeListener((btn, checked) -> {
            for (CheckBox cb : tableCheckBoxes.values()) cb.setChecked(checked);
        });

        cbBulkInsert = findViewById(R.id.cbBulkInsert);
        cbBulkInsert.setOnCheckedChangeListener((btn, checked) -> useBulkInsert = checked);

        findViewById(R.id.btnLoadTables).setOnClickListener(v -> loadAndCompare());
        findViewById(R.id.btnPreviewSql).setOnClickListener(v -> previewSql());
        findViewById(R.id.btnExecute).setOnClickListener(v -> confirmExecute());
    }

    // ======================== Load & Compare ========================

    private void loadAndCompare() {
        int srcIdx = spSource.getSelectedItemPosition();
        int tgtIdx = spTarget.getSelectedItemPosition();
        if (connections.isEmpty() || srcIdx < 0) {
            Toast.makeText(this, "请选择源连接", Toast.LENGTH_SHORT).show();
            return;
        }
        if (tgtIdx <= 0) {
            Toast.makeText(this, "请选择目标连接", Toast.LENGTH_SHORT).show();
            return;
        }
        if (srcIdx == tgtIdx - 1) {
            Toast.makeText(this, "源和目标不能相同", Toast.LENGTH_SHORT).show();
            return;
        }

        DatabaseConnection source = connections.get(srcIdx);
        DatabaseConnection target = connections.get(tgtIdx - 1);

        progressBar.setVisibility(View.VISIBLE);
        tableListLayout.removeAllViews();
        tableCheckBoxes.clear();
        compareResults.clear();
        bottomBar.setVisibility(View.GONE);
        optionBar.setVisibility(View.GONE);

        new Thread(() -> {
            try {
                Class.forName("org.postgresql.Driver");
                Connection srcConn = DriverManager.getConnection(
                        source.getJdbcUrl(), source.getUser(), source.getPassword());
                Connection tgtConn = DriverManager.getConnection(
                        target.getJdbcUrl(), target.getUser(), target.getPassword());

                Set<String> srcTables = getTableNames(srcConn);
                Set<String> tgtTables = getTableNames(tgtConn);

                List<TableCompareResult> results = new ArrayList<>();
                for (String table : srcTables) {
                    TableCompareResult r = new TableCompareResult();
                    r.tableName = table;
                    r.sourceDb = source.getName();
                    r.targetDb = target.getName();
                    try {
                        r.pkColumns = getPrimaryKeyColumns(srcConn, table);
                        r.hasPk = !r.pkColumns.isEmpty();
                        r.sourceRowCount = countRows(srcConn, table);
                        r.targetRowCount = tgtTables.contains(table) ? countRows(tgtConn, table) : 0;

                        if (r.hasPk) {
                            compareData(srcConn, tgtConn, r);
                        } else {
                            r.useFallback = true;
                            r.insertCount = (int) r.sourceRowCount;
                            r.updateCount = 0;
                            r.deleteCount = 0;
                            r.sameCount = 0;
                        }
                    } catch (Exception e) {
                        r.error = true;
                        r.errorMsg = e.getMessage();
                    }
                    results.add(r);
                }

                srcConn.close();
                tgtConn.close();

                runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);
                    compareResults = results;
                    buildCompareCards();
                    optionBar.setVisibility(View.VISIBLE);
                    bottomBar.setVisibility(View.VISIBLE);
                    Toast.makeText(this, "已对比 " + results.size() + " 张表", Toast.LENGTH_SHORT).show();
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);
                    Toast.makeText(this, "对比失败: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
            }
        }).start();
    }

    private Set<String> getTableNames(Connection conn) throws Exception {
        Set<String> names = new HashSet<>();
        ResultSet rs = conn.getMetaData().getTables(null, "public", null, new String[]{"TABLE"});
        while (rs.next()) names.add(rs.getString("TABLE_NAME"));
        rs.close();
        return names;
    }

    private long countRows(Connection conn, String table) throws Exception {
        Statement stmt = conn.createStatement();
        ResultSet rs = stmt.executeQuery("SELECT COUNT(*) FROM \"" + table + "\"");
        rs.next();
        long count = rs.getLong(1);
        rs.close();
        stmt.close();
        return count;
    }

    private List<String> getPrimaryKeyColumns(Connection conn, String table) throws Exception {
        DatabaseMetaData meta = conn.getMetaData();
        ResultSet rs = meta.getPrimaryKeys(null, "public", table);
        Map<String, Integer> seqMap = new LinkedHashMap<>();
        while (rs.next()) {
            seqMap.put(rs.getString("COLUMN_NAME"), rs.getInt("KEY_SEQ"));
        }
        rs.close();

        List<String> pks = new ArrayList<>(seqMap.keySet());
        Collections.sort(pks, (a, b) -> Integer.compare(
                seqMap.getOrDefault(a, 0), seqMap.getOrDefault(b, 0)));
        return pks;
    }

    private void compareData(Connection srcConn, Connection tgtConn, TableCompareResult r) throws Exception {
        Map<String, Map<String, Object>> srcRows = new LinkedHashMap<>();
        Map<String, Map<String, Object>> tgtRows = new LinkedHashMap<>();

        // Read source
        Statement srcStmt = srcConn.createStatement();
        ResultSet srcRs = srcStmt.executeQuery("SELECT * FROM \"" + r.tableName + "\" ORDER BY " +
                String.join(", ", r.pkColumns));
        ResultSetMetaData srcMd = srcRs.getMetaData();
        int colCount = srcMd.getColumnCount();
        List<String> allCols = new ArrayList<>();
        for (int i = 1; i <= colCount; i++) allCols.add(srcMd.getColumnName(i));

        while (srcRs.next()) {
            String pk = buildPkValue(srcRs, r.pkColumns, srcMd);
            Map<String, Object> row = new HashMap<>();
            for (int i = 1; i <= colCount; i++) {
                row.put(srcMd.getColumnName(i), getColumnValue(srcRs, i, srcMd));
            }
            srcRows.put(pk, row);
        }
        srcRs.close();
        srcStmt.close();

        // Read target
        Statement tgtStmt = tgtConn.createStatement();
        ResultSet tgtRs = tgtStmt.executeQuery("SELECT * FROM \"" + r.tableName + "\" ORDER BY " +
                String.join(", ", r.pkColumns));
        ResultSetMetaData tgtMd = tgtRs.getMetaData();

        while (tgtRs.next()) {
            String pk = buildPkValue(tgtRs, r.pkColumns, tgtMd);
            Map<String, Object> row = new HashMap<>();
            for (int i = 1; i <= tgtMd.getColumnCount(); i++) {
                row.put(tgtMd.getColumnName(i), getColumnValue(tgtRs, i, tgtMd));
            }
            tgtRows.put(pk, row);
        }
        tgtRs.close();
        tgtStmt.close();

        // Compare
        int insertC = 0, updateC = 0, deleteC = 0, sameC = 0;
        for (Map.Entry<String, Map<String, Object>> entry : srcRows.entrySet()) {
            String pk = entry.getKey();
            Map<String, Object> srcRow = entry.getValue();
            if (!tgtRows.containsKey(pk)) {
                insertC++;
            } else {
                Map<String, Object> tgtRow = tgtRows.get(pk);
                boolean diff = false;
                for (String col : allCols) {
                    if (r.pkColumns.contains(col)) continue;
                    Object sv = srcRow.get(col);
                    Object tv = tgtRow.get(col);
                    if (sv == null && tv == null) continue;
                    if (sv == null || tv == null || !sv.equals(tv)) { diff = true; break; }
                }
                if (diff) updateC++; else sameC++;
            }
        }
        if (syncDelete) {
            for (String pk : tgtRows.keySet()) {
                if (!srcRows.containsKey(pk)) deleteC++;
            }
        }

        r.insertCount = insertC;
        r.updateCount = updateC;
        r.deleteCount = deleteC;
        r.sameCount = sameC;
    }

    private String buildPkValue(ResultSet rs, List<String> pkCols, ResultSetMetaData md) throws Exception {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < pkCols.size(); i++) {
            if (i > 0) sb.append("||");
            int idx = findColumnIndex(md, pkCols.get(i));
            if (idx < 0) { sb.append("\u0000"); continue; }
            Object val = getColumnValue(rs, idx, md);
            sb.append(val != null ? val.toString() : "\u0000");
        }
        return sb.toString();
    }

    private int findColumnIndex(ResultSetMetaData md, String colName) throws Exception {
        for (int i = 1; i <= md.getColumnCount(); i++) {
            if (md.getColumnName(i).equalsIgnoreCase(colName)) return i;
        }
        return -1;
    }

    private Object getColumnValue(ResultSet rs, int colIdx, ResultSetMetaData md) throws Exception {
        String typeName = md.getColumnTypeName(colIdx);
        if (rs.getObject(colIdx) == null) return null;
        if ("bytea".equalsIgnoreCase(typeName)) {
            byte[] bytes = rs.getBytes(colIdx);
            if (bytes == null) return null;
            return "\\x" + bytesToHex(bytes);
        }
        if ("vector".equalsIgnoreCase(typeName)) {
            return rs.getString(colIdx);
        }
        if ("bool".equalsIgnoreCase(typeName) || "boolean".equalsIgnoreCase(typeName)) {
            return rs.getBoolean(colIdx);
        }
        // timestamp/timestamptz → use getTimestamp() for absolute time comparison
        String tl = typeName.toLowerCase();
        if (tl.startsWith("timestamp") || tl.equals("date") || tl.equals("time") || tl.startsWith("timetz")) {
            return rs.getTimestamp(colIdx);  // Returns absolute java.sql.Timestamp
        }
        if (isNumericType(typeName)) {
            return rs.getObject(colIdx);
        }
        return rs.getString(colIdx);
    }

    private static String bytesToHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder();
        for (byte b : bytes) sb.append(String.format("%02x", b));
        return sb.toString();
    }


    private static String formatTimestamp(java.sql.Timestamp ts) {
        String s = ts.toString();
        // java.sql.Timestamp.toString() gives "yyyy-MM-dd HH:mm:ss.fffffffff"
        // Trim trailing zeros after decimal point, keep up to 6 digits
        int dot = s.indexOf('.');
        if (dot > 0) {
            String frac = s.substring(dot + 1);
            // Remove trailing zeros but keep at least one digit
            frac = frac.replaceAll("0+$", "");
            if (frac.isEmpty()) return s.substring(0, dot);
            // Limit to 6 digits (microsecond precision)
            if (frac.length() > 6) frac = frac.substring(0, 6);
            return s.substring(0, dot + 1) + frac;
        }
        return s;
    }
    private boolean isNumericType(String typeName) {
        String t = typeName.toUpperCase();
        return t.equals("INT2") || t.equals("INT4") || t.equals("INT8") ||
               t.equals("SMALLINT") || t.equals("INTEGER") || t.equals("BIGINT") ||
               t.equals("REAL") || t.equals("FLOAT4") || t.equals("FLOAT8") ||
               t.equals("DOUBLE PRECISION") || t.equals("NUMERIC") || t.equals("DECIMAL") ||
               t.equals("SMALLSERIAL") || t.equals("SERIAL") || t.equals("BIGSERIAL") ||
               t.equals("MONEY") || t.equals("OID");
    }

    // ======================== Build Cards ========================

    private void buildCompareCards() {
        tableListLayout.removeAllViews();
        tableCheckBoxes.clear();
        for (TableCompareResult r : compareResults) {
            tableListLayout.addView(createCard(r));
        }
    }

    private LinearLayout createCard(TableCompareResult r) {
        int dp8 = (int)(density * 8);
        int dp12 = (int)(density * 12);
        int dp16 = (int)(density * 16);
        int dp4 = (int)(density * 4);

        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.HORIZONTAL);
        outer.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams outerLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        outerLp.setMargins(0, dp4, dp4, dp4);
        outer.setLayoutParams(outerLp);

        CheckBox cb = new CheckBox(this);
        cb.setChecked(true);
        tableCheckBoxes.put(r.tableName, cb);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp16, dp12, dp16, dp12);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(C_SURFACE);
        bg.setCornerRadius(dp12);
        card.setBackground(bg);
        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        card.setLayoutParams(cardLp);

        // Table name
        TextView tvName = new TextView(this);
        tvName.setText(r.tableName);
        tvName.setTextColor(C_TEXT);
        tvName.setTextSize(15);
        tvName.setTypeface(null, Typeface.BOLD);
        card.addView(tvName);

        if (r.error) {
            TextView tvErr = new TextView(this);
            tvErr.setText("对比错误: " + truncate(r.errorMsg, 80));
            tvErr.setTextColor(C_RED);
            tvErr.setTextSize(12);
            tvErr.setPadding(0, dp8, 0, 0);
            card.addView(tvErr);
        } else if (r.useFallback) {
            TextView tvWarn = new TextView(this);
            tvWarn.setText("\u26A0 无主键，仅支持全量同步（TRUNCATE + INSERT）");
            tvWarn.setTextColor(C_YELLOW);
            tvWarn.setTextSize(12);
            tvWarn.setPadding(0, dp8, 0, 0);
            card.addView(tvWarn);

            TextView tvStats = new TextView(this);
            tvStats.setText("总行数: " + r.sourceRowCount);
            tvStats.setTextColor(C_GREEN);
            tvStats.setTextSize(13);
            tvStats.setTypeface(null, Typeface.BOLD);
            tvStats.setPadding(0, dp8, 0, 0);
            card.addView(tvStats);
        } else {
            LinearLayout statsRow = new LinearLayout(this);
            statsRow.setOrientation(LinearLayout.HORIZONTAL);
            statsRow.setPadding(0, dp8, 0, 0);
            statsRow.addView(makeStatView("插入: " + r.insertCount, C_GREEN));
            statsRow.addView(makeStatView("更新: " + r.updateCount, C_YELLOW));
            if (syncDelete) statsRow.addView(makeStatView("删除: " + r.deleteCount, C_RED));
            statsRow.addView(makeStatView("相同: " + r.sameCount, C_TEXT_DIM));
            card.addView(statsRow);
        }

        // Source / target info
        TextView tvInfo = new TextView(this);
        tvInfo.setText("源: " + r.sourceDb + " (" + r.sourceRowCount + "行)  |  目标: " + r.targetDb + " (" + r.targetRowCount + "行)");
        tvInfo.setTextColor(C_TEXT_DIM);
        tvInfo.setTextSize(12);
        tvInfo.setPadding(0, dp8, 0, 0);
        card.addView(tvInfo);

        card.setOnClickListener(v -> cb.setChecked(!cb.isChecked()));
        outer.addView(cb);
        outer.addView(card);
        return outer;
    }

    private TextView makeStatView(String text, int color) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(color);
        tv.setTextSize(13);
        tv.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMarginEnd((int)(density * 16));
        tv.setLayoutParams(lp);
        return tv;
    }

    private String truncate(String s, int max) {
        if (s == null) return "";
        return s.length() > max ? s.substring(0, max) + "..." : s;
    }

    // ======================== Preview SQL ========================

    private void previewSql() {
        List<TableCompareResult> selected = getSelectedResults();
        if (selected.isEmpty()) {
            Toast.makeText(this, "请先选择要同步的表", Toast.LENGTH_SHORT).show();
            return;
        }

        progressBar.setVisibility(View.VISIBLE);
        int srcIdx = spSource.getSelectedItemPosition();
        DatabaseConnection source = connections.get(srcIdx);

        new Thread(() -> {
            try {
                Class.forName("org.postgresql.Driver");
                Connection srcConn = DriverManager.getConnection(
                        source.getJdbcUrl(), source.getUser(), source.getPassword());

                StringBuilder sb = new StringBuilder();
                sb.append("-- 数据同步 SQL\n");
                sb.append("-- 生成时间: ").append(new SimpleDateFormat("yyyy-MM-dd HH:mm:ss")
                        .format(new Date())).append("\n\n");

                for (TableCompareResult r : selected) {
                    sb.append("-- ========== ").append(r.tableName).append(" ==========\n");
                    if (r.useFallback) {
                        sb.append("TRUNCATE TABLE \"").append(r.tableName).append("\" CASCADE;\n");
                    }
                    if (useBulkInsert) {
                        sb.append(generateBulkInsertSql(srcConn, r));
                    } else {
                        sb.append(generateUpsertSql(srcConn, r));
                    }
                    sb.append("\n");
                }
                srcConn.close();
                String finalSql = sb.toString();

                runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);
                    Toast.makeText(this, "共 " + selected.size() + " 张表的 SQL", Toast.LENGTH_SHORT).show();

                    ScrollView sv = new ScrollView(this);
                    TextView tv = new TextView(this);
                    tv.setTextColor(C_TEXT);
                    tv.setTextSize(12);
                    tv.setTypeface(Typeface.MONOSPACE);
                    tv.setText(finalSql.length() > 15000 ? finalSql.substring(0, 15000) + "\n\n...（内容过长，建议复制查看）" : finalSql);
                    tv.setPadding((int)(density*16), (int)(density*8), (int)(density*16), (int)(density*8));
                    sv.addView(tv);

                    new AlertDialog.Builder(this)
                            .setTitle("SQL 预览")
                            .setView(sv)
                            .setPositiveButton("复制全部", (d, w) -> {
                                ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                                cm.setText(finalSql);
                                Toast.makeText(this, "已复制", Toast.LENGTH_SHORT).show();
                            })
                            .setNegativeButton("关闭", null)
                            .show();
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);
                    Toast.makeText(this, "生成失败: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
            }
        }).start();
    }

    private String generateUpsertSql(Connection conn, TableCompareResult r) throws Exception {
        StringBuilder sb = new StringBuilder();
        Statement stmt = conn.createStatement();
        ResultSet rs = stmt.executeQuery("SELECT * FROM \"" + r.tableName + "\" ORDER BY " +
                String.join(", ", r.pkColumns));
        ResultSetMetaData md = rs.getMetaData();
        int colCount = md.getColumnCount();

        List<String> colNames = new ArrayList<>();
        StringBuilder colList = new StringBuilder();
        for (int i = 1; i <= colCount; i++) {
            colNames.add(md.getColumnName(i));
            if (i > 1) colList.append(", ");
            colList.append("\"").append(md.getColumnName(i)).append("\"");
        }

        String pkList = String.join(", ", r.pkColumns);
        StringBuilder setClause = new StringBuilder();
        boolean first = true;
        for (String col : colNames) {
            if (r.pkColumns.contains(col)) continue;
            if (!first) setClause.append(", ");
            first = false;
            setClause.append("\"").append(col).append("\"=EXCLUDED.\"").append(col).append("\"");
        }

        while (rs.next()) {
            sb.append("INSERT INTO \"").append(r.tableName).append("\" (");
            sb.append(colList).append(") VALUES (");
            for (int i = 1; i <= colCount; i++) {
                if (i > 1) sb.append(", ");
                sb.append(formatValue(rs, i, md));
            }
            sb.append(") ON CONFLICT (").append(pkList).append(") DO UPDATE SET ");
            sb.append(setClause).append(";\n");
        }
        rs.close();
        stmt.close();
        return sb.toString();
    }

    private String formatValue(ResultSet rs, int colIdx, ResultSetMetaData md) throws Exception {
        if (rs.getObject(colIdx) == null) return "NULL";
        String typeName = md.getColumnTypeName(colIdx).toLowerCase();

        // Binary types → hex escape
        if (typeName.equals("bytea")) {
            byte[] bytes = rs.getBytes(colIdx);
            if (bytes == null) return "NULL";
            StringBuilder hex = new StringBuilder("'\\x");
            for (byte b : bytes) hex.append(String.format("%02x", b));
            hex.append("'");
            return hex.toString();
        }

        // pgvector → cast notation: '[1,2,3]'::vector
        if (typeName.equals("vector")) {
            String val = rs.getString(colIdx);
            if (val == null) return "NULL";
            return "'" + val.replace("'", "''") + "'::vector";
        }

        // Boolean
        if (typeName.equals("bool") || typeName.equals("boolean")) {
            return rs.getBoolean(colIdx) ? "TRUE" : "FALSE";
        }

        // Numeric types → no quotes
        if (isNumericType(typeName)) {
            return rs.getObject(colIdx).toString();
        }

        // timestamp (without tz) → preserve literal value
        if (typeName.equals("timestamp")) {
            java.sql.Timestamp ts = rs.getTimestamp(colIdx);
            if (ts == null) return "NULL";
            return "'" + formatTimestamp(ts) + "'::timestamp";
        }
        // timestamptz → always output with explicit UTC offset to avoid timezone shift
        if (typeName.startsWith("timestamptz")) {
            java.sql.Timestamp ts = rs.getTimestamp(colIdx);
            if (ts == null) return "NULL";
            java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS");
            sdf.setTimeZone(java.util.TimeZone.getTimeZone("UTC"));
            return "'" + sdf.format(ts) + "+00'::timestamptz";
        }
        // date
        if (typeName.equals("date")) {
            java.sql.Date d = rs.getDate(colIdx);
            if (d == null) return "NULL";
            return "'" + d.toString() + "'::date";
        }
        // time / timetz
        if (typeName.equals("time")) {
            String val = rs.getString(colIdx);
            if (val == null) return "NULL";
            return "'" + val.replace("'", "''") + "'::time";
        }
        if (typeName.startsWith("timetz")) {
            String val = rs.getString(colIdx);
            if (val == null) return "NULL";
            return "'" + val.replace("'", "''") + "'::timetz";
        }

        // jsonb / json
        if (typeName.equals("jsonb") || typeName.equals("json")) {
            String val = rs.getString(colIdx);
            if (val == null) return "NULL";
            return "'" + val.replace("'", "''") + "'::" + typeName;
        }

        // uuid
        if (typeName.equals("uuid")) {
            String val = rs.getString(colIdx);
            if (val == null) return "NULL";
            return "'" + val.replace("'", "''") + "'::uuid";
        }

        // Default: string with escaping
        String val = rs.getString(colIdx);
        if (val == null) return "NULL";
        return "'" + val.replace("'", "''") + "'";
    }


    // ======================== Bulk Insert Methods ========================

    private String generateBulkInsertSql(Connection conn, TableCompareResult r) throws Exception {
        StringBuilder sb = new StringBuilder();
        Statement stmt = conn.createStatement();
        ResultSet rs = stmt.executeQuery("SELECT * FROM \"" + r.tableName + "\"");
        ResultSetMetaData md = rs.getMetaData();
        int colCount = md.getColumnCount();

        StringBuilder colList = new StringBuilder();
        for (int i = 1; i <= colCount; i++) {
            if (i > 1) colList.append(", ");
            colList.append("\"").append(md.getColumnName(i)).append("\"");
        }

        sb.append("INSERT INTO \"").append(r.tableName).append("\" (");
        sb.append(colList).append(") VALUES\n");

        int rowCount = 0;
        while (rs.next()) {
            if (rowCount > 0) sb.append(",\n");
            sb.append("(");
            for (int i = 1; i <= colCount; i++) {
                if (i > 1) sb.append(", ");
                sb.append(formatValue(rs, i, md));
            }
            sb.append(")");
            rowCount++;
        }
        if (rowCount > 0) sb.append(";");
        rs.close();
        stmt.close();
        return sb.toString();
    }

    private void executeBulkInsert(Connection srcConn, Connection tgtConn, TableCompareResult r) throws Exception {
        Statement srcStmt = srcConn.createStatement();
        ResultSet srcRs = srcStmt.executeQuery("SELECT * FROM \"" + r.tableName + "\"");
        ResultSetMetaData md = srcRs.getMetaData();
        int colCount = md.getColumnCount();

        StringBuilder colList = new StringBuilder();
        for (int i = 1; i <= colCount; i++) {
            if (i > 1) colList.append(", ");
            colList.append("\"").append(md.getColumnName(i)).append("\"");
        }

        StringBuilder sql = new StringBuilder();
        sql.append("INSERT INTO \"").append(r.tableName).append("\" (");
        sql.append(colList).append(") VALUES ");

        int rowCount = 0;
        int batchSize = 500;

        while (srcRs.next()) {
            if (rowCount > 0) sql.append(", ");
            sql.append("(");
            for (int i = 1; i <= colCount; i++) {
                if (i > 1) sql.append(", ");
                sql.append(formatValue(srcRs, i, md));
            }
            sql.append(")");
            rowCount++;

            if (rowCount >= batchSize) {
                Statement tgtStmt = tgtConn.createStatement();
                tgtStmt.executeUpdate(sql.toString());
                tgtStmt.close();
                execDone += rowCount;
                rowCount = 0;
                sql = new StringBuilder();
                sql.append("INSERT INTO \"").append(r.tableName).append("\" (");
                sql.append(colList).append(") VALUES ");
                refreshProgressUI(r.tableName + " (" + execDone + "/" + execTotal + ")");
            }
        }

        if (rowCount > 0) {
            Statement tgtStmt = tgtConn.createStatement();
            tgtStmt.executeUpdate(sql.toString());
            tgtStmt.close();
            execDone += rowCount;
        }

        srcRs.close();
        srcStmt.close();
        refreshProgressUI(r.tableName + " (" + execDone + "/" + execTotal + ")");
    }

    private void executeBulkUpsert(Connection srcConn, Connection tgtConn, TableCompareResult r) throws Exception {
        Statement srcStmt = srcConn.createStatement();
        ResultSet srcRs = srcStmt.executeQuery("SELECT * FROM \"" + r.tableName + "\" ORDER BY " +
                String.join(", ", r.pkColumns));
        ResultSetMetaData md = srcRs.getMetaData();
        int colCount = md.getColumnCount();

        List<String> colNames = new ArrayList<>();
        StringBuilder colList = new StringBuilder();
        for (int i = 1; i <= colCount; i++) {
            colNames.add(md.getColumnName(i));
            if (i > 1) colList.append(", ");
            colList.append("\"").append(md.getColumnName(i)).append("\"");
        }

        String pkList = String.join(", ", r.pkColumns);
        StringBuilder setClause = new StringBuilder();
        boolean first = true;
        for (String col : colNames) {
            if (r.pkColumns.contains(col)) continue;
            if (!first) setClause.append(", ");
            first = false;
            setClause.append("\"").append(col).append("\"=EXCLUDED.\"").append(col).append("\"");
        }

        StringBuilder sql = new StringBuilder();
        sql.append("INSERT INTO \"").append(r.tableName).append("\" (");
        sql.append(colList).append(") VALUES ");

        int rowCount = 0;
        int batchSize = 500;

        while (srcRs.next()) {
            if (rowCount > 0) sql.append(", ");
            sql.append("(");
            for (int i = 1; i <= colCount; i++) {
                if (i > 1) sql.append(", ");
                sql.append(formatValue(srcRs, i, md));
            }
            sql.append(")");
            rowCount++;

            if (rowCount >= batchSize) {
                sql.append(" ON CONFLICT (").append(pkList).append(") DO UPDATE SET ");
                sql.append(setClause);
                Statement tgtStmt = tgtConn.createStatement();
                tgtStmt.executeUpdate(sql.toString());
                tgtStmt.close();
                execDone += rowCount;
                rowCount = 0;
                sql = new StringBuilder();
                sql.append("INSERT INTO \"").append(r.tableName).append("\" (");
                sql.append(colList).append(") VALUES ");
                refreshProgressUI(r.tableName + " (" + execDone + "/" + execTotal + ")");
            }
        }

        if (rowCount > 0) {
            sql.append(" ON CONFLICT (").append(pkList).append(") DO UPDATE SET ");
            sql.append(setClause);
            Statement tgtStmt = tgtConn.createStatement();
            tgtStmt.executeUpdate(sql.toString());
            tgtStmt.close();
            execDone += rowCount;
        }

        srcRs.close();
        srcStmt.close();
        refreshProgressUI(r.tableName + " (" + execDone + "/" + execTotal + ")");
    }


    // ======================== Execute ========================

    private List<TableCompareResult> getSelectedResults() {
        List<TableCompareResult> selected = new ArrayList<>();
        for (TableCompareResult r : compareResults) {
            CheckBox cb = tableCheckBoxes.get(r.tableName);
            if (cb != null && cb.isChecked() && !r.error) selected.add(r);
        }
        return selected;
    }

    private void confirmExecute() {
        List<TableCompareResult> selected = getSelectedResults();
        if (selected.isEmpty()) {
            Toast.makeText(this, "请先选择要同步的表", Toast.LENGTH_SHORT).show();
            return;
        }

        boolean hasDelete = false, hasFallback = false;
        for (TableCompareResult r : selected) {
            if (r.deleteCount > 0) hasDelete = true;
            if (r.useFallback) hasFallback = true;
        }

        int totalOps = 0;
        for (TableCompareResult r : selected) {
            if (r.useFallback) totalOps += (int) r.sourceRowCount;
            else totalOps += r.insertCount + r.updateCount + (syncDelete ? r.deleteCount : 0);
        }

        StringBuilder msg = new StringBuilder();
        msg.append("将同步 ").append(selected.size()).append(" 张表的数据到目标数据库。\n\n");
        msg.append("预估操作数: ").append(totalOps).append(" 条");
        if (hasDelete) msg.append("\n\u26A0 包含删除操作");
        if (hasFallback) msg.append("\n\u26A0 包含全量同步（无主键的表将 TRUNCATE 后重新插入）");
        msg.append("\n\n确定执行？");

        new AlertDialog.Builder(this)
                .setTitle("确认执行数据同步")
                .setMessage(msg.toString())
                .setPositiveButton("确定执行", (d, w) -> doExecute())
                .setNegativeButton("取消", null)
                .show();
    }

    private void doExecute() {
        List<TableCompareResult> selected = getSelectedResults();
        int srcIdx = spSource.getSelectedItemPosition();
        int tgtIdx = spTarget.getSelectedItemPosition();
        DatabaseConnection source = connections.get(srcIdx);
        DatabaseConnection target = connections.get(tgtIdx - 1);

        execTotal = 0;
        for (TableCompareResult r : selected) {
            if (r.useFallback) execTotal += (int) r.sourceRowCount;
            else execTotal += r.insertCount + r.updateCount + (syncDelete ? r.deleteCount : 0);
        }

        if (execTotal == 0) {
            Toast.makeText(this, "无需同步（数据完全一致）", Toast.LENGTH_SHORT).show();
            return;
        }

        showProgressDialog(execTotal);

        new Thread(() -> {
            try {
                Class.forName("org.postgresql.Driver");
                Connection srcConn = DriverManager.getConnection(
                        source.getJdbcUrl(), source.getUser(), source.getPassword());
                Connection tgtConn = DriverManager.getConnection(
                        target.getJdbcUrl(), target.getUser(), target.getPassword());
                tgtConn.setAutoCommit(false);

                execDone = 0;
                execFailed = 0;
                execFailMsg = new StringBuilder();

                for (TableCompareResult r : selected) {
                    refreshProgressUI("正在同步: " + r.tableName);
                    try {
                        if (r.useFallback) {
                            Statement truncStmt = tgtConn.createStatement();
                            truncStmt.executeUpdate("TRUNCATE TABLE \"" + r.tableName + "\" CASCADE");
                            truncStmt.close();
                            if (useBulkInsert) {
                                executeBulkInsert(srcConn, tgtConn, r);
                            } else {
                                executeBatchInsert(srcConn, tgtConn, r);
                            }
                        } else {
                            if (syncDelete && r.deleteCount > 0) {
                                executeDeletes(srcConn, tgtConn, r);
                            }
                            if (useBulkInsert) {
                                executeBulkUpsert(srcConn, tgtConn, r);
                            } else {
                                executeUpsert(srcConn, tgtConn, r);
                            }
                        }
                    } catch (Exception e) {
                        execFailed++;
                        String msg = e.getMessage();
                        if (msg != null && msg.length() > 200) msg = msg.substring(0, 200) + "...";
                        execFailMsg.append("表 ").append(r.tableName).append(": ").append(msg).append("\n");
                    }
                }

                if (execFailed == 0) tgtConn.commit(); else tgtConn.rollback();
                srcConn.close();
                tgtConn.close();

                runOnUiThread(() -> {
                    if (progressDialog != null && progressDialog.isShowing()) progressDialog.dismiss();
                    if (execFailed > 0) {
                        // Show error details
                        String detail = execFailMsg.length() > 500 ? execFailMsg.substring(0, 500) + "..." : execFailMsg.toString();
                        ScrollView sv = new ScrollView(DataSyncActivity.this);
                        TextView tv = new TextView(DataSyncActivity.this);
                        tv.setText("已回滚。失败 " + execFailed + " 条:\n\n" + detail);
                        tv.setTextColor(C_RED);
                        tv.setTextSize(12);
                        tv.setTypeface(Typeface.MONOSPACE);
                        int pad = (int)(density * 16);
                        tv.setPadding(pad, pad, pad, pad);
                        sv.addView(tv);
                        new AlertDialog.Builder(DataSyncActivity.this)
                            .setTitle("同步失败详情")
                            .setView(sv)
                            .setPositiveButton("确定", null)
                            .show();
                    } else {
                        Toast.makeText(DataSyncActivity.this, "完成！执行 " + execDone + " 条", Toast.LENGTH_LONG).show();
                    }
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    if (progressDialog != null && progressDialog.isShowing()) progressDialog.dismiss();
                    Toast.makeText(this, "执行失败: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
            }
        }).start();
    }

    private void refreshProgressUI(String currentTable) {
        if (progressText == null) return;
        runOnUiThread(() -> {
            if (progressText == null) return;
            StringBuilder sb = new StringBuilder();
            sb.append("总计: ").append(execTotal).append(" 条\n");
            sb.append("已执行: ").append(execDone).append(" 条");
            if (execFailed > 0) sb.append(" | 失败: ").append(execFailed).append(" 条");
            sb.append("\n\n当前: ").append(currentTable).append("\n");
            if (execFailed > 0 && execFailMsg.length() > 0) {
                sb.append("\n失败详情:\n").append(execFailMsg);
            }
            progressText.setText(sb.toString());
            if (progressPBar != null) progressPBar.setProgress(Math.min(execDone, progressPBar.getMax()));
        });
    }

    private void executeBatchInsert(Connection srcConn, Connection tgtConn, TableCompareResult r) throws Exception {
        Statement srcStmt = srcConn.createStatement();
        ResultSet srcRs = srcStmt.executeQuery("SELECT * FROM \"" + r.tableName + "\"");
        ResultSetMetaData md = srcRs.getMetaData();
        int colCount = md.getColumnCount();
        StringBuilder colList = new StringBuilder();
        for (int i = 1; i <= colCount; i++) {
            if (i > 1) colList.append(", ");
            colList.append("\"").append(md.getColumnName(i)).append("\"");
        }
        int batchCount = 0;
        while (srcRs.next()) {
            try {
                StringBuilder sql = new StringBuilder();
                sql.append("INSERT INTO \"").append(r.tableName).append("\" (");
                sql.append(colList).append(") VALUES (");
                for (int i = 1; i <= colCount; i++) {
                    if (i > 1) sql.append(", ");
                    sql.append(formatValue(srcRs, i, md));
                }
                sql.append(")");
                Statement tgtStmt = tgtConn.createStatement();
                tgtStmt.executeUpdate(sql.toString());
                tgtStmt.close();
                execDone++;
                batchCount++;
                if (batchCount % 100 == 0) refreshProgressUI(r.tableName + " (" + execDone + "/" + execTotal + ")");
            } catch (Exception e) {
                execFailed++;
                execFailMsg.append(r.tableName).append(" INSERT: ").append(e.getMessage()).append("\n");
            }
        }
        srcRs.close();
        srcStmt.close();
    }

    private void executeUpsert(Connection srcConn, Connection tgtConn, TableCompareResult r) throws Exception {
        Statement srcStmt = srcConn.createStatement();
        ResultSet srcRs = srcStmt.executeQuery("SELECT * FROM \"" + r.tableName + "\" ORDER BY " +
                String.join(", ", r.pkColumns));
        ResultSetMetaData md = srcRs.getMetaData();
        int colCount = md.getColumnCount();
        List<String> colNames = new ArrayList<>();
        StringBuilder colList = new StringBuilder();
        for (int i = 1; i <= colCount; i++) {
            colNames.add(md.getColumnName(i));
            if (i > 1) colList.append(", ");
            colList.append("\"").append(md.getColumnName(i)).append("\"");
        }
        String pkList = String.join(", ", r.pkColumns);
        StringBuilder setClause = new StringBuilder();
        boolean first = true;
        for (String col : colNames) {
            if (r.pkColumns.contains(col)) continue;
            if (!first) setClause.append(", ");
            first = false;
            setClause.append("\"").append(col).append("\"=EXCLUDED.\"").append(col).append("\"");
        }
        int batchCount = 0;
        while (srcRs.next()) {
            try {
                StringBuilder sql = new StringBuilder();
                sql.append("INSERT INTO \"").append(r.tableName).append("\" (");
                sql.append(colList).append(") VALUES (");
                for (int i = 1; i <= colCount; i++) {
                    if (i > 1) sql.append(", ");
                    sql.append(formatValue(srcRs, i, md));
                }
                sql.append(") ON CONFLICT (").append(pkList).append(") DO UPDATE SET ");
                sql.append(setClause);
                Statement tgtStmt = tgtConn.createStatement();
                tgtStmt.executeUpdate(sql.toString());
                tgtStmt.close();
                execDone++;
                batchCount++;
                if (batchCount % 100 == 0) refreshProgressUI(r.tableName + " (" + execDone + "/" + execTotal + ")");
            } catch (Exception e) {
                execFailed++;
                execFailMsg.append(r.tableName).append(" UPSERT: ").append(e.getMessage()).append("\n");
            }
        }
        srcRs.close();
        srcStmt.close();
    }

    private void executeDeletes(Connection srcConn, Connection tgtConn, TableCompareResult r) throws Exception {
        Statement srcStmt = srcConn.createStatement();
        ResultSet srcRs = srcStmt.executeQuery("SELECT " + String.join(", ", r.pkColumns) +
                " FROM \"" + r.tableName + "\"");
        ResultSetMetaData srcMd = srcRs.getMetaData();
        Set<String> srcPks = new HashSet<>();
        while (srcRs.next()) {
            StringBuilder pk = new StringBuilder();
            for (int i = 1; i <= srcMd.getColumnCount(); i++) {
                if (i > 1) pk.append("||");
                Object val = getColumnValue(srcRs, i, srcMd);
                pk.append(val != null ? val.toString() : "\u0000");
            }
            srcPks.add(pk.toString());
        }
        srcRs.close();
        srcStmt.close();

        Statement tgtStmt = tgtConn.createStatement();
        ResultSet tgtRs = tgtStmt.executeQuery("SELECT " + String.join(", ", r.pkColumns) +
                " FROM \"" + r.tableName + "\"");
        ResultSetMetaData tgtMd = tgtRs.getMetaData();
        while (tgtRs.next()) {
            StringBuilder pk = new StringBuilder();
            for (int i = 1; i <= tgtMd.getColumnCount(); i++) {
                if (i > 1) pk.append("||");
                Object val = getColumnValue(tgtRs, i, tgtMd);
                pk.append(val != null ? val.toString() : "\u0000");
            }
            if (!srcPks.contains(pk.toString())) {
                try {
                    StringBuilder delSql = new StringBuilder();
                    delSql.append("DELETE FROM \"").append(r.tableName).append("\" WHERE ");
                    boolean firstCol = true;
                    for (String pkCol : r.pkColumns) {
                        if (!firstCol) delSql.append(" AND ");
                        firstCol = false;
                        int idx = findColumnIndex(tgtMd, pkCol);
                        if (idx < 0) continue;
                        delSql.append("\"").append(pkCol).append("\"=");
                        delSql.append(formatValue(tgtRs, idx, tgtMd));
                    }
                    Statement delStmt = tgtConn.createStatement();
                    delStmt.executeUpdate(delSql.toString());
                    delStmt.close();
                    execDone++;
                } catch (Exception e) {
                    execFailed++;
                    execFailMsg.append(r.tableName).append(" DELETE: ").append(e.getMessage()).append("\n");
                }
            }
        }
        tgtRs.close();
        tgtStmt.close();
    }

    // ======================== Progress Dialog ========================

    private void showProgressDialog(int total) {
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding((int)(density * 20), (int)(density * 16), (int)(density * 20), (int)(density * 8));

        progressText = new TextView(this);
        progressText.setTextColor(C_TEXT);
        progressText.setTextSize(13);
        progressText.setTypeface(Typeface.MONOSPACE);
        progressText.setText("准备执行...\n");
        ScrollView scrollView = new ScrollView(this);
        scrollView.addView(progressText);
        LinearLayout.LayoutParams scrollLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, (int)(density * 180));
        scrollView.setLayoutParams(scrollLp);
        container.addView(scrollView);

        progressPBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progressPBar.setMax(total);
        progressPBar.setProgress(0);
        LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        barLp.topMargin = (int)(density * 8);
        progressPBar.setLayoutParams(barLp);
        container.addView(progressPBar);

        progressDialog = new AlertDialog.Builder(this)
                .setTitle("执行同步")
                .setView(container)
                .setCancelable(false)
                .setNegativeButton("后台执行", (d, w) -> progressDialog.dismiss())
                .create();
        progressDialog.show();
    }

    // ======================== Menu ========================

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == android.R.id.home) finish();
        return true;
    }
}
