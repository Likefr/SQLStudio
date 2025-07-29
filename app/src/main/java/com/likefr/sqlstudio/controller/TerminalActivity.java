package com.likefr.sqlstudio.controller;

import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.AbsoluteSizeSpan;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import com.likefr.sqlstudio.R;
import com.likefr.sqlstudio.bean.DatabaseConnectionItem;
import com.likefr.sqlstudio.common.DatabaseConnectionManager;
import com.likefr.sqlstudio.inteface.OnQueryResultListener;
import com.likefr.sqlstudio.sqlModel.PostgreSqlConnection;
import com.likefr.sqlstudio.widget.CollapsibleTableContainer;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

public class TerminalActivity extends AppCompatActivity {

    private EditText inputEditText;
    private ScrollView scrollView;
    private String connectionId;
    // 保存SQL命令视图的引用
    private View lastSqlCommandView;
    private LinearLayout containerLayout; // 用于容纳动态插入的视图

    // 保存当前展开的表格容器列表
    private List<CollapsibleTableContainer> collapsibleTables = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_terminal);

        inputEditText = findViewById(R.id.inputEditText);
        scrollView = findViewById(R.id.outputScrollView);

        // 获取连接 ID
        connectionId = getIntent().getStringExtra("connectionId");

        // 初始化 containerLayout（现在直接引用 outputLayout）
        containerLayout = findViewById(R.id.outputLayout);

        // 显示欢迎信息
        showWelcomeMessage();

        // 设置输入监听
        inputEditText.setOnKeyListener((v, keyCode, event) -> {
            if (event.getAction() == KeyEvent.ACTION_DOWN && keyCode == KeyEvent.KEYCODE_ENTER) {
                if (event.isShiftPressed()) {
                    // Shift + Enter：换行
                    inputEditText.append("\n");
                } else {
                    // Enter：执行 SQL
                    String sql = inputEditText.getText().toString().trim();
                    if (!sql.isEmpty()) {
                        executeSQL(sql);
                        inputEditText.setText("");
                    }
                }
                return true;
            }
            return false;
        });
    }

    private void executeSQL(String sql) {
        // 在执行新SQL之前，折叠所有现有的表格
        collapseAllTables();

        // 添加SQL命令并保存视图引用
        lastSqlCommandView = addOutputLine("> " + sql, "sql");

        PostgreSqlConnection conn = DatabaseConnectionManager.getInstance().getConnection(connectionId);
        if (conn == null) {
            addOutputLine("错误：连接不存在", "error");
            return;
        }

        conn.executeSQL(new OnQueryResultListener() {
            @Override
            public void onResult(List data) {
                if (data != null && !data.isEmpty()) {
                    // 构建表格并添加到布局
                    addTableResult(data);
                } else {
                    addOutputLine("Query OK, no rows affected.", "result");
                }
            }

            @Override
            public void onError(Exception exception) {
                addOutputLine("错误: " + exception.getMessage(), "error");
            }
        }, sql);
    }

    private void addTableResult(List<?> data) {
        // 创建可折叠的表格容器
        CollapsibleTableContainer tableContainer = new CollapsibleTableContainer(this, data, this);

        // 设置容器参数
        LinearLayout.LayoutParams containerParams = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        );
        tableContainer.setLayoutParams(containerParams);

        containerLayout.addView(tableContainer);

        // 将新的表格容器添加到列表中
        collapsibleTables.add(tableContainer);

        // 滚动到对应的SQL命令位置
        if (lastSqlCommandView != null) {
            scrollToView(lastSqlCommandView);
        }
    }

    // 折叠所有表格
    private void collapseAllTables() {
        for (CollapsibleTableContainer table : collapsibleTables) {
            if (table.isExpanded()) {
                table.setExpanded(false);
            }
        }
    }

    // 移除已销毁的表格引用（防止内存泄漏）
    private void removeDestroyedTables() {
        Iterator<CollapsibleTableContainer> iterator = collapsibleTables.iterator();
        while (iterator.hasNext()) {
            CollapsibleTableContainer table = iterator.next();
            if (table.getParent() == null) {
                iterator.remove();
            }
        }
    }

    // 辅助方法：dp转px
    public int dpToPx(int dp) {
        return (int) TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                dp,
                getResources().getDisplayMetrics()
        );
    }

    private View addOutputLine(String text, String type) {
        SpannableStringBuilder ssb = new SpannableStringBuilder(text + "\n");

        switch (type) {
            case "sql":
                ssb.setSpan(new ForegroundColorSpan(Color.parseColor("#00ff88")), 0, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                break;
            case "result":
                // 检查是否是表头（第一行绿色）
                String[] lines = text.split("\n");
                if (lines.length > 0) {
                    // 表头设置为绿色
                    int headerEnd = lines[0].length();
                    if (headerEnd <= text.length()) {
                        ssb.setSpan(new ForegroundColorSpan(Color.parseColor("#00ff88")), 0, headerEnd, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    }
                    // 其余部分保持默认颜色
                    if (headerEnd + 1 < text.length()) {
                        ssb.setSpan(new ForegroundColorSpan(Color.parseColor("#cccccc")), headerEnd + 1, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    }
                } else {
                    ssb.setSpan(new ForegroundColorSpan(Color.parseColor("#cccccc")), 0, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                }
                break;
            case "error":
                ssb.setSpan(new ForegroundColorSpan(Color.parseColor("#ff6666")), 0, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                break;
            default:
                ssb.setSpan(new ForegroundColorSpan(Color.parseColor("#cccccc")), 0, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                break;
        }

        ssb.setSpan(new StyleSpan(Typeface.MONOSPACE.getStyle()), 0, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
//       文字大小
        ssb.setSpan(new AbsoluteSizeSpan(12, true), 0, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE); // 11sp

        // 为文本输出创建独立的横向滚动容器
        HorizontalScrollView textScrollView = new HorizontalScrollView(this);

        TextView textView = new TextView(this);
        textView.setText(ssb);

        // 设置宽度为屏幕宽度的两倍，以便支持水平滚动
        DisplayMetrics displayMetrics = getResources().getDisplayMetrics();
        int screenWidth = displayMetrics.widthPixels;
        ViewGroup.LayoutParams textViewParams = new ViewGroup.LayoutParams(screenWidth * 2, ViewGroup.LayoutParams.WRAP_CONTENT);
        textView.setLayoutParams(textViewParams);

        textScrollView.addView(textView);

        // 设置横向滚动视图的参数
        LinearLayout.LayoutParams scrollParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        textScrollView.setLayoutParams(scrollParams);

        containerLayout.addView(textScrollView);

        // 根据类型决定滚动行为
        if ("sql".equals(type)) {
            // 如果是SQL命令，滚动到SQL命令位置
            scrollToView(textScrollView);
        } else {
            // 如果是结果或错误信息，滚动到底部
            scrollToBottom();
        }

        return textScrollView;
    }

    // 获取视图在ScrollView中的Y位置（调整为视图顶部位置）
    private int getViewYPosition(View view) {
        int position = 0;
        ViewGroup parent = (ViewGroup) view.getParent();
        while (parent != null && parent != containerLayout) {
            position += view.getTop();
            view = parent;
            parent = (ViewGroup) view.getParent();
        }
        if (parent != null) {
            position += view.getTop();
        }

        // 添加一些顶部边距，避免视图紧贴顶部
        position = Math.max(0, position - 50);
        return position;
    }

    // 使用ValueAnimator实现自定义持续时间的平滑滚动
    private void smoothScrollToPositionWithCustomDuration(int targetY, int duration) {
        final int startY = scrollView.getScrollY();
        final int distance = targetY - startY;

        // 如果距离很近，直接滚动
        if (Math.abs(distance) < 5) {
            scrollView.scrollTo(0, targetY);
            return;
        }

        // 使用ValueAnimator实现平滑滚动
        android.animation.ValueAnimator animator = android.animation.ValueAnimator.ofInt(startY, targetY);
        animator.setDuration(duration);
        animator.setInterpolator(new android.view.animation.DecelerateInterpolator());
        animator.addUpdateListener(animation -> {
            int value = (int) animation.getAnimatedValue();
            scrollView.scrollTo(0, value);
        });
        animator.start();
    }

    // 滚动到指定视图
    private void scrollToView(View view) {
        scrollView.post(() -> {
            int scrollTo = getViewYPosition(view);
            // 使用600毫秒的持续时间
            smoothScrollToPositionWithCustomDuration(scrollTo, 600);
        });
    }

    // 滚动到底部
    private void scrollToBottom() {
        scrollView.post(() -> {
            int bottom = containerLayout.getHeight();
            // 使用1000毫秒的持续时间
            smoothScrollToPositionWithCustomDuration(bottom, 1000);
        });
    }

    private void showWelcomeMessage() {
        // 获取连接信息
        PostgreSqlConnection conn = DatabaseConnectionManager.getInstance().getConnection(connectionId);
        if (conn == null) return;
        DatabaseConnectionItem databaseConnection = conn.getDatabaseConnection();

        // 构建欢迎信息
        String welcome = String.format("SQL Studio v1.0.0 (Android)\n" + "Running in standalone mode\n" + "-------------------------------------\n" + "Database Type: PostgreSQL\n" + "Host: %s:%s\n" + "User: %s\n" + "Current Database: %s\n" + "Application Name: SQL Studio\n" + "Client Encoding: UTF8\n\n\n" + "Search Path: public, pg_catalog\n" + "SSL Mode: Prefer\n" + "Connection Time: %s\n" + "-------------------------------------\n\n\n" + "Type 'help' for usage.\n", databaseConnection.getIp(), databaseConnection.getPort(), databaseConnection.getUser(), databaseConnection.getDatabase(), LocalDateTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss")));

        // 为欢迎信息创建独立的横向滚动容器
        HorizontalScrollView welcomeScrollView = new HorizontalScrollView(this);

        TextView textView = new TextView(this);
        textView.setText(welcome);
        textView.setTextColor(Color.parseColor("#cccccc")); // 白色
        textView.setTypeface(Typeface.MONOSPACE);
        textView.setTextSize(15); // 设置字体大小

        // 设置宽度为屏幕宽度的两倍，以便支持水平滚动
        DisplayMetrics displayMetrics = getResources().getDisplayMetrics();
        int screenWidth = displayMetrics.widthPixels;
        ViewGroup.LayoutParams textParams = new ViewGroup.LayoutParams(screenWidth * 2, ViewGroup.LayoutParams.WRAP_CONTENT);
        textView.setLayoutParams(textParams);

        welcomeScrollView.addView(textView);

        // 设置横向滚动视图的参数
        LinearLayout.LayoutParams scrollParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        welcomeScrollView.setLayoutParams(scrollParams);

        containerLayout.addView(welcomeScrollView);
    }

    @Override
    public void onBackPressed() {
        new androidx.appcompat.app.AlertDialog.Builder(this).setTitle("提示").setMessage("是否保持数据库连接？").setPositiveButton("保持连接", (dialog, which) -> finish()).setNegativeButton("断开连接", (dialog, which) -> {
                    DatabaseConnectionManager.getInstance().removeConnection(connectionId);
                    finish();
                }).setOnCancelListener(dialog -> {
                    // ❌ 点击外部时不要 finish()
                    // 可选：提示用户必须选择
                }).setCancelable(false) // 🔐 禁止点击外部取消对话框
                .show();
    }
}
