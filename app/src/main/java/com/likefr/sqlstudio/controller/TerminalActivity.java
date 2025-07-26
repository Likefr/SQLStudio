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
import com.likefr.sqlstudio.widget.ColumnResizeTouchListener;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class TerminalActivity extends AppCompatActivity {

    private EditText inputEditText;
    private ScrollView scrollView;
    private String connectionId;
    // 保存SQL命令视图的引用
    private View lastSqlCommandView;
       private LinearLayout containerLayout; // 用于容纳动态插入的视图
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
        // 添加SQL命令并保存视图引用
        lastSqlCommandView = addOutputLine("> " + sql, "sql");

        PostgreSqlConnection conn = DatabaseConnectionManager.getInstance().getConnection(connectionId);
        if (conn == null) {
            addOutputLine("错误：连接不存在", "error");
            return;
        }

        conn.testQuery(new OnQueryResultListener() {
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
        // 创建表格布局
        TableLayout tableLayout = new TableLayout(this);
        tableLayout.setStretchAllColumns(false); // 不自动拉伸列

        // 设置表格样式
        tableLayout.setBackgroundColor(Color.parseColor("#1e1e1e"));

        // 为表格创建独立的横向滚动容器
        HorizontalScrollView tableScrollView = new HorizontalScrollView(this);

        // 添加表头
        if (!data.isEmpty()) {
            Map<String, Object> firstRow = (Map<String, Object>) data.get(0);
            List<String> columnNames = new ArrayList<>(firstRow.keySet());

            // 创建表头行
            TableRow headerRow = new TableRow(this);
            headerRow.setBackgroundColor(Color.parseColor("#2e2e2e"));

            for (int i = 0; i < columnNames.size(); i++) {
                String columnName = columnNames.get(i);

                // 创建包含文本和调整手柄的容器
                LinearLayout headerContainer = new LinearLayout(this);
                headerContainer.setOrientation(LinearLayout.HORIZONTAL);
                headerContainer.setBackgroundColor(Color.parseColor("#2e2e2e"));

                TextView headerText = new TextView(this);
                headerText.setText(columnName);
                headerText.setTextColor(Color.parseColor("#00ff88")); // 绿色
                headerText.setTypeface(Typeface.MONOSPACE);
                headerText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
                headerText.setPadding(10, 10, 5, 10);
                // 让文本占据剩余空间
                headerText.setLayoutParams(new LinearLayout.LayoutParams(
                        0,
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        1.0f
                ));

                // 添加调整手柄指示器
                View resizeHandle = new View(this);
                resizeHandle.setBackgroundColor(Color.parseColor("#555555")); // 灰色分隔线
                LinearLayout.LayoutParams dividerParams = new LinearLayout.LayoutParams(
                        2, // 2像素宽
                        ViewGroup.LayoutParams.MATCH_PARENT
                );
                dividerParams.setMargins(2, 5, 2, 5); // 上下留白
                resizeHandle.setLayoutParams(dividerParams);

                headerContainer.addView(headerText);
                headerContainer.addView(resizeHandle);

                // 设置初始宽度
                TableRow.LayoutParams params = new TableRow.LayoutParams(
                        dpToPx(120), // 初始宽度120dp
                        ViewGroup.LayoutParams.WRAP_CONTENT
                );
                headerContainer.setLayoutParams(params);

                // 添加拖拽监听器到表头容器，传入 tableScrollView
                headerContainer.setOnTouchListener(new ColumnResizeTouchListener(i, tableLayout, tableScrollView, resizeHandle));

                headerRow.addView(headerContainer);
            }
            tableLayout.addView(headerRow);

            // 添加数据行
            for (Object rowDataObj : data) {
                Map<String, Object> rowData = (Map<String, Object>) rowDataObj;
                TableRow dataRow = new TableRow(this);

                // 交替行颜色
                if (tableLayout.getChildCount() % 2 == 0) {
                    dataRow.setBackgroundColor(Color.parseColor("#252525"));
                } else {
                    dataRow.setBackgroundColor(Color.parseColor("#1e1e1e"));
                }

                for (int i = 0; i < columnNames.size(); i++) {
                    String columnName = columnNames.get(i);
                    TextView dataText = new TextView(this);
                    Object value = rowData.get(columnName);
                    String displayValue = value == null ? "NULL" : value.toString();
                    dataText.setText(displayValue);
                    dataText.setTextColor(Color.parseColor("#cccccc")); // 灰色
                    dataText.setTypeface(Typeface.MONOSPACE);
                    dataText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
                    dataText.setPadding(10, 10, 10, 10);

                    // 设置与表头相同的初始宽度
                    TableRow.LayoutParams params = new TableRow.LayoutParams(
                            dpToPx(120), // 与表头相同的初始宽度
                            ViewGroup.LayoutParams.WRAP_CONTENT
                    );
                    dataText.setLayoutParams(params);

                    dataRow.addView(dataText);
                }
                tableLayout.addView(dataRow);
            }
        }

        // 设置表格宽度为较大值，以便支持水平滚动
        DisplayMetrics displayMetrics = getResources().getDisplayMetrics();
        int screenWidth = displayMetrics.widthPixels;
        TableLayout.LayoutParams tableLayoutParams = new TableLayout.LayoutParams(
                screenWidth * 3, // 更宽一些以支持更多列
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        tableLayout.setLayoutParams(tableLayoutParams);

        tableScrollView.addView(tableLayout);

        // 设置横向滚动视图的参数
        LinearLayout.LayoutParams scrollParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        tableScrollView.setLayoutParams(scrollParams);

        containerLayout.addView(tableScrollView);

        // 滚动到对应的SQL命令位置
        if (lastSqlCommandView != null) {
            scrollToView(lastSqlCommandView);
        }
    }




    // 辅助方法：dp转px
    private int dpToPx(int dp) {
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
        ssb.setSpan(new AbsoluteSizeSpan(11, true), 0, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE); // 11sp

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
        textView.setTextSize(16); // 设置字体大小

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
