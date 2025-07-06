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
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import com.likefr.sqlstudio.adapter.RedEnvelopeAdapter;
import com.likefr.sqlstudio.bean.DatabaseConnectionItem;
import com.likefr.sqlstudio.controller.X5WebViewActivity;
import com.likefr.sqlstudio.inteface.OnConnectResultListener;
import com.likefr.sqlstudio.inteface.OnItemClickListener;
import com.likefr.sqlstudio.sqlModel.PostgreSql;
import com.likefr.sqlstudio.widget.SlideRecyclerView;

import java.util.ArrayList;
import java.util.List;

public class MainActivity extends AppCompatActivity {
    private boolean isNightMode = false;
    private SlideRecyclerView mRvOrder;

    private Handler handler;
    private Context mContext;
    public static boolean isLaunch = false;
    private ProgressDialog progressDialog;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        loadAppropriateTheme(); // 初始化时加载合适的主题
        setContentView(R.layout.activity_main);

        mRvOrder = findViewById(R.id.recyclerView);
        mRvOrder.setVerticalScrollBarEnabled(false);
        mRvOrder.setHorizontalScrollBarEnabled(false);
        List<DatabaseConnectionItem> list = new ArrayList<DatabaseConnectionItem>();
        list.add(new DatabaseConnectionItem("likefr.com", "5433", "next_ecdis", "postgres", "POIASD520.x"));
        list.add(new DatabaseConnectionItem("192.168.31.113", "5433", "next_ecdis2", "postgres", "POIASD520.x"));
        list.add(new DatabaseConnectionItem("192.168.31.113", "5433", "next_ecdis2", "postgres", "POIASD520.x"));
        list.add(new DatabaseConnectionItem("192.168.31.113", "5433", "next_ecdis2", "postgres", "POIASD520.x"));
        list.add(new DatabaseConnectionItem("192.168.31.113", "5433", "next_ecdis2", "postgres", "POIASD520.x"));
        list.add(new DatabaseConnectionItem("192.168.31.113", "5433", "next_ecdis2", "postgres", "POIASD520.x"));
        list.add(new DatabaseConnectionItem("192.168.31.113", "5433", "next_ecdis2", "postgres", "POIASD520.x"));
        list.add(new DatabaseConnectionItem("192.168.31.113", "5433", "next_ecdis2", "postgres", "POIASD520.x"));
        list.add(new DatabaseConnectionItem("192.168.31.113", "5433", "next_ecdis2", "postgres", "POIASD520.x"));

        // 创建适配器
        RedEnvelopeAdapter mAdapter = new RedEnvelopeAdapter(this, list);
        mRvOrder.setLayoutManager(new LinearLayoutManager(this));
        mRvOrder.setAdapter(mAdapter);
        int verticalSpacing = getResources().getDimensionPixelSize(R.dimen.item_vertical_spacing); // 如 16dp
        int horizontalSpacing = getResources().getDimensionPixelSize(R.dimen.item_horizontal_spacing); // 如 10dp

        mRvOrder.addItemDecoration(new SpaceItemDecoration(verticalSpacing, horizontalSpacing));
        mAdapter.setOnItemClickListener(new OnItemClickListener() {
            @Override
            public void onItemClick(int position, DatabaseConnectionItem databaseConnectionItem) {
                mContext = MainActivity.this;
                // 显示加载动画
                progressDialog = new ProgressDialog(mContext);
                progressDialog.setMessage("正在连接数据库...");
                progressDialog.setCancelable(false); // 不允许点击外部关闭
                progressDialog.show();

                // 更新全局配置
                PostgreSql.ip = databaseConnectionItem.getIp();
                PostgreSql.port = databaseConnectionItem.getPort();
                PostgreSql.database = databaseConnectionItem.getDatabase();
                PostgreSql.user = databaseConnectionItem.getUser();
                PostgreSql.pw = databaseConnectionItem.getPassword();

                PostgreSql.connectDataBase(new OnConnectResultListener() {
                    @Override
                    public void onSuccess() {
                        if (progressDialog.isShowing()) progressDialog.dismiss();

                        Toast.makeText(MainActivity.this, "连接成功", Toast.LENGTH_SHORT).show();
                        String authority = getPackageName() + ".zipresourceprovider";
                        String url = "content://" + authority + "/index.html";
                        X5WebViewActivity.loadUrl(mContext, url, "SQL Studio");
                    }

                    @Override
                    public void onError(Exception e) {
                        if (progressDialog.isShowing()) progressDialog.dismiss();
                        Toast.makeText(MainActivity.this, "连接失败: " + e.getLocalizedMessage(), Toast.LENGTH_SHORT).show();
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
                Toast.makeText(MainActivity.this, "修改第 " + position + " 项", Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onDeleteClick(int position) {
                // 弹出确认对话框
                new androidx.appcompat.app.AlertDialog.Builder(MainActivity.this)
                        .setTitle("提示")
                        .setMessage("确定要删除这项吗？")
                        .setPositiveButton("确定", (dialog, which) -> {
                            // 用户点击“确定”，执行删除
                            list.remove(position);
                            mAdapter.notifyItemRemoved(position);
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
        if (id == R.id.action_toggle_theme) {
            toggleTheme();
            return true;
        }
        return super.onOptionsItemSelected(item);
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
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            finish();
            return true;//返回true不在往下运行
        }
        return super.onKeyDown(keyCode, event);
    }
}
