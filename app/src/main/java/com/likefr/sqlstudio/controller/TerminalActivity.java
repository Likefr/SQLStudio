package com.likefr.sqlstudio.controller;

import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.AbsoluteSizeSpan;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.view.KeyEvent;
import android.widget.EditText;
import android.widget.ScrollView;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import com.likefr.sqlstudio.R;
import com.likefr.sqlstudio.bean.DatabaseConnectionItem;
import com.likefr.sqlstudio.common.DatabaseConnectionManager;
import com.likefr.sqlstudio.inteface.OnQueryResultListener;
import com.likefr.sqlstudio.sqlModel.PostgreSqlConnection;
import com.likefr.sqlstudio.widget.SelectableTextView;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

public class TerminalActivity extends AppCompatActivity {

    private EditText inputEditText;
    private SelectableTextView outputTextView;
    private ScrollView scrollView;
    private String connectionId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_terminal);

        inputEditText = findViewById(R.id.inputEditText);
        outputTextView = findViewById(R.id.outputTextView);
        scrollView = findViewById(R.id.outputScrollView);

        // 获取连接 ID
        connectionId = getIntent().getStringExtra("connectionId");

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

    private void showWelcomeMessage() {
        // 获取连接信息
        PostgreSqlConnection conn = DatabaseConnectionManager.getInstance().getConnection(connectionId);
        if (conn == null) return;
        DatabaseConnectionItem databaseConnection = conn.getDatabaseConnection();

        // 构建欢迎信息
        String welcome = String.format(
                "SQL Studio v1.0.0 (Android)\n" +
                        "Running in standalone mode\n" +
                        "-------------------------------------\n" +
                        "Database Type: PostgreSQL\n" +
                        "Host: %s:%s\n" +
                        "User: %s\n" +
                        "Current Database: %s\n" +
                        "Application Name: SQL Studio\n" +
                        "Client Encoding: UTF8\n\n\n" +
                        "Search Path: public, pg_catalog\n" +
                        "SSL Mode: Prefer\n" +
                        "Connection Time: %s\n" +
                        "-------------------------------------\n\n\n" +
                        "Type 'help' for usage.\n",
                databaseConnection.getIp(), databaseConnection.getPort(), databaseConnection.getUser(), databaseConnection.getDatabase(),
                LocalDateTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"))
        );

        // 创建 SpannableStringBuilder 对象
        SpannableStringBuilder ssb = new SpannableStringBuilder();

        // 添加欢迎信息并设置样式（白色，标准字体）
        ssb.append(welcome);
        ssb.setSpan(new ForegroundColorSpan(Color.WHITE), 0, ssb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        ssb.setSpan(new StyleSpan(Typeface.MONOSPACE.getStyle()), 0, ssb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        ssb.setSpan(new AbsoluteSizeSpan(11, true), 0, ssb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE); // 设置字体大小为 15sp

        // 设置 TextView 的文本
        outputTextView.setText(ssb);
    }

    private void addOutputLine(String text, String type) {
        SpannableStringBuilder ssb = new SpannableStringBuilder(text + "\n");
        switch (type) {
            case "sql":
                ssb.setSpan(new ForegroundColorSpan(Color.parseColor("#00ff88")), 0, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                break;
            case "result":
                ssb.setSpan(new ForegroundColorSpan(Color.parseColor("#cccccc")), 0, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                break;
            case "error":
                ssb.setSpan(new ForegroundColorSpan(Color.parseColor("#ff6666")), 0, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                break;
        }
        ssb.setSpan(new StyleSpan(Typeface.MONOSPACE.getStyle()), 0, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);

        // 在现有文本后追加新内容
        SpannableStringBuilder currentText = new SpannableStringBuilder(outputTextView.getText());
        currentText.append(ssb);
        outputTextView.setText(currentText);
        scrollToBottom();
    }

    private void executeSQL(String sql) {
        addOutputLine("> " + sql, "sql");

        PostgreSqlConnection conn = DatabaseConnectionManager.getInstance().getConnection(connectionId);
        if (conn == null) {
            addOutputLine("错误：连接不存在", "error");
            return;
        }

        conn.testQuery(new OnQueryResultListener() {
            @Override
            public void onResult(List data) {
                if (data != null && !data.isEmpty()) {
                    showResultTable(data);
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

    private void showResultTable(List<?> data) {
        if (data == null || data.isEmpty()) return;

        // 假设 data 是 List<Map<String, Object>>
        Map<String, Object> firstRow = (Map<String, Object>) data.get(0);

        // 表头
        StringBuilder sb = new StringBuilder();
        for (String key : firstRow.keySet()) {
            sb.append(String.format("%-20s", key));
        }
        sb.append("\n");

        // 数据
        for (Object row : data) {
            for (Object val : ((Map) row).values()) {
                sb.append(String.format("%-20s", val == null ? "NULL" : val.toString()));
            }
            sb.append("\n");
        }

        addOutputLine(sb.toString(), "result");
    }

    private void scrollToBottom() {
        scrollView.post(() -> scrollView.fullScroll(ScrollView.FOCUS_DOWN));
    }
@Override
public void onBackPressed() {
    new androidx.appcompat.app.AlertDialog.Builder(this)
        .setTitle("提示")
        .setMessage("是否保持数据库连接？")
        .setPositiveButton("保持连接", (dialog, which) -> finish())
        .setNegativeButton("断开连接", (dialog, which) -> {
            DatabaseConnectionManager.getInstance().removeConnection(connectionId);
            finish();
        })
        .setOnCancelListener(dialog -> {
            // ❌ 点击外部时不要 finish()
            // 可选：提示用户必须选择
        })
        .setCancelable(false) // 🔐 禁止点击外部取消对话框
        .show();
}

}
