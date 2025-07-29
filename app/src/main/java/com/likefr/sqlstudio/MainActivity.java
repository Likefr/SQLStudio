package com.likefr.sqlstudio;

import android.app.ProgressDialog;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.os.Bundle;
import android.os.Handler;
import android.view.KeyEvent;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import com.alibaba.fastjson.JSONObject;
import com.likefr.sqlstudio.adapter.RedEnvelopeAdapter;
import com.likefr.sqlstudio.bean.DatabaseConnectionItem;
import com.likefr.sqlstudio.common.DatabaseConnectionManager;
import com.likefr.sqlstudio.controller.TerminalActivity;
import com.likefr.sqlstudio.controller.X5WebViewActivity;
import com.likefr.sqlstudio.inteface.OnConnectResultListener;
import com.likefr.sqlstudio.inteface.OnItemClickListener;
import com.likefr.sqlstudio.sqlModel.PostgreSqlConnection;
import com.likefr.sqlstudio.utils.DBConfigManager;
import com.likefr.sqlstudio.utils.WebTools;
import com.likefr.sqlstudio.widget.SlideRecyclerView;
import org.postgresql.util.PSQLException;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class MainActivity extends AppCompatActivity {
    private boolean isNightMode = false;
    private SlideRecyclerView mRvOrder;

    // 在 MainActivity 类中添加以下成员变量
    private boolean isBackPressedOnce = false;
    private Context mContext;
    private Handler backPressHandler = new Handler();
    public static boolean isLaunch = false;
    private ProgressDialog progressDialog;
    private DBConfigManager dbConfigManager;
    private List<DatabaseConnectionItem> list = new ArrayList<>();
    private RedEnvelopeAdapter mAdapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        loadAppropriateTheme(); // 初始化时加载合适的主题
        setContentView(R.layout.activity_main);

        mRvOrder = findViewById(R.id.recyclerView);
        mRvOrder.setVerticalScrollBarEnabled(false);
        mRvOrder.setHorizontalScrollBarEnabled(false);
        // 初始化 DBConfigManager
        dbConfigManager = new DBConfigManager(this);
        // 加载历史连接（如果存在）
        List<JSONObject> historyList = dbConfigManager.getHistoryConnectionList();
        if (historyList != null && !historyList.isEmpty()) {
            for (JSONObject obj : historyList) {
                list.add(new DatabaseConnectionItem(
                        obj.getString("ip"),
                        obj.getString("port"),
                        obj.getString("database"),
                        obj.getString("user"),
                        obj.getString("password")
                ));
            }
        }
        // 创建适配器
        mAdapter = new RedEnvelopeAdapter(this, list);
        mRvOrder.setLayoutManager(new LinearLayoutManager(this));
        mRvOrder.setAdapter(mAdapter);
        int verticalSpacing = getResources().getDimensionPixelSize(R.dimen.item_vertical_spacing); // 如 16dp
        int horizontalSpacing = getResources().getDimensionPixelSize(R.dimen.item_horizontal_spacing); // 如 10dp

        mRvOrder.addItemDecoration(new SpaceItemDecoration(verticalSpacing, horizontalSpacing));
        mAdapter.setOnItemClickListener(new OnItemClickListener() {
            @Override
            public void onItemClick(int position, DatabaseConnectionItem databaseConnectionItem) {
                mContext = MainActivity.this;

                // 先检查是否已有连接
                String connectionId = databaseConnectionItem.getConnectionId(); // 假设你有 getConnectionId()
                boolean b = DatabaseConnectionManager.getInstance().containsConnection(connectionId);

                if (b) {
                    Toast.makeText(MainActivity.this, "正在恢复连接..", Toast.LENGTH_LONG).show();
                    // ✅ 存在连接，直接跳转 TerminalActivity
                    Intent intent = new Intent(mContext, TerminalActivity.class);
                    intent.putExtra("connectionId", connectionId);
                    startActivity(intent);
                    return;
                }

                // ❌ 不存在连接，执行连接流程
                // 显示加载动画
                progressDialog = new ProgressDialog(mContext);
                progressDialog.setMessage("正在连接数据库...");
                progressDialog.setCancelable(false); // 不允许点击外部关闭
                progressDialog.show();

                PostgreSqlConnection postgreSqlConnection = new PostgreSqlConnection(databaseConnectionItem);
                postgreSqlConnection.connect(new OnConnectResultListener() {
                    @Override
                    public void onSuccess(DatabaseConnectionItem databaseConnectionItem2) {
                        if (progressDialog.isShowing()) progressDialog.dismiss();
                        DatabaseConnectionManager.getInstance().addConnection(postgreSqlConnection);
                        Toast.makeText(MainActivity.this, "连接成功", Toast.LENGTH_SHORT).show();

                        Intent intent = new Intent(mContext, TerminalActivity.class);
                        intent.putExtra("connectionId", postgreSqlConnection.getConnectionId());
                        startActivity(intent);
                    }

                    @Override
                    public void onError(Exception e) {
                        if (progressDialog.isShowing()) progressDialog.dismiss();
                        PSQLException psqlException = (PSQLException) e;
                        if (Objects.equals(psqlException.getSQLState(), "08004")) {
                            Toast.makeText(MainActivity.this, "用户名错误", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        Toast.makeText(MainActivity.this, psqlException.getLocalizedMessage(), Toast.LENGTH_LONG).show();
                    }
                });
            }
            @Override
            public void onItemLongClick(int position) {
                Toast.makeText(MainActivity.this, "长按了第 " + position + " 项", Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onTopClick(int position) {
                Toast.makeText(MainActivity.this, "置顶第 " + position + " 项", Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onEditClick(int position) {
                DatabaseConnectionItem item = list.get(position);
                boolean isConnected = DatabaseConnectionManager.getInstance().containsConnection(item.getConnectionId());
                if (isConnected) {
                    WebTools.showToast("当前连接正在使用中，请先断开连接");
                    return;
                }
                View dialogView = getLayoutInflater().inflate(R.layout.dialog_connect, null);

                EditText etIp = dialogView.findViewById(R.id.etIp);
                EditText etPort = dialogView.findViewById(R.id.etPort);
                EditText etDatabase = dialogView.findViewById(R.id.etDatabase);
                EditText etUser = dialogView.findViewById(R.id.etUser);
                EditText etPassword = dialogView.findViewById(R.id.etPassword);

                Button btnTestConnection = dialogView.findViewById(R.id.btnTestConnection);
                Button btnCancel = dialogView.findViewById(R.id.cacel);
                Button btnSave = dialogView.findViewById(R.id.save);

                // 隐藏“测试连接”按钮
//                btnTestConnection.setVisibility(View.GONE);

                // 设置输入框内容
                etIp.setText(item.getIp());
                etPort.setText(item.getPort());
                etDatabase.setText(item.getDatabase());
                etUser.setText(item.getUser());
                etPassword.setText(item.getPassword());

                AlertDialog dialog = new AlertDialog.Builder(MainActivity.this)
                        .setTitle("编辑数据库连接")
                        .setView(dialogView)
                        .create();

                // 设置按钮点击事件
                btnTestConnection.setOnClickListener(v -> {
                    String ip = etIp.getText().toString();
                    String port = etPort.getText().toString();
                    String database = etDatabase.getText().toString();
                    String user = etUser.getText().toString();
                    String password = etPassword.getText().toString();

                    // 临时设置 PostgreSql 的配置用于测试连接
                    DatabaseConnectionItem databaseConnectionItem = new DatabaseConnectionItem(ip, port, database, user, password);

                    // 调用测试连接方法
                    PostgreSqlConnection postgreSqlConnection = new PostgreSqlConnection(databaseConnectionItem);
                    postgreSqlConnection.testConnection(new OnConnectResultListener() {
                        @Override
                        public void onSuccess(DatabaseConnectionItem databaseConnectionItem1) {
                            Toast.makeText(MainActivity.this, "连接测试成功！", Toast.LENGTH_SHORT).show();
                        }

                        @Override
                        public void onError(Exception e) {
                            Toast.makeText(MainActivity.this, "连接测试失败: " + e.getMessage(), Toast.LENGTH_LONG).show();
                        }
                    });
                });



                // 设置取消按钮点击事件
                btnCancel.setOnClickListener(v -> dialog.dismiss());

                // 设置保存按钮点击事件
                btnSave.setOnClickListener(v -> {
                    String newIp = etIp.getText().toString();
                    String newPort = etPort.getText().toString();
                    String newDatabase = etDatabase.getText().toString();
                    String newUser = etUser.getText().toString();
                    String newPassword = etPassword.getText().toString();

                    // 更新数据
                    item.setIp(newIp);
                    item.setPort(newPort);
                    item.setDatabase(newDatabase);
                    item.setUser(newUser);
                    item.setPassword(newPassword);

                    mAdapter.notifyItemChanged(position);

                    // 构造新的 JSONObject 并保存
                    JSONObject updatedConfig = new JSONObject();
                    updatedConfig.put("ip", newIp);
                    updatedConfig.put("port", newPort);
                    updatedConfig.put("database", newDatabase);
                    updatedConfig.put("user", newUser);
                    updatedConfig.put("password", newPassword);

                    // 调用封装好的更新方法
                    dbConfigManager.updateHistoryConnection(position, updatedConfig);

                    dialog.dismiss();
                });

                dialog.show();
            }


            @Override
            public void onDeleteClick(int position) {
                // 弹出确认对话框
                new androidx.appcompat.app.AlertDialog.Builder(MainActivity.this)
                        .setTitle("提示")
                        .setMessage("确定要删除这项吗？")
                        .setPositiveButton("确定", (dialog, which) -> {
//                            判断当前连接状态
                            DatabaseConnectionItem databaseConnectionItem = list.get(position);
                            boolean isConnected = DatabaseConnectionManager.getInstance().containsConnection(databaseConnectionItem.getConnectionId());
                            if (isConnected) {
                                WebTools.showToast("当前连接正在使用中，请先断开连接");
                                return;
                            }
                            // 用户点击“确定”，执行删除
                            list.remove(position);
                            mAdapter.notifyItemRemoved(position);
                            dbConfigManager.deleteByIndexItem(position);
                            mAdapter.notifyItemRangeChanged(position, mAdapter.getItemCount());
                        })
                        .setNegativeButton("取消", null)
                        .show();
            }
        });


// 创建并绑定 ItemTouchHelper
        ItemTouchHelper.Callback callback = new DragAndSwipeCallback(mAdapter);
        ItemTouchHelper itemTouchHelper = new ItemTouchHelper(callback);
        itemTouchHelper.attachToRecyclerView(mRvOrder);

    }


    public void init() {
        mContext = MainActivity.this;
//        X5WebViewActivity.loadUrl(this, "file:///android_asset/index.html", "SQL Studio");
        X5WebViewActivity.loadUrl(this, "http://192.168.31.120:8080", "SQL Studio");

//        String authority = getPackageName() + ".zipresourceprovider";
//        String url = "content://" + authority + "/index.html";
//        X5WebViewActivity.loadUrl(this, url, "SQL Studio");
    }

    /**
     * 切换主题：白天模式 <-> 夜间模式
     */
    public void toggleTheme() {
        isNightMode = !isNightMode;
        AppCompatDelegate.setDefaultNightMode(
                isNightMode ? AppCompatDelegate.MODE_NIGHT_YES : AppCompatDelegate.MODE_NIGHT_NO
        );
        recreate(); // 重新创建 Activity 以应用新主题
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.main_menu, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        int id = item.getItemId();
        if (id == R.id.action_connect) {
            showAddConnectionDialog(); // 打开新增连接对话框
            return true;
        } else if (id == R.id.action_toggle_theme) {
            toggleTheme();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void showAddConnectionDialog() {
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_connect, null);

        EditText etIp = dialogView.findViewById(R.id.etIp);
        EditText etPort = dialogView.findViewById(R.id.etPort);
        EditText etDatabase = dialogView.findViewById(R.id.etDatabase);
        EditText etUser = dialogView.findViewById(R.id.etUser);
        EditText etPassword = dialogView.findViewById(R.id.etPassword);

        Button btnTestConnection = dialogView.findViewById(R.id.btnTestConnection);
        Button btnCancel = dialogView.findViewById(R.id.cacel);
        Button btnSave = dialogView.findViewById(R.id.save);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("新建数据库连接")
                .setView(dialogView)
                .create(); // 使用 create() 而不是 show()，以便手动控制显示

        // 设置按钮点击事件
        btnTestConnection.setOnClickListener(v -> {
            String ip = etIp.getText().toString();
            String port = etPort.getText().toString();
            String database = etDatabase.getText().toString();
            String user = etUser.getText().toString();
            String password = etPassword.getText().toString();

            // 临时设置 PostgreSql 的配置用于测试连接
            DatabaseConnectionItem databaseConnectionItem = new DatabaseConnectionItem(ip, port, database, user, password);

            // 调用测试连接方法
            PostgreSqlConnection postgreSqlConnection = new PostgreSqlConnection(databaseConnectionItem);
            postgreSqlConnection.testConnection(new OnConnectResultListener() {
                @Override
                public void onSuccess(DatabaseConnectionItem databaseConnectionItem1) {
                    Toast.makeText(MainActivity.this, "连接测试成功！", Toast.LENGTH_SHORT).show();
                }

                @Override
                public void onError(Exception e) {
                    Toast.makeText(MainActivity.this, "连接测试失败: " + e.getMessage(), Toast.LENGTH_LONG).show();
                }
            });
        });

        btnCancel.setOnClickListener(v -> dialog.dismiss());

        btnSave.setOnClickListener(v -> {
            String ip = etIp.getText().toString();
            String port = etPort.getText().toString();
            String database = etDatabase.getText().toString();
            String user = etUser.getText().toString();
            String password = etPassword.getText().toString();

            // 创建新的连接对象
            DatabaseConnectionItem newItem = new DatabaseConnectionItem(ip, port, database, user, password);
            list.add(newItem);
            mAdapter.notifyItemInserted(list.size() - 1);

            // 构造 JSONObject 并保存到 DBConfigManager
            JSONObject config = new JSONObject();
            config.put("ip", ip);
            config.put("port", port);
            config.put("database", database);
            config.put("user", user);
            config.put("password", password);

            dbConfigManager.addHistoryConnection(config);
            dialog.dismiss();
        });

        dialog.show();
    }


    /**
     * 加载合适的主题（根据当前系统设置）
     */
    private void loadAppropriateTheme() {
        int currentNightMode = getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        switch (currentNightMode) {
            case Configuration.UI_MODE_NIGHT_YES:
                isNightMode = true;
                break;
            case Configuration.UI_MODE_NIGHT_NO:
            case Configuration.UI_MODE_NIGHT_UNDEFINED:
                isNightMode = false;
                break;
        }
        AppCompatDelegate.setDefaultNightMode(
                isNightMode ? AppCompatDelegate.MODE_NIGHT_YES : AppCompatDelegate.MODE_NIGHT_NO
        );
    }

    public static void start(Context context) {
        context.startActivity(new Intent(context, MainActivity.class));
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        isLaunch = false;
    }
    @Override
    protected void onResume() {
        super.onResume();
        mAdapter.notifyDataSetChanged(); // ✅ 刷新整个列表，确保绿色点状态更新
    }


    // 修改 onKeyDown 方法
    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            if (!isBackPressedOnce) {
                isBackPressedOnce = true;
                Toast exitToast = WebTools.showToast("再按一次退出应用");

                backPressHandler.postDelayed(() -> {
                    isBackPressedOnce = false;
                    if (exitToast != null) {
                        exitToast.cancel();
                    }
                }, 2000); // 2秒内需要再次按下返回键

                return true;
            } else {
                backPressHandler.removeCallbacksAndMessages(null);
                finish();
                System.exit(0); // 完全退出应用
                return true;
            }
        }
        return super.onKeyDown(keyCode, event);
    }
}
