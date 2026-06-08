package com.likefr.sqlstudio;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.EditText;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.likefr.sqlstudio.adapter.ConnectionAdapter;
import com.likefr.sqlstudio.data.ConnectionManager;
import com.likefr.sqlstudio.data.DatabaseConnection;

import java.util.ArrayList;
import java.util.List;

public class MainActivity extends AppCompatActivity {

    private ConnectionManager connectionManager;
    private ConnectionAdapter adapter;
    private List<DatabaseConnection> connections = new ArrayList<>();
    private RecyclerView recyclerView;
    private View emptyState;
    private MaterialButton fabAdd;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        getWindow().setStatusBarColor(android.graphics.Color.parseColor("#0D0D0D"));
        getWindow().setNavigationBarColor(android.graphics.Color.parseColor("#0D0D0D"));

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);

        connectionManager = new ConnectionManager(this);

        recyclerView = findViewById(R.id.recyclerView);
        emptyState = findViewById(R.id.emptyState);
        fabAdd = findViewById(R.id.fabAdd);

        adapter = new ConnectionAdapter(connections, new ConnectionAdapter.OnItemClick() {
            @Override
            public void onClick(DatabaseConnection connection, int position) {
                Intent intent = new Intent(MainActivity.this, TerminalActivity.class);
                intent.putExtra("connectionId", connection.getId());
                startActivity(intent);
            }

            @Override
            public void onEdit(DatabaseConnection connection, int position) {
                showConnectionDialog(connection, position);
            }

            @Override
            public void onDelete(DatabaseConnection connection, int position) {
                new MaterialAlertDialogBuilder(MainActivity.this)
                        .setTitle("删除连接")
                        .setMessage("确定要删除「" + connection.getName() + "」吗？")
                        .setPositiveButton("删除", (dialog, which) -> {
                            connectionManager.deleteConnection(position);
                            refreshList();
                        })
                        .setNegativeButton("取消", null)
                        .show();
            }
        });

        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        recyclerView.setAdapter(adapter);

        fabAdd.setOnClickListener(v -> showConnectionDialog(null, -1));
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_main, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == R.id.action_settings) {
            startActivity(new Intent(this, SettingsActivity.class));
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshList();
    }

    private void refreshList() {
        connections = connectionManager.getConnections();
        adapter.update(connections);
        emptyState.setVisibility(connections.isEmpty() ? View.VISIBLE : View.GONE);
        recyclerView.setVisibility(connections.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private void showConnectionDialog(DatabaseConnection existing, int editIndex) {
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_connection, null);

        EditText etName = dialogView.findViewById(R.id.etName);
        EditText etHost = dialogView.findViewById(R.id.etHost);
        EditText etPort = dialogView.findViewById(R.id.etPort);
        EditText etDatabase = dialogView.findViewById(R.id.etDatabase);
        EditText etUser = dialogView.findViewById(R.id.etUser);
        EditText etPassword = dialogView.findViewById(R.id.etPassword);

        if (existing != null) {
            etName.setText(existing.getName());
            etHost.setText(existing.getHost());
            etPort.setText(existing.getPort());
            etDatabase.setText(existing.getDatabase());
            etUser.setText(existing.getUser());
            etPassword.setText(existing.getPassword());
        }

        String title = existing == null ? "新建连接" : "编辑连接";

        AlertDialog.Builder builder = new MaterialAlertDialogBuilder(this)
                .setTitle(title)
                .setView(dialogView)
                .setPositiveButton("保存", null)
                .setNegativeButton("取消", null);

        AlertDialog dialog = builder.create();

        dialog.setOnShowListener(d -> {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                String name = etName.getText().toString().trim();
                String host = etHost.getText().toString().trim();
                String port = etPort.getText().toString().trim();
                String database = etDatabase.getText().toString().trim();
                String user = etUser.getText().toString().trim();
                String password = etPassword.getText().toString().trim();

                if (host.isEmpty() || database.isEmpty() || user.isEmpty()) {
                    Toast.makeText(this, "请填写必要信息", Toast.LENGTH_SHORT).show();
                    return;
                }

                DatabaseConnection conn = new DatabaseConnection(host, port, database, user, password);
                if (!name.isEmpty()) conn.setName(name);
                else conn.setName(host + ":" + port + "/" + database);

                if (existing != null) {
                    conn.setId(existing.getId());
                    connectionManager.updateConnection(editIndex, conn);
                } else {
                    connectionManager.addConnection(conn);
                }
                refreshList();
                dialog.dismiss();
            });

            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> {
                String host = etHost.getText().toString().trim();
                String port = etPort.getText().toString().trim();
                String database = etDatabase.getText().toString().trim();
                String user = etUser.getText().toString().trim();
                String password = etPassword.getText().toString().trim();

                if (host.isEmpty()) {
                    Toast.makeText(this, "请填写主机地址", Toast.LENGTH_SHORT).show();
                    return;
                }

                DatabaseConnection testConn = new DatabaseConnection(host, port, database, user, password);
                com.likefr.sqlstudio.engine.SqlEngine engine =
                        new com.likefr.sqlstudio.engine.SqlEngine(testConn);
                engine.testConnection(new com.likefr.sqlstudio.engine.SqlEngine.ConnectCallback() {
                    @Override
                    public void onSuccess() {
                        runOnUiThread(() -> Toast.makeText(MainActivity.this, "连接成功", Toast.LENGTH_SHORT).show());
                    }
                    @Override
                    public void onError(Exception e) {
                        runOnUiThread(() -> Toast.makeText(MainActivity.this, "连接失败: " + e.getMessage(), Toast.LENGTH_LONG).show());
                    }
                });
            });
        });

        dialog.setButton(AlertDialog.BUTTON_NEUTRAL, "测试连接", (d, which) -> {});
        dialog.show();
    }
}
