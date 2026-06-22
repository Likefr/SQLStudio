package com.likefr.sqlstudio;
import android.graphics.Color;

import android.app.AlertDialog;
import android.os.Bundle;
import android.view.MenuItem;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.viewpager2.adapter.FragmentStateAdapter;
import androidx.viewpager2.widget.ViewPager2;

import com.google.android.material.tabs.TabLayout;
import com.google.android.material.tabs.TabLayoutMediator;
import com.likefr.sqlstudio.adapter.StructureTreeAdapter;
import com.likefr.sqlstudio.data.ConnectionManager;
import com.likefr.sqlstudio.data.DatabaseConnection;
import com.likefr.sqlstudio.data.SyncField;
import com.likefr.sqlstudio.data.SyncGroup;
import com.likefr.sqlstudio.data.SyncItem;
import com.likefr.sqlstudio.fragment.DdlCompareFragment;
import com.likefr.sqlstudio.fragment.DeployScriptFragment;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class StructureSyncActivity extends AppCompatActivity {

    private Spinner spSource, spTarget;
    private Button btnCompare, btnGenerate, btnExecute;
    private ProgressBar progressBar;
    private RecyclerView recyclerView;
    private LinearLayout bottomBar;
    private TextView tvSelectCount;

    private TextView tabAll, tabAdd, tabDrop, tabModify;
    private TextView[] tabViews;

    private ViewPager2 bottomViewPager;
    private TabLayout bottomTabLayout;
    private DdlCompareFragment ddlCompareFragment;
    private DeployScriptFragment deployScriptFragment;

    private List<DatabaseConnection> connections;
    private List<SyncGroup> groups = new ArrayList<>();
    private StructureTreeAdapter adapter;
    private String generatedSql = "";
    private float dp;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        try {
        super.onCreate(savedInstanceState);
        dp = getResources().getDisplayMetrics().density;
        setContentView(R.layout.activity_structure_sync);

        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle("\u7ED3\u6784\u540C\u6B65");
        }

        connections = new ConnectionManager(this).getConnections();
        if (connections.isEmpty()) {
            Toast.makeText(this, "\u6CA1\u6709\u5DF2\u4FDD\u5B58\u7684\u8FDE\u63A5\uFF0C\u8BF7\u5148\u6DFB\u52A0\u8FDE\u63A5", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        spSource = findViewById(R.id.spSource);
        spTarget = findViewById(R.id.spTarget);
        btnCompare = findViewById(R.id.btnCompare);
        btnGenerate = findViewById(R.id.btnGenerate);
        btnExecute = findViewById(R.id.btnExecute);
        progressBar = findViewById(R.id.progressBar);
        recyclerView = findViewById(R.id.recyclerView);
        bottomBar = findViewById(R.id.bottomBar);
        tvSelectCount = findViewById(R.id.tvSelectCount);

        tabAll = findViewById(R.id.tabAll);
        tabAdd = findViewById(R.id.tabAdd);
        tabDrop = findViewById(R.id.tabDrop);
        tabModify = findViewById(R.id.tabModify);
        tabViews = new TextView[]{tabAll, tabAdd, tabDrop, tabModify};

        bottomTabLayout = findViewById(R.id.bottomTabLayout);
        bottomViewPager = findViewById(R.id.bottomViewPager);

        List<String> names = new ArrayList<>();
        for (DatabaseConnection c : connections) {
            names.add(c.getName() + " (" + c.getHost() + ":" + c.getPort() + ")");
        }
        ArrayAdapter<String> spinAdapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, names);
        spinAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spSource.setAdapter(spinAdapter);

        List<String> targetNames = new ArrayList<>();
        targetNames.add("-- \u8BF7\u9009\u62E9\u76EE\u6807\u8FDE\u63A5 --");
        targetNames.addAll(names);
        ArrayAdapter<String> targetAdapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, targetNames);
        targetAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spTarget.setAdapter(targetAdapter);
        spTarget.setSelection(0);

        adapter = new StructureTreeAdapter();
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        recyclerView.setAdapter(adapter);

        adapter.setOnCheckChangeListener(() -> updateSelectCount());

        adapter.setOnItemClickListener(new StructureTreeAdapter.OnItemClickListener() {
            @Override
            public void onGroupClick(SyncGroup group) {}

            @Override
            public void onTableClick(SyncGroup group, SyncItem item) {
                showTableDdl(item);
            }
        });

        tabAll.setOnClickListener(v -> setFilter(null, tabAll));
        tabAdd.setOnClickListener(v -> setFilter(SyncGroup.GroupType.ADD, tabAdd));
        tabDrop.setOnClickListener(v -> setFilter(SyncGroup.GroupType.DROP, tabDrop));
        tabModify.setOnClickListener(v -> setFilter(SyncGroup.GroupType.MODIFY, tabModify));

        ddlCompareFragment = DdlCompareFragment.newInstance();
        deployScriptFragment = DeployScriptFragment.newInstance();

        bottomViewPager.setAdapter(new FragmentStateAdapter(this) {
            @NonNull
            @Override
            public Fragment createFragment(int position) {
                return position == 0 ? ddlCompareFragment : deployScriptFragment;
            }

            @Override
            public int getItemCount() {
                return 2;
            }
        });

        new TabLayoutMediator(bottomTabLayout, bottomViewPager, (tab, position) -> {
            tab.setText(position == 0 ? "DDL \u6BD4\u8F83" : "\u90E8\u7F72\u811A\u672C");
        }).attach();

        bottomBar.setVisibility(View.GONE);
        updateSelectCount();

        btnCompare.setOnClickListener(v -> startCompare());
        btnGenerate.setOnClickListener(v -> generateScript());
        btnExecute.setOnClickListener(v -> executeSync());
        } catch (Exception e) {
            Toast.makeText(this, "\u542F\u52A8\u5931\u8D25: " + e.getMessage(), Toast.LENGTH_LONG).show();
            finish();
        }
    }

    // ---- Filter ----

    private void setFilter(SyncGroup.GroupType type, TextView activeTab) {
        for (TextView tv : tabViews) {
            tv.setBackgroundColor(0x00000000);
            tv.setTextColor(getResources().getColor(com.likefr.sqlstudio.R.color.tn_text_dim, null));
        }
        activeTab.setBackgroundColor(getResources().getColor(com.likefr.sqlstudio.R.color.tn_selected_bg, null));
        activeTab.setTextColor(getResources().getColor(com.likefr.sqlstudio.R.color.tn_blue, null));
        adapter.setFilter(type);
        updateSelectCount();
    }

    private void updateSelectCount() {
        int total = adapter.getTotalTableCount();
        int checked = adapter.getCheckedTableCount();
        tvSelectCount.setText("\u5DF2\u9009\u62E9 " + checked + " \u4E2A (\u5171 " + total + " \u4E2A)");
    }

    private void showTableDdl(SyncItem item) {
        if (bottomViewPager != null && ddlCompareFragment != null) {
            bottomViewPager.setCurrentItem(0, true);
            ddlCompareFragment.setDdl(
                item.sourceDdl.isEmpty() ? "(\u65E0\u6E90 DDL)" : item.sourceDdl,
                item.targetDdl.isEmpty() ? "(\u65E0\u76EE\u6807 DDL)" : item.targetDdl
            );
        }
    }

    // ---- Compare ----

    private void startCompare() {
        int srcIdx = spSource.getSelectedItemPosition();
        int tgtIdx = spTarget.getSelectedItemPosition();

        if (tgtIdx == 0) {
            Toast.makeText(this, "\u8BF7\u9009\u62E9\u76EE\u6807\u8FDE\u63A5", Toast.LENGTH_SHORT).show();
            return;
        }
        if (srcIdx == (tgtIdx - 1)) {
            Toast.makeText(this, "\u6E90\u548C\u76EE\u6807\u4E0D\u80FD\u76F8\u540C", Toast.LENGTH_SHORT).show();
            return;
        }

        DatabaseConnection source = connections.get(srcIdx);
        DatabaseConnection target = connections.get(tgtIdx - 1);

        progressBar.setVisibility(View.VISIBLE);
        btnCompare.setEnabled(false);
        groups.clear();
        adapter.setData(groups);
        bottomBar.setVisibility(View.GONE);
        generatedSql = "";

        new Thread(() -> {
            try {
                Class.forName("org.postgresql.Driver");
                Connection srcConn = DriverManager.getConnection(
                        source.getJdbcUrl(), source.getUser(), source.getPassword());
                Connection tgtConn = DriverManager.getConnection(
                        target.getJdbcUrl(), target.getUser(), target.getPassword());

                List<SyncGroup> result = new ArrayList<>();

                // 1. Compare extensions
                compareExtensions(srcConn, tgtConn, result);

                // 2. Compare sequences (independent, non-serial)
                compareSequences(srcConn, tgtConn, result);

                // 3. Compare tables (CREATE TABLE + columns + primary keys)
                compareTables(srcConn, tgtConn, result);

                // 4. Compare table/column comments
                compareComments(srcConn, tgtConn, result);

                // 5. Compare foreign keys and unique constraints
                compareConstraints(srcConn, tgtConn, result);

                // 6. Compare indexes (non-primary-key)
                compareIndexes(srcConn, tgtConn, result);

                // 7. Compare views
                compareViews(srcConn, tgtConn, result);

                // 8. Compare functions
                compareFunctions(srcConn, tgtConn, result);

                // 9. Compare triggers
                compareTriggers(srcConn, tgtConn, result);

                srcConn.close();
                tgtConn.close();

                runOnUiThread(() -> {
                    groups.clear();
                    groups.addAll(result);
                    adapter.setData(groups);
                    updateSelectCount();
                    if (!groups.isEmpty()) {
                        bottomBar.setVisibility(View.VISIBLE);
                    }
                    progressBar.setVisibility(View.GONE);
                    btnCompare.setEnabled(true);
                    Toast.makeText(this, "\u5BF9\u6BD4\u5B8C\u6210\uFF0C\u5171 " + groups.size() + " \u5206\u7EC4",
                            Toast.LENGTH_SHORT).show();
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);
                    btnCompare.setEnabled(true);
                    Toast.makeText(this, "\u5BF9\u6BD4\u5931\u8D25: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
            }
        }).start();
    }

    // ==================== Object Comparison Methods ====================

    // --- 1. Extensions ---
    private void compareExtensions(Connection srcConn, Connection tgtConn, List<SyncGroup> result) throws Exception {
        Set<String> srcExts = new HashSet<>();
        Set<String> tgtExts = new HashSet<>();

        try (Statement stmt = srcConn.createStatement();
             ResultSet rs = stmt.executeQuery(
                 "SELECT extname FROM pg_extension WHERE extname NOT IN ('plpgsql')")) {
            while (rs.next()) srcExts.add(rs.getString("extname"));
        }
        try (Statement stmt = tgtConn.createStatement();
             ResultSet rs = stmt.executeQuery(
                 "SELECT extname FROM pg_extension WHERE extname NOT IN ('plpgsql')")) {
            while (rs.next()) tgtExts.add(rs.getString("extname"));
        }

        SyncGroup addGroup = new SyncGroup(SyncGroup.GroupType.EXTENSION);
        for (String ext : srcExts) {
            if (!tgtExts.contains(ext)) {
                SyncItem item = new SyncItem();
                item.tableName = ext;
                item.diffType = SyncGroup.GroupType.EXTENSION;
                item.sourceDdl = "CREATE EXTENSION IF NOT EXISTS " + ext + ";";
                item.targetDdl = "";
                item.syncSql = "CREATE EXTENSION IF NOT EXISTS " + ext + ";";
                addGroup.items.add(item);
            }
        }
        if (!addGroup.items.isEmpty()) result.add(addGroup);
    }


    private Map<String, String> getSeqStructOnly(Map<String, String> full) {
        Map<String, String> m = new HashMap<>();
        String[] keys = {"type", "start", "min", "max", "increment", "cycle", "owned_by"};
        for (String k : keys) {
            if (full.containsKey(k)) m.put(k, full.get(k));
        }
        return m;
    }
    // --- 2. Sequences (independent, non-serial) ---
    private void compareSequences(Connection srcConn, Connection tgtConn, List<SyncGroup> result) throws Exception {
        Set<String> srcSeqs = getAllSequences(srcConn);
        Set<String> tgtSeqs = getAllSequences(tgtConn);

        // ADD: source has, target doesn't
        SyncGroup addGroup = new SyncGroup(SyncGroup.GroupType.SEQUENCE);
        for (String seq : srcSeqs) {
            if (!tgtSeqs.contains(seq)) {
                String sql = getSequenceDdl(srcConn, seq);
                SyncItem item = new SyncItem();
                item.tableName = seq;
                item.diffType = SyncGroup.GroupType.SEQUENCE;
                item.sourceDdl = sql;
                item.targetDdl = "";
                item.syncSql = sql;
                addGroup.items.add(item);
            }
        }
        if (!addGroup.items.isEmpty()) result.add(addGroup);

        // MODIFY: both have but params differ (including is_called, owned_by)
        SyncGroup modifyGroup = new SyncGroup(SyncGroup.GroupType.SEQUENCE);
        for (String seq : srcSeqs) {
            if (!tgtSeqs.contains(seq)) continue;
            Map<String, String> srcDef = getSequenceFullParams(srcConn, seq);
            Map<String, String> tgtDef = getSequenceFullParams(tgtConn, seq);
            Map<String, String> srcStruct = getSeqStructOnly(srcDef);
            Map<String, String> tgtStruct = getSeqStructOnly(tgtDef);
            if (!srcStruct.equals(tgtStruct)) {
                SyncItem item = new SyncItem();
                item.tableName = seq;
                item.diffType = SyncGroup.GroupType.SEQUENCE;
                item.sourceDdl = formatSeqDdl(srcConn, seq, srcDef);
                item.targetDdl = formatSeqDdl(tgtConn, seq, tgtDef);
                item.syncSql = buildAlterSequenceSql(seq, srcDef, tgtDef);
                modifyGroup.items.add(item);
            }
        }
        if (!modifyGroup.items.isEmpty()) result.add(modifyGroup);

        // DROP: target has, source doesn't
        SyncGroup dropSeqGroup = new SyncGroup(SyncGroup.GroupType.SEQUENCE);
        for (String seq : tgtSeqs) {
            if (!srcSeqs.contains(seq)) {
                SyncItem item = new SyncItem();
                item.tableName = seq;
                item.diffType = SyncGroup.GroupType.SEQUENCE;
                item.sourceDdl = "";
                item.targetDdl = formatSeqDdl(tgtConn, seq, getSequenceFullParams(tgtConn, seq));
                item.syncSql = "DROP SEQUENCE IF EXISTS public." + seq + ";";
                dropSeqGroup.items.add(item);
            }
        }
        if (!dropSeqGroup.items.isEmpty()) result.add(dropSeqGroup);
    }

    private Set<String> getAllSequences(Connection conn) throws Exception {
        Set<String> seqs = new HashSet<>();
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(
                 "SELECT sequence_name FROM information_schema.sequences WHERE sequence_schema = 'public'")) {
            while (rs.next()) seqs.add(rs.getString("sequence_name"));
        }
        return seqs;
    }

    private Map<String, String> getSequenceFullParams(Connection conn, String seq) throws Exception {
        Map<String, String> params = new HashMap<>();
        String sql = "SELECT data_type, start_value, minimum_value, maximum_value, increment, " +
                "cycle_option FROM information_schema.sequences " +
                "WHERE sequence_schema = 'public' AND sequence_name = ?";
        java.sql.PreparedStatement ps = conn.prepareStatement(sql);
        ps.setString(1, seq);
        ResultSet rs = ps.executeQuery();
        if (rs.next()) {
            params.put("type", rs.getString("data_type"));
            params.put("start", rs.getString("start_value"));
            params.put("min", rs.getString("minimum_value"));
            params.put("max", rs.getString("maximum_value"));
            params.put("increment", rs.getString("increment"));
            params.put("cycle", rs.getString("cycle_option"));
        }
        rs.close(); ps.close();
        // Get last_value + is_called
        try (Statement stmt2 = conn.createStatement();
             ResultSet rs2 = stmt2.executeQuery("SELECT last_value, is_called FROM public.\"" + seq + "\"")) {
            if (rs2.next()) {
                params.put("current", rs2.getString("last_value"));
                params.put("is_called", rs2.getString("is_called"));
            }
        } catch (Exception ignored) {}
        // Get OWNED BY
        try (Statement stmt3 = conn.createStatement();
             ResultSet rs3 = stmt3.executeQuery(
                 "SELECT d.refobjid::regclass::text AS owned_by_table, a.attname AS owned_by_column " +
                 "FROM pg_depend d " +
                 "JOIN pg_attribute a ON a.attrelid = d.refobjid AND a.attnum = d.refobjsubid " +
                 "WHERE d.objid = (SELECT oid FROM pg_class WHERE relname = \'" + seq + "\' AND relnamespace = (SELECT oid FROM pg_namespace WHERE nspname = 'public')) " +
                 "AND d.deptype = 'a'")) {
            if (rs3.next()) {
                String table = rs3.getString("owned_by_table");
                String col = rs3.getString("owned_by_column");
                if (table != null) {
                    String owned = table + "." + col;
                    params.put("owned_by", owned);
                }
            }
        } catch (Exception ignored) {}
        return params;
    }

    private String formatSeqFullParams(Map<String, String> p) {
        String base = p.get("type") + " start=" + p.get("start") + " min=" + p.get("min") +
                " max=" + p.get("max") + " inc=" + p.get("increment") +
                " cycle=" + p.get("cycle") + " current=" + p.get("current");
        if (p.containsKey("is_called")) base += " is_called=" + p.get("is_called");
        if (p.containsKey("owned_by")) base += " owned_by=" + p.get("owned_by");
        return base;
    }

    private String formatSeqDdl(Connection conn, String seq, Map<String, String> p) {
        StringBuilder sb = new StringBuilder();
        sb.append("CREATE SEQUENCE public.").append(seq);
        sb.append("\n  INCREMENT ").append(p.get("increment"));
        sb.append("\n  MINVALUE ").append(p.get("min"));
        sb.append("\n  MAXVALUE ").append(p.get("max"));
        sb.append("\n  START ").append(p.get("start"));
        if ("YES".equals(p.get("cycle"))) sb.append("\n  CYCLE");
        sb.append(";");
        if (p.containsKey("current")) {
            boolean isCalled = "true".equals(p.get("is_called"));
            sb.append("\n\nSELECT setval('public.").append(seq).append("', ").append(p.get("current")).append(", ").append(isCalled).append(");");
        }
        if (p.containsKey("owned_by")) {
            sb.append("\n\nALTER SEQUENCE public.").append(seq).append("\n  OWNED BY ").append(p.get("owned_by")).append(";");
        }
        return sb.toString();
    }

    private String buildAlterSequenceSql(String seq, Map<String, String> src, Map<String, String> tgt) {
        StringBuilder sb = new StringBuilder();
        // If current value or is_called differ, emit setval
        boolean currentDiffers = !safeEq(src.get("current"), tgt.get("current"));
        boolean isCalledDiffers = !safeEq(src.get("is_called"), tgt.get("is_called"));
        if (currentDiffers || isCalledDiffers) {
            boolean isCalled = "true".equals(src.get("is_called"));
            String cur = src.get("current");
            sb.append("SELECT setval('public.").append(seq).append("', ").append(cur).append(", ").append(isCalled).append(");\n");
        }
        // Owned by difference
        if (!safeEq(src.get("owned_by"), tgt.get("owned_by"))) {
            if (src.containsKey("owned_by")) {
                sb.append("ALTER SEQUENCE public.").append(seq).append(" OWNED BY ").append(src.get("owned_by")).append(";\n");
            } else {
                sb.append("ALTER SEQUENCE public.").append(seq).append(" OWNED BY NONE;\n");
            }
        }
        // Basic param differences
        boolean hasAlter = false;
        StringBuilder alter = new StringBuilder();
        alter.append("ALTER SEQUENCE public.").append(seq);
        if (!safeEq(src.get("increment"), tgt.get("increment"))) {
            alter.append(" INCREMENT BY ").append(src.get("increment"));
            hasAlter = true;
        }
        if (!safeEq(src.get("min"), tgt.get("min"))) {
            alter.append(" MINVALUE ").append(src.get("min"));
            hasAlter = true;
        }
        if (!safeEq(src.get("max"), tgt.get("max"))) {
            alter.append(" MAXVALUE ").append(src.get("max"));
            hasAlter = true;
        }
        if (!safeEq(src.get("start"), tgt.get("start"))) {
            alter.append(" RESTART WITH ").append(src.get("start"));
            hasAlter = true;
        }
        if (!safeEq(src.get("cycle"), tgt.get("cycle"))) {
            alter.append(" ").append("YES".equals(src.get("cycle")) ? "CYCLE" : "NO CYCLE");
            hasAlter = true;
        }
        if (hasAlter) {
            alter.append(";");
            sb.append(alter);
        }
        // Trim trailing newline
        String result = sb.toString();
        if (result.endsWith("\n")) result = result.substring(0, result.length() - 1);
        return result;
    }

    private String getSequenceDdl(Connection conn, String seq) throws Exception {
        Map<String, String> p = getSequenceFullParams(conn, seq);
        if (p.isEmpty()) return "CREATE SEQUENCE public." + seq + ";";
        StringBuilder sb = new StringBuilder();
        sb.append("CREATE SEQUENCE public.").append(seq);
        sb.append(" INCREMENT BY ").append(p.get("increment"));
        sb.append(" MINVALUE ").append(p.get("min"));
        sb.append(" MAXVALUE ").append(p.get("max"));
        sb.append(" START WITH ").append(p.get("start"));
        if ("YES".equals(p.get("cycle"))) sb.append(" CYCLE");
        sb.append(";");
        return sb.toString();
    }



    // --- 3. Compare tables ---
    private void compareTables(Connection srcConn, Connection tgtConn, List<SyncGroup> result) throws Exception {
        Set<String> srcTables = getTableNames(srcConn);
        Set<String> tgtTables = getTableNames(tgtConn);

        SyncGroup addGroup = new SyncGroup(SyncGroup.GroupType.ADD);
        for (String t : srcTables) {
            if (!tgtTables.contains(t)) {
                SyncItem item = new SyncItem();
                item.tableName = t;
                item.diffType = SyncGroup.GroupType.ADD;
                item.sourceDdl = getCreateTableSql(srcConn, t);
                item.targetDdl = "";
                item.syncSql = item.sourceDdl;
                addGroup.items.add(item);
            }
        }
        if (!addGroup.items.isEmpty()) result.add(addGroup);

        SyncGroup dropGroup = new SyncGroup(SyncGroup.GroupType.DROP);
        for (String t : tgtTables) {
            if (!srcTables.contains(t)) {
                SyncItem item = new SyncItem();
                item.tableName = t;
                item.diffType = SyncGroup.GroupType.DROP;
                item.sourceDdl = "";
                item.targetDdl = getCreateTableSql(tgtConn, t);
                item.syncSql = "DROP TABLE IF EXISTS public." + t + ";";
                dropGroup.items.add(item);
            }
        }
        if (!dropGroup.items.isEmpty()) result.add(dropGroup);

        SyncGroup modifyGroup = new SyncGroup(SyncGroup.GroupType.MODIFY);
        for (String t : srcTables) {
            if (!tgtTables.contains(t)) continue;
            Map<String, ColumnInfo> src = getColumns(srcConn, t);
            Map<String, ColumnInfo> tgt = getColumns(tgtConn, t);
            if (columnsDiffer(src, tgt)) {
                SyncItem item = buildModifyItem(t, src, tgt, srcConn, tgtConn);
                if (item != null) modifyGroup.items.add(item);
            }
        }
        if (!modifyGroup.items.isEmpty()) result.add(modifyGroup);
    }

    // --- 4. Comments ---
    private void compareComments(Connection srcConn, Connection tgtConn, List<SyncGroup> result) throws Exception {
        Map<String, String> srcTableComments = getTableComments(srcConn);
        Map<String, String> tgtTableComments = getTableComments(tgtConn);
        Map<String, Map<String, String>> srcColComments = getColumnComments(srcConn);
        Map<String, Map<String, String>> tgtColComments = getColumnComments(tgtConn);

        SyncGroup commentGroup = new SyncGroup(SyncGroup.GroupType.COMMENT);
        List<SyncItem> items = new ArrayList<>();

        for (String table : srcTableComments.keySet()) {
            String srcComment = srcTableComments.get(table);
            String tgtComment = tgtTableComments.get(table);
            if (!safeEq(srcComment, tgtComment)) {
                SyncItem item = new SyncItem();
                item.tableName = table + " (表注释)";
                item.diffType = SyncGroup.GroupType.COMMENT;
                item.sourceDdl = srcComment != null ? srcComment : "";
                item.targetDdl = tgtComment != null ? tgtComment : "";
                item.syncSql = "COMMENT ON TABLE public." + table + " IS \'" + escapeSql(srcComment) + "\';";
                items.add(item);
            }
        }

        for (String table : srcColComments.keySet()) {
            Map<String, String> srcCols = srcColComments.get(table);
            Map<String, String> tgtCols = tgtColComments.get(table);
            for (String col : srcCols.keySet()) {
                String srcComment = srcCols.get(col);
                String tgtComment = tgtCols != null ? tgtCols.get(col) : null;
                if (!safeEq(srcComment, tgtComment)) {
                    SyncItem item = new SyncItem();
                    item.tableName = table + "." + col;
                    item.diffType = SyncGroup.GroupType.COMMENT;
                    item.sourceDdl = srcComment != null ? srcComment : "";
                    item.targetDdl = tgtComment != null ? tgtComment : "";
                    item.syncSql = "COMMENT ON COLUMN public." + table + "." + col + " IS \'" + escapeSql(srcComment) + "\';";
                    items.add(item);
                }
            }
        }

        if (!items.isEmpty()) {
            commentGroup.items = items;
            result.add(commentGroup);
        }
    }

    private Map<String, String> getTableComments(Connection conn) throws Exception {
        Map<String, String> comments = new HashMap<>();
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(
                 "SELECT c.relname, obj_description(c.oid) " +
                 "FROM pg_class c JOIN pg_namespace n ON n.oid = c.relnamespace " +
                 "WHERE n.nspname = 'public' AND c.relkind = 'r' AND obj_description(c.oid) IS NOT NULL")) {
            while (rs.next()) {
                comments.put(rs.getString("relname"), rs.getString("obj_description"));
            }
        }
        return comments;
    }

    private Map<String, Map<String, String>> getColumnComments(Connection conn) throws Exception {
        Map<String, Map<String, String>> comments = new LinkedHashMap<>();
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(
                 "SELECT c.relname, a.attname, col_description(c.oid, a.attnum) AS col_comment " +
                 "FROM pg_class c JOIN pg_attribute a ON a.attrelid = c.oid " +
                 "JOIN pg_namespace n ON n.oid = c.relnamespace " +
                 "WHERE n.nspname = 'public' AND c.relkind = 'r' AND a.attnum > 0 " +
                 "AND NOT a.attisdropped AND col_description(c.oid, a.attnum) IS NOT NULL")) {
            while (rs.next()) {
                String table = rs.getString("relname");
                String col = rs.getString("attname");
                String comment = rs.getString("col_comment");
                comments.computeIfAbsent(table, k -> new HashMap<>()).put(col, comment);
            }
        }
        return comments;
    }

    private String escapeSql(String s) {
        if (s == null) return "";
        return s.replace("'", "''");
    }

    // --- 5. Foreign Keys and Unique Constraints ---
    private void compareConstraints(Connection srcConn, Connection tgtConn, List<SyncGroup> result) throws Exception {
        Map<String, String> srcConstraints = getFkUniqueConstraints(srcConn);
        Map<String, String> tgtConstraints = getFkUniqueConstraints(tgtConn);

        SyncGroup fkGroup = new SyncGroup(SyncGroup.GroupType.FK);
        for (String name : srcConstraints.keySet()) {
            if (!tgtConstraints.containsKey(name)) {
                SyncItem item = new SyncItem();
                item.tableName = name;
                item.diffType = SyncGroup.GroupType.FK;
                item.sourceDdl = srcConstraints.get(name);
                item.targetDdl = "";
                item.syncSql = srcConstraints.get(name) + ";";
                fkGroup.items.add(item);
            }
        }
        if (!fkGroup.items.isEmpty()) result.add(fkGroup);
    }

    private Map<String, String> getFkUniqueConstraints(Connection conn) throws Exception {
        Map<String, String> constraints = new LinkedHashMap<>();
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(
                 "SELECT tc.constraint_name, tc.constraint_type, tc.table_name, " +
                 "pg_get_constraintdef(tc.constraint_name::regclass) AS def " +
                 "FROM information_schema.table_constraints tc " +
                 "WHERE tc.table_schema = 'public' AND tc.constraint_type IN ('FOREIGN KEY', 'UNIQUE')")) {
            while (rs.next()) {
                String cName = rs.getString("constraint_name");
                String table = rs.getString("table_name");
                String def = rs.getString("def");
                // Reconstruct: ALTER TABLE table ADD CONSTRAINT name def
                String sql = "ALTER TABLE public." + table + " ADD CONSTRAINT " + cName + " " + def;
                constraints.put(cName, sql);
            }
        }
        return constraints;
    }

    // --- 6. Indexes (non-primary-key) ---
    private void compareIndexes(Connection srcConn, Connection tgtConn, List<SyncGroup> result) throws Exception {
        Map<String, String> srcIndexes = getNonPkIndexes(srcConn);
        Map<String, String> tgtIndexes = getNonPkIndexes(tgtConn);

        SyncGroup indexGroup = new SyncGroup(SyncGroup.GroupType.INDEX);
        for (String name : srcIndexes.keySet()) {
            if (!tgtIndexes.containsKey(name)) {
                SyncItem item = new SyncItem();
                item.tableName = name;
                item.diffType = SyncGroup.GroupType.INDEX;
                item.sourceDdl = srcIndexes.get(name);
                item.targetDdl = "";
                item.syncSql = srcIndexes.get(name) + ";";
                indexGroup.items.add(item);
            }
        }
        if (!indexGroup.items.isEmpty()) result.add(indexGroup);
    }

    private Map<String, String> getNonPkIndexes(Connection conn) throws Exception {
        Map<String, String> indexes = new LinkedHashMap<>();
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(
                 "SELECT indexname, indexdef FROM pg_indexes " +
                 "WHERE schemaname = 'public' AND indexname NOT LIKE '%_pkey'")) {
            while (rs.next()) {
                indexes.put(rs.getString("indexname"), rs.getString("indexdef"));
            }
        }
        return indexes;
    }

    // --- 7. Views ---
    private void compareViews(Connection srcConn, Connection tgtConn, List<SyncGroup> result) throws Exception {
        Map<String, String> srcViews = getViews(srcConn);
        Map<String, String> tgtViews = getViews(tgtConn);

        SyncGroup viewGroup = new SyncGroup(SyncGroup.GroupType.VIEW);
        for (String name : srcViews.keySet()) {
            String srcDef = srcViews.get(name);
            String tgtDef = tgtViews.get(name);
            if (tgtDef == null) {
                // New view
                SyncItem item = new SyncItem();
                item.tableName = name;
                item.diffType = SyncGroup.GroupType.VIEW;
                item.sourceDdl = srcDef;
                item.targetDdl = "";
                item.syncSql = "CREATE OR REPLACE VIEW public." + name + " AS\n" + srcDef + ";";
                viewGroup.items.add(item);
            } else if (!safeEq(srcDef, tgtDef)) {
                // Modified view
                SyncItem item = new SyncItem();
                item.tableName = name;
                item.diffType = SyncGroup.GroupType.VIEW;
                item.sourceDdl = srcDef;
                item.targetDdl = tgtDef;
                item.syncSql = "CREATE OR REPLACE VIEW public." + name + " AS\n" + srcDef + ";";
                viewGroup.items.add(item);
            }
        }
        if (!viewGroup.items.isEmpty()) result.add(viewGroup);
    }

    private Map<String, String> getViews(Connection conn) throws Exception {
        Map<String, String> views = new LinkedHashMap<>();
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(
                 "SELECT viewname, pg_get_viewdef(c.oid) AS def " +
                 "FROM pg_views v JOIN pg_class c ON c.relname = v.viewname " +
                 "JOIN pg_namespace n ON n.oid = c.relnamespace " +
                 "WHERE v.schemaname = 'public'")) {
            while (rs.next()) {
                views.put(rs.getString("viewname"), rs.getString("def"));
            }
        }
        return views;
    }

    // --- 8. Functions ---
    private void compareFunctions(Connection srcConn, Connection tgtConn, List<SyncGroup> result) throws Exception {
        Map<String, String> srcFuncs = getFunctions(srcConn);
        Map<String, String> tgtFuncs = getFunctions(tgtConn);

        SyncGroup funcGroup = new SyncGroup(SyncGroup.GroupType.FUNCTION);
        for (String sig : srcFuncs.keySet()) {
            String srcDef = srcFuncs.get(sig);
            String tgtDef = tgtFuncs.get(sig);
            if (tgtDef == null) {
                SyncItem item = new SyncItem();
                item.tableName = sig;
                item.diffType = SyncGroup.GroupType.FUNCTION;
                item.sourceDdl = srcDef;
                item.targetDdl = "";
                // pg_get_functiondef already includes CREATE OR REPLACE
                item.syncSql = srcDef + ";";
                funcGroup.items.add(item);
            } else if (!safeEq(srcDef, tgtDef)) {
                SyncItem item = new SyncItem();
                item.tableName = sig;
                item.diffType = SyncGroup.GroupType.FUNCTION;
                item.sourceDdl = srcDef;
                item.targetDdl = tgtDef;
                item.syncSql = srcDef + ";";
                funcGroup.items.add(item);
            }
        }
        if (!funcGroup.items.isEmpty()) result.add(funcGroup);
    }

    private Map<String, String> getFunctions(Connection conn) throws Exception {
        Map<String, String> funcs = new LinkedHashMap<>();
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(
                 "SELECT proname, pg_get_functiondef(oid) AS def " +
                 "FROM pg_proc WHERE pronamespace = (SELECT oid FROM pg_namespace WHERE nspname = 'public') " +
                 "AND prokind = 'f'")) {
            while (rs.next()) {
                String name = rs.getString("proname");
                String def = rs.getString("def");
                // Use a simplified signature as key: extract from the CREATE OR REPLACE FUNCTION line
                String sig = name;
                // Try to parse the full signature from def
                if (def != null) {
                    int idx = def.indexOf('(');
                    if (idx > 0) {
                        // Extract "function_name(args)" part
                        String prefix = def.substring(0, idx);
                        // Get the function name part (after "CREATE OR REPLACE FUNCTION")
                        String fnName = prefix.replace("CREATE OR REPLACE FUNCTION", "").trim();
                        if (fnName.startsWith("public.")) fnName = fnName.substring(7);
                        // Find closing paren
                        int closeIdx = def.indexOf(')', idx);
                        if (closeIdx > idx) {
                            sig = fnName + def.substring(idx, closeIdx + 1);
                        }
                    }
                }
                funcs.put(sig, def);
            }
        }
        return funcs;
    }

    // --- 9. Triggers ---
    private void compareTriggers(Connection srcConn, Connection tgtConn, List<SyncGroup> result) throws Exception {
        Map<String, String> srcTriggers = getTriggers(srcConn);
        Map<String, String> tgtTriggers = getTriggers(tgtConn);

        SyncGroup trigGroup = new SyncGroup(SyncGroup.GroupType.TRIGGER);
        for (String name : srcTriggers.keySet()) {
            if (!tgtTriggers.containsKey(name)) {
                SyncItem item = new SyncItem();
                item.tableName = name;
                item.diffType = SyncGroup.GroupType.TRIGGER;
                item.sourceDdl = srcTriggers.get(name);
                item.targetDdl = "";
                item.syncSql = srcTriggers.get(name) + ";";
                trigGroup.items.add(item);
            }
        }
        if (!trigGroup.items.isEmpty()) result.add(trigGroup);
    }

    private Map<String, String> getTriggers(Connection conn) throws Exception {
        Map<String, String> triggers = new LinkedHashMap<>();
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(
                 "SELECT tgname, pg_get_triggerdef(oid) AS def " +
                 "FROM pg_trigger WHERE NOT tgisinternal")) {
            while (rs.next()) {
                triggers.put(rs.getString("tgname"), rs.getString("def"));
            }
        }
        return triggers;
    }

    // ==================== Table Helpers (preserved) ====================

    private Set<String> getTableNames(Connection conn) throws Exception {
        Set<String> tables = new HashSet<>();
        ResultSet rs = conn.getMetaData().getTables(null, "public", null, new String[]{"TABLE"});
        while (rs.next()) tables.add(rs.getString("TABLE_NAME"));
        rs.close();
        return tables;
    }

    private static class ColumnInfo {
        String name, type, nullable, defaultValue;
    }

    private String toSerialType(String type, String defVal) {
        if (defVal != null && defVal.startsWith("nextval(") && type != null) {
            switch (type) {
                case "smallint": return "smallserial";
                case "integer": return "serial";
                case "bigint": return "bigserial";
            }
        }
        return type;
    }

    private boolean columnsDiffer(Map<String, ColumnInfo> src, Map<String, ColumnInfo> tgt) {
        if (src.size() != tgt.size()) return true;
        for (String col : src.keySet()) {
            ColumnInfo s = src.get(col);
            ColumnInfo t = tgt.get(col);
            if (t == null) return true;
            if (!safeEq(s.type, t.type)) return true;
            if (!safeEq(s.nullable, t.nullable)) return true;
            if (!safeEq(s.defaultValue, t.defaultValue)) return true;
        }
        return false;
    }

    private Map<String, ColumnInfo> getColumns(Connection conn, String table) throws Exception {
        Map<String, ColumnInfo> cols = new HashMap<>();
        // Use format_type to get full type with modifiers (e.g. vector(512) instead of vector)
        String sql = "SELECT a.attname, " +
                "pg_catalog.format_type(a.atttypid, a.atttypmod) AS full_type, " +
                "CASE WHEN a.attnotnull THEN 'NO' ELSE 'YES' END AS nullable, " +
                "pg_get_expr(d.adbin, d.adrelid) AS default_val " +
                "FROM pg_attribute a " +
                "JOIN pg_class c ON c.oid = a.attrelid " +
                "LEFT JOIN pg_attrdef d ON d.adrelid = a.attrelid AND d.adnum = a.attnum " +
                "WHERE c.relname = ? AND c.relnamespace = (SELECT oid FROM pg_namespace WHERE nspname = 'public') " +
                "AND a.attnum > 0 AND NOT a.attisdropped " +
                "ORDER BY a.attnum";
        java.sql.PreparedStatement ps = conn.prepareStatement(sql);
        ps.setString(1, table);
        ResultSet rs = ps.executeQuery();
        while (rs.next()) {
            ColumnInfo ci = new ColumnInfo();
            ci.name = rs.getString("attname");
            ci.type = rs.getString("full_type");
            ci.nullable = rs.getString("nullable");
            ci.defaultValue = rs.getString("default_val");
            cols.put(ci.name.toLowerCase(), ci);
        }
        rs.close();
        ps.close();
        return cols;
    }

    private boolean safeEq(String a, String b) {
        if (a == null && b == null) return true;
        if (a == null || b == null) return false;
        return a.equals(b);
    }

    private String getCreateTableSql(Connection conn, String table) {
        try {
            StringBuilder sb = new StringBuilder();
            sb.append("CREATE TABLE public.").append(table).append(" (\n");
            // Use format_type for full type (e.g. vector(512))
            String sql = "SELECT a.attname, " +
                    "pg_catalog.format_type(a.atttypid, a.atttypmod) AS full_type, " +
                    "CASE WHEN a.attnotnull THEN true ELSE false END AS notnull, " +
                    "pg_get_expr(d.adbin, d.adrelid) AS default_val " +
                    "FROM pg_attribute a " +
                    "JOIN pg_class c ON c.oid = a.attrelid " +
                    "LEFT JOIN pg_attrdef d ON d.adrelid = a.attrelid AND d.adnum = a.attnum " +
                    "WHERE c.relname = ? AND c.relnamespace = (SELECT oid FROM pg_namespace WHERE nspname = 'public') " +
                    "AND a.attnum > 0 AND NOT a.attisdropped " +
                    "ORDER BY a.attnum";
            java.sql.PreparedStatement ps = conn.prepareStatement(sql);
            ps.setString(1, table);
            ResultSet rs = ps.executeQuery();
            boolean first = true;
            while (rs.next()) {
                if (!first) sb.append(",\n");
                first = false;
                String col = rs.getString("attname");
                String type = rs.getString("full_type");
                boolean notNull = rs.getBoolean("notnull");
                String def = rs.getString("default_val");
                String finalType = toSerialType(type, def);
                sb.append("  ").append(col).append(" ").append(finalType);
                if (notNull && "serial".equals(finalType) || "bigserial".equals(finalType) || "smallserial".equals(finalType)) {
                    // serial types already include NOT NULL
                } else if (notNull) {
                    sb.append(" NOT NULL");
                }
                boolean isSerial = finalType.toLowerCase().contains("serial");
                if (!isSerial && def != null) sb.append(" DEFAULT ").append(def);
            }
            rs.close();
            ps.close();

            String pkSql = "SELECT string_agg(a.attname, ', ' ORDER BY array_position(con.conkey, a.attnum)) " +
                    "FROM pg_constraint con " +
                    "JOIN pg_attribute a ON a.attrelid = con.conrelid AND a.attnum = ANY(con.conkey) " +
                    "WHERE con.contype = 'p' AND con.conrelid = (SELECT oid FROM pg_class WHERE relname = ?) " +
                    "AND con.connamespace = (SELECT oid FROM pg_namespace WHERE nspname = 'public')";
            java.sql.PreparedStatement pkPs = conn.prepareStatement(pkSql);
            pkPs.setString(1, table);
            ResultSet pkRs = pkPs.executeQuery();
            if (pkRs.next()) {
                String pk = pkRs.getString(1);
                if (pk != null && !pk.isEmpty()) {
                    sb.append(",\n  PRIMARY KEY (").append(pk).append(")");
                }
            }
            pkRs.close();
            pkPs.close();

            sb.append("\n);");
            return sb.toString();
        } catch (Exception e) {
            return "-- Error generating DDL for " + table + ": " + e.getMessage();
        }
    }

    private SyncItem buildModifyItem(String table, Map<String, ColumnInfo> src, Map<String, ColumnInfo> tgt,
                                      Connection srcConn, Connection tgtConn) {
        List<SyncField> fields = new ArrayList<>();
        StringBuilder sqlSb = new StringBuilder();

        for (String col : src.keySet()) {
            ColumnInfo s = src.get(col);
            ColumnInfo t = tgt.get(col);
            if (t == null) {
                SyncField f = new SyncField();
                f.fieldName = s.name;
                f.diffType = SyncField.DiffType.ADD_FIELD;
                f.sourceType = s.type;
                fields.add(f);
                sqlSb.append("ALTER TABLE ").append(table)
                    .append(" ADD COLUMN ").append(s.name).append(" ").append(s.type).append(";\n");
            } else {
                if (!safeEq(s.type, t.type)) {
                    SyncField f = new SyncField();
                    f.fieldName = s.name;
                    f.diffType = SyncField.DiffType.MODIFY_TYPE;
                    f.sourceType = s.type;
                    f.targetType = t.type;
                    fields.add(f);
                    sqlSb.append("ALTER TABLE ").append(table)
                        .append(" ALTER COLUMN ").append(s.name)
                        .append(" TYPE ").append(s.type).append(";\n");
                }
                if (!safeEq(s.nullable, t.nullable)) {
                    SyncField f = new SyncField();
                    f.fieldName = s.name;
                    f.diffType = SyncField.DiffType.MODIFY_NULLABLE;
                    f.sourceNullable = s.nullable;
                    f.targetNullable = t.nullable;
                    fields.add(f);
                    sqlSb.append("ALTER TABLE ").append(table)
                        .append(" ALTER COLUMN ").append(s.name)
                        .append(" ").append("YES".equals(t.nullable) ? "DROP NOT NULL" : "SET NOT NULL")
                        .append(";\n");
                }
                if (!safeEq(s.defaultValue, t.defaultValue)) {
                    SyncField f = new SyncField();
                    f.fieldName = s.name;
                    f.diffType = SyncField.DiffType.MODIFY_DEFAULT;
                    f.sourceDefault = s.defaultValue;
                    f.targetDefault = t.defaultValue;
                    fields.add(f);
                    sqlSb.append("ALTER TABLE ").append(table)
                        .append(" ALTER COLUMN ").append(s.name)
                        .append(" SET DEFAULT ").append(t.defaultValue != null ? t.defaultValue : "NULL")
                        .append(";\n");
                }
            }
        }
        for (String col : tgt.keySet()) {
            if (!src.containsKey(col)) {
                ColumnInfo tc = tgt.get(col);
                SyncField f = new SyncField();
                f.fieldName = tc.name;
                f.diffType = SyncField.DiffType.DROP_FIELD;
                f.sourceType = tc.type;
                fields.add(f);
                sqlSb.append("ALTER TABLE ").append(table)
                    .append(" DROP COLUMN IF EXISTS ").append(tc.name).append(";\n");
            }
        }

        if (fields.isEmpty()) return null;

        SyncItem item = new SyncItem();
        item.tableName = table;
        item.diffType = SyncGroup.GroupType.MODIFY;
        item.fields = fields;
        item.sourceDdl = getCreateTableSql(srcConn, table);
        item.targetDdl = getCreateTableSql(tgtConn, table);
        item.syncSql = sqlSb.toString();
        return item;
    }

    // ==================== Generate Script (ordered output) ====================

    private void generateScript() {
        List<SyncItem> checkedItems = adapter.getAllCheckedItems();
        if (checkedItems.isEmpty()) {
            Toast.makeText(this, "\u8BF7\u5148\u52FE\u9009\u8981\u540C\u6B65\u7684\u9879\u76EE", Toast.LENGTH_SHORT).show();
            return;
        }

        StringBuilder sb = new StringBuilder();
        sb.append("-- \u7ED3\u6784\u540C\u6B65 SQL\uFF08\u6E90 -> \u76EE\u6807\uFF09\n");
        sb.append("-- \u751F\u6210\u65F6\u95F4: ").append(new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date())).append("\n\n");

        // Ordered output:
        // 1. Extensions
        appendGroupSql(sb, checkedItems, SyncGroup.GroupType.EXTENSION, "\u6269\u5C55");
        // 2. Sequences
        appendGroupSql(sb, checkedItems, SyncGroup.GroupType.SEQUENCE, "\u5E8F\u5217");
        // 3. Add tables
        appendGroupSql(sb, checkedItems, SyncGroup.GroupType.ADD, "\u65B0\u589E\u8868");
        // 4. Comments (table + column)
        appendGroupSql(sb, checkedItems, SyncGroup.GroupType.COMMENT, "\u6CE8\u91CA");
        // 5. Modify tables
        appendModifySql(sb, checkedItems);
        // 6. Foreign keys / unique constraints
        appendGroupSql(sb, checkedItems, SyncGroup.GroupType.FK, "\u5916\u952E/\u552F\u4E00\u7EA6\u675F");
        // 7. Indexes
        appendGroupSql(sb, checkedItems, SyncGroup.GroupType.INDEX, "\u7D22\u5F15");
        // 8. Views
        appendGroupSql(sb, checkedItems, SyncGroup.GroupType.VIEW, "\u89C6\u56FE");
        // 9. Functions
        appendGroupSql(sb, checkedItems, SyncGroup.GroupType.FUNCTION, "\u51FD\u6570");
        // 10. Triggers
        appendGroupSql(sb, checkedItems, SyncGroup.GroupType.TRIGGER, "\u89E6\u53D1\u5668");
        // 11. Drop tables (last)
        appendGroupSql(sb, checkedItems, SyncGroup.GroupType.DROP, "\u5220\u9664\u8868");

        generatedSql = sb.toString();

        if (deployScriptFragment != null) {
            deployScriptFragment.setScript(generatedSql);
        }
        bottomViewPager.setCurrentItem(1, true);

        Toast.makeText(this, "\u5DF2\u751F\u6210 " + checkedItems.size() + " \u9879\u540C\u6B65\u811A\u672C", Toast.LENGTH_SHORT).show();
    }

    private void appendGroupSql(StringBuilder sb, List<SyncItem> checkedItems,
                                SyncGroup.GroupType type, String label) {
        for (SyncItem item : checkedItems) {
            if (item.diffType == type) {
                sb.append("-- ").append(label).append(": ").append(item.tableName).append("\n");
                sb.append(item.syncSql).append("\n\n");
            }
        }
    }

    private void appendModifySql(StringBuilder sb, List<SyncItem> checkedItems) {
        for (SyncItem item : checkedItems) {
            if (item.diffType != SyncGroup.GroupType.MODIFY) continue;
            sb.append("-- \u4FEE\u6539\u8868: ").append(item.tableName).append("\n");
            for (SyncField f : item.fields) {
                if (!f.checked) continue;
                switch (f.diffType) {
                    case ADD_FIELD:
                        sb.append("ALTER TABLE ").append(item.tableName)
                           .append(" ADD COLUMN ").append(f.fieldName)
                           .append(" ").append(f.sourceType).append(";\n");
                        break;
                    case DROP_FIELD:
                        sb.append("ALTER TABLE ").append(item.tableName)
                           .append(" DROP COLUMN IF EXISTS ").append(f.fieldName).append(";\n");
                        break;
                    case MODIFY_TYPE:
                        sb.append("ALTER TABLE public.").append(item.tableName)
                           .append(" ALTER COLUMN ").append(f.fieldName)
                           .append(" TYPE ").append(f.sourceType).append(";\n");
                        break;
                    case MODIFY_NULLABLE:
                        sb.append("ALTER TABLE public.").append(item.tableName)
                           .append(" ALTER COLUMN ").append(f.fieldName)
                           .append(" ").append("YES".equals(f.sourceNullable) ? "DROP NOT NULL" : "SET NOT NULL")
                           .append(";\n");
                        break;
                    case MODIFY_DEFAULT:
                        sb.append("ALTER TABLE public.").append(item.tableName)
                           .append(" ALTER COLUMN ").append(f.fieldName)
                           .append(" SET DEFAULT ").append(f.sourceDefault != null ? f.sourceDefault : "NULL")
                           .append(";\n");
                        break;
                }
            }
            sb.append("\n");
        }
    }

    // ==================== Execute Sync ====================

    private void executeSync() {
        if (generatedSql == null || generatedSql.trim().isEmpty()) {
            Toast.makeText(this, "\u8BF7\u5148\u70B9\u51FB\u300C\u751F\u6210\u811A\u672C\u300D", Toast.LENGTH_LONG).show();
            return;
        }

        boolean hasDrop = generatedSql.contains("DROP");
        if (hasDrop) {
            new AlertDialog.Builder(this)
                    .setTitle("\u26A0\uFE0F \u5371\u9669\u64CD\u4F5C\u786E\u8BA4")
                    .setMessage("\u540C\u6B65\u811A\u672C\u5305\u542B DROP \u64CD\u4F5C\uFF0C\u6B64\u64CD\u4F5C\u4E0D\u53EF\u9006\uFF01\n\n\u786E\u5B9A\u8981\u5728\u76EE\u6807\u6570\u636E\u5E93\u4E0A\u6267\u884C\uFF1F")
                    .setPositiveButton("\u786E\u5B9A\u6267\u884C", (d, w) -> doExecute())
                    .setNegativeButton("\u53D6\u6D88", null)
                    .show();
        } else {
            doExecute();
        }
    }

    private AlertDialog progressDialog;
    private TextView progressText;

    private void showProgressDialog(int total) {
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding((int)(dp * 20), (int)(dp * 16), (int)(dp * 20), (int)(dp * 8));

        progressText = new TextView(this);
        progressText.setTextColor(Color.parseColor("#C0CAF5"));
        progressText.setTextSize(13);
        progressText.setTypeface(android.graphics.Typeface.MONOSPACE);
        progressText.setText("\u51C6\u5907\u6267\u884C...\n");
        ScrollView scrollView = new ScrollView(this);
        scrollView.addView(progressText);
        LinearLayout.LayoutParams scrollLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, (int)(dp * 200));
        scrollView.setLayoutParams(scrollLp);
        container.addView(scrollView);

        ProgressBar pBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        pBar.setMax(total);
        pBar.setProgress(0);
        LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        barLp.topMargin = (int)(dp * 8);
        pBar.setLayoutParams(barLp);
        container.addView(pBar);

        progressDialog = new AlertDialog.Builder(this)
                .setTitle("\u6267\u884C\u540C\u6B65")
                .setView(container)
                .setCancelable(false)
                .setNegativeButton("\u540E\u53F0\u6267\u884C", (d, w) -> progressDialog.dismiss())
                .create();
        progressDialog.show();
    }

    private void updateProgress(int done, int total, int failed, String failMsg) {
        if (progressText == null) return;
        StringBuilder sb = new StringBuilder();
        sb.append("\u603B\u8BA1: ").append(total).append(" \u6761\n");
        sb.append("\u5DF2\u6267\u884C: ").append(done).append(" \u6761");
        if (failed > 0) sb.append(" | \u5931\u8D25: ").append(failed).append(" \u6761");
        sb.append("\n\n");
        if (!failMsg.isEmpty()) sb.append(failMsg);
        if (progressDialog != null && progressDialog.isShowing()) {
            progressText.setText(sb.toString());
        }
    }

    private void doExecute() {
        int tgtIdx = spTarget.getSelectedItemPosition();
        if (tgtIdx == 0) {
            Toast.makeText(this, "\u8BF7\u9009\u62E9\u76EE\u6807\u8FDE\u63A5", Toast.LENGTH_SHORT).show();
            return;
        }
        DatabaseConnection target = connections.get(tgtIdx - 1);

        btnExecute.setEnabled(false);
        progressBar.setVisibility(View.VISIBLE);
        Toast.makeText(this, "\u6B63\u5728\u6267\u884C\u540C\u6B65...", Toast.LENGTH_SHORT).show();

        new Thread(() -> {
            try {
                Class.forName("org.postgresql.Driver");
                Connection conn = DriverManager.getConnection(
                        target.getJdbcUrl(), target.getUser(), target.getPassword());
                Statement stmt = conn.createStatement();

                // Split by ; and strip comment lines
                String[] parts = generatedSql.split(";");
                List<String> sqlList = new ArrayList<>();
                for (String part : parts) {
                    StringBuilder cleanSql = new StringBuilder();
                    for (String line : part.split("\n")) {
                        String trimmed = line.trim();
                        if (!trimmed.isEmpty() && !trimmed.startsWith("--")) {
                            cleanSql.append(trimmed).append(" ");
                        }
                    }
                    String sql = cleanSql.toString().trim();
                    if (!sql.isEmpty()) sqlList.add(sql);
                }

                final int total = sqlList.size();
                final int[] success = {0};
                final int[] failed = {0};
                final StringBuilder[] failLog = {new StringBuilder()};

                runOnUiThread(() -> showProgressDialog(total));

                for (int i = 0; i < sqlList.size(); i++) {
                    String sql = sqlList.get(i);
                    try {
                        stmt.execute(sql);
                        success[0]++;
                    } catch (Exception se) {
                        failed[0]++;
                        String shortSql = sql.length() > 80 ? sql.substring(0, 80) + "..." : sql;
                        failLog[0].append("\u274C SQL ").append(i + 1).append(": ").append(shortSql).append("\n");
                        failLog[0].append("   \u539F\u56E0: ").append(se.getMessage()).append("\n\n");
                    }
                    final int done = i + 1;
                    runOnUiThread(() -> updateProgress(done, total, failed[0], failLog[0].toString()));
                }

                stmt.close();
                conn.close();

                runOnUiThread(() -> {
                    if (progressDialog != null && progressDialog.isShowing()) {
                        progressText.setText(progressText.getText() + "\n\u2705 \u540C\u6B65\u5B8C\u6210: \u6210\u529F " + success[0] + " \u6761, \u5931\u8D25 " + failed[0] + " \u6761");
                    }
                    btnExecute.setEnabled(true);
                    progressBar.setVisibility(View.GONE);
                    if (failed[0] == 0 && progressDialog != null) {
                        progressDialog.dismiss();
                        Toast.makeText(this, "\u2705 \u5168\u90E8\u6267\u884C\u6210\u529F (" + success[0] + " \u6761)", Toast.LENGTH_LONG).show();
                    }
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    if (progressDialog != null && progressDialog.isShowing()) {
                        progressText.setText(progressText.getText() + "\n\u274C \u8FDE\u63A5\u5931\u8D25: " + e.getMessage());
                    }
                    btnExecute.setEnabled(true);
                    progressBar.setVisibility(View.GONE);
                });
            }
        }).start();
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == android.R.id.home) finish();
        return true;
    }
}
