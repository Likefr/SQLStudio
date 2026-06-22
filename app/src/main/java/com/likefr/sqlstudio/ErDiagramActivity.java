package com.likefr.sqlstudio;

import android.graphics.Color;
import android.os.Bundle;
import android.os.StrictMode;
import android.view.MenuItem;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.appbar.MaterialToolbar;
import com.likefr.sqlstudio.data.ErColumn;
import com.likefr.sqlstudio.data.ErRelation;
import com.likefr.sqlstudio.data.ErTableNode;
import com.likefr.sqlstudio.data.DatabaseConnection;
import com.likefr.sqlstudio.data.ConnectionManager;
import com.likefr.sqlstudio.engine.SqlEngine;
import com.likefr.sqlstudio.widget.ErDiagramView;

import java.sql.Connection;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class ErDiagramActivity extends AppCompatActivity {

    private ErDiagramView diagramView;
    private TextView zoomLabel;
    private View loadingLayout;
    private SqlEngine engine;
    private String connectionId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        StrictMode.setThreadPolicy(new StrictMode.ThreadPolicy.Builder().permitAll().build());
        getWindow().setStatusBarColor(Color.parseColor("#1A1B26"));
        getWindow().getDecorView().setSystemUiVisibility(
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
        getWindow().setNavigationBarColor(Color.parseColor("#1A1B26"));
        setContentView(R.layout.activity_er_diagram);

        connectionId = getIntent().getStringExtra("connectionId");
        if (connectionId == null) { toast("connection missing"); finish(); return; }

        MaterialToolbar toolbar = new MaterialToolbar(this);
        toolbar.setTitle("ER Diagram");
        toolbar.setTitleTextColor(Color.parseColor("#C0CAF5"));
        toolbar.setBackgroundColor(Color.parseColor("#1A1B26"));
        toolbar.setNavigationIcon(android.R.drawable.ic_menu_revert);
        toolbar.setNavigationOnClickListener(v -> finish());
        toolbar.inflateMenu(R.menu.menu_er_diagram);
        toolbar.setOnMenuItemClickListener(this::onMenuClick);
        toolbar.setElevation(0);

        android.widget.FrameLayout root = findViewById(android.R.id.content);
        root.addView(toolbar, 0, new android.widget.FrameLayout.LayoutParams(
            android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
            android.widget.FrameLayout.LayoutParams.WRAP_CONTENT));

        diagramView = findViewById(R.id.erDiagramView);
        zoomLabel = findViewById(R.id.tvZoomLevel);
        loadingLayout = findViewById(R.id.loadingLayout);

        diagramView.setOnTableClickListener(node -> showTableDetail(node));
        loadErData();
    }

    private boolean onMenuClick(MenuItem item) {
        if (item.getItemId() == R.id.er_fit) { diagramView.resetView(); return true; }
        if (item.getItemId() == R.id.er_reset) { loadErData(); return true; }
        return false;
    }

    private void loadErData() {
        loadingLayout.setVisibility(View.VISIBLE);
        ConnectionManager mgr = new ConnectionManager(this);
        DatabaseConnection conn = mgr.getConnectionById(connectionId);
        if (conn == null) { loadingLayout.setVisibility(View.GONE); toast("Connection not found"); finish(); return; }

        engine = new SqlEngine(conn);
        engine.connect(new SqlEngine.ConnectCallback() {
            @Override public void onSuccess() { runOnUiThread(() -> loadDataFromDb()); }
            @Override public void onError(Exception e) {
                runOnUiThread(() -> { loadingLayout.setVisibility(View.GONE); toast("Connect failed: " + e.getMessage()); finish(); });
            }
        });
    }

    private void loadDataFromDb() {
        new Thread(() -> {
            try {
                Connection jdbc = engine.getConnection();
                if (jdbc == null) { runOnUiThread(() -> { loadingLayout.setVisibility(View.GONE); toast("Not connected"); }); return; }

                List<ErTableNode> nodes = new ArrayList<>();
                List<ErRelation> relations = new ArrayList<>();
                Map<String, Set<String>> pkMap = new HashMap<>();
                Map<String, Set<String>> fkMap = new HashMap<>();

                ResultSet tableRs = jdbc.getMetaData().getTables(null, "public", null, new String[]{"TABLE"});
                List<String> tableNames = new ArrayList<>();
                while (tableRs.next()) tableNames.add(tableRs.getString("TABLE_NAME"));
                tableRs.close();

                for (String tn : tableNames) {
                    ResultSet pkRs = jdbc.getMetaData().getPrimaryKeys(null, "public", tn);
                    Set<String> pks = new HashSet<>();
                    while (pkRs.next()) pks.add(pkRs.getString("COLUMN_NAME"));
                    pkRs.close();
                    if (!pks.isEmpty()) pkMap.put(tn, pks);
                }

                for (String tn : tableNames) {
                    ResultSet fkRs = jdbc.getMetaData().getImportedKeys(null, "public", tn);
                    Set<String> fks = new HashSet<>();
                    while (fkRs.next()) {
                        String fkCol = fkRs.getString("FKCOLUMN_NAME");
                        String pkTable = fkRs.getString("PKTABLE_NAME");
                        String pkCol = fkRs.getString("PKCOLUMN_NAME");
                        fks.add(fkCol);
                        relations.add(new ErRelation(tn, fkCol, pkTable, pkCol));
                    }
                    fkRs.close();
                    if (!fks.isEmpty()) fkMap.put(tn, fks);
                }

                for (String tn : tableNames) {
                    ErTableNode node = new ErTableNode(tn);
                    ResultSet colRs = jdbc.getMetaData().getColumns(null, "public", tn, null);
                    while (colRs.next()) {
                        String colName = colRs.getString("COLUMN_NAME");
                        String dataType = colRs.getString("TYPE_NAME");
                        ErColumn col = new ErColumn(colName, dataType);
                        Set<String> pks = pkMap.get(tn), fks = fkMap.get(tn);
                        if (pks != null && pks.contains(colName)) col.isPrimaryKey = true;
                        if (fks != null && fks.contains(colName)) col.isForeignKey = true;
                        node.columns.add(col);
                    }
                    colRs.close();
                    // width/height set by ErDiagramView.measureNodes()
                    nodes.add(node);
                }

                runOnUiThread(() -> {
                    loadingLayout.setVisibility(View.GONE);
                    diagramView.setData(nodes, relations);
                    diagramView.resetView();
                    zoomLabel.setText(nodes.size() + " tables | " + relations.size() + " relations");
                });
            } catch (Exception e) {
                runOnUiThread(() -> { loadingLayout.setVisibility(View.GONE); toast("Load failed: " + e.getMessage()); });
            }
        }).start();
    }

    private void showTableDetail(ErTableNode node) {
        StringBuilder sb = new StringBuilder();
        sb.append("Columns: ").append(node.columns.size()).append("\n\n");
        for (ErColumn col : node.columns) {
            String key = col.isPrimaryKey ? "PK " : col.isForeignKey ? "FK " : "   ";
            sb.append(key).append(col.columnName).append("  ").append(col.dataType).append("\n");
        }
        new AlertDialog.Builder(this)
            .setTitle(node.tableName)
            .setMessage(sb.toString())
            .setPositiveButton("Close", null)
            .show();
    }

    private void toast(String msg) { Toast.makeText(this, msg, Toast.LENGTH_LONG).show(); }

    @Override
    protected void onDestroy() { super.onDestroy(); if (engine != null) engine.disconnect(); }
}
