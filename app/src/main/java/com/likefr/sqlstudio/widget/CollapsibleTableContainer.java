// 更新 CollapsibleTableContainer.java
package com.likefr.sqlstudio.widget;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;
import com.likefr.sqlstudio.controller.TerminalActivity;
import com.likefr.sqlstudio.widget.ColumnResizeTouchListener;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class CollapsibleTableContainer extends LinearLayout {
    private boolean isExpanded = true;
    private LinearLayout contentLayout;
    private TableLayout tableLayout;
    private TextView headerTextView;
    private Button toggleButton; // 保存按钮引用
    private TerminalActivity activity; // 保存Activity引用用于dpToPx转换

    public CollapsibleTableContainer(Context context, List<?> data, TerminalActivity activity) {
        super(context);
        this.activity = activity;
        setOrientation(LinearLayout.VERTICAL);
        setBackgroundColor(Color.parseColor("#1e1e1e"));
        setLayoutParams(new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ));

        // 创建表头区域（可点击展开/折叠）
        createHeader(data);

        // 创建内容区域
        createContent(data);
    }

    private void createHeader(List<?> data) {
        LinearLayout headerLayout = new LinearLayout(getContext());
        headerLayout.setOrientation(LinearLayout.HORIZONTAL);
        headerLayout.setBackgroundColor(Color.parseColor("#2e2e2e"));
        headerLayout.setPadding(10, 10, 10, 10);
        headerLayout.setLayoutParams(new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ));

        // 表头文本
        headerTextView = new TextView(getContext());
        headerTextView.setText("查询结果 (" + (data.size() > 0 ? data.size() - 1 : 0) + " 行)");
        headerTextView.setTextColor(Color.parseColor("#00ff88"));
        headerTextView.setTypeface(Typeface.MONOSPACE);
        headerTextView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        headerTextView.setPadding(50,0,0,0);
        headerTextView.setLayoutParams(new LinearLayout.LayoutParams(
            0,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            1.0f
        ));

        // 展开/折叠按钮（放在右边）
        toggleButton = new Button(getContext()); // 保存引用
        toggleButton.setText("▼");
        toggleButton.setTextColor(Color.parseColor("#00ff88"));
        toggleButton.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        toggleButton.setBackgroundColor(Color.TRANSPARENT);
        toggleButton.setPadding(0, 0, 0, 0); // 左边距增加一些空间
        toggleButton.setOnClickListener(v -> toggleExpansion());
        toggleButton.setLayoutParams(new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ));

        headerLayout.addView(headerTextView);
        headerLayout.addView(toggleButton);

        addView(headerLayout);
    }

    private void createContent(List<?> data) {
        contentLayout = new LinearLayout(getContext());
        contentLayout.setOrientation(LinearLayout.VERTICAL);
        contentLayout.setLayoutParams(new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ));

        // 创建表格
        createTable(data);

        addView(contentLayout);
    }

    private void createTable(List<?> data) {
        // 为表格创建横向滚动容器
        HorizontalScrollView tableScrollView = new HorizontalScrollView(getContext());
        tableScrollView.setLayoutParams(new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ));

        tableLayout = new TableLayout(getContext());
        tableLayout.setStretchAllColumns(false);
        tableLayout.setBackgroundColor(Color.parseColor("#1e1e1e"));

        if (!data.isEmpty()) {
            Map<String, Object> firstRow = (Map<String, Object>) data.get(0);
            List<String> columnNames = new ArrayList<>(firstRow.keySet());

            // 创建表头行
            TableRow headerRow = new TableRow(getContext());
            headerRow.setBackgroundColor(Color.parseColor("#2e2e2e"));
            headerRow.setLayoutParams(new TableRow.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ));

            for (int i = 0; i < columnNames.size(); i++) {
                String columnName = columnNames.get(i);

                // 创建包含文本和调整手柄的容器
                LinearLayout headerContainer = new LinearLayout(getContext());
                headerContainer.setOrientation(LinearLayout.HORIZONTAL);
                headerContainer.setBackgroundColor(Color.parseColor("#2e2e2e"));

                TextView headerText = new TextView(getContext());
                headerText.setText(columnName);
                headerText.setTextColor(Color.parseColor("#00ff88")); // 绿色
                headerText.setTypeface(Typeface.MONOSPACE);
                headerText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
                headerText.setPadding(10, 10, 5, 10);
                headerText.setLayoutParams(new LinearLayout.LayoutParams(
                    0,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    1.0f
                ));

                // 添加调整手柄指示器
                View resizeHandle = new View(getContext());
                resizeHandle.setBackgroundColor(Color.parseColor("#555555"));
                LinearLayout.LayoutParams dividerParams = new LinearLayout.LayoutParams(
                    2,
                    ViewGroup.LayoutParams.MATCH_PARENT
                );
                dividerParams.setMargins(2, 5, 2, 5);
                resizeHandle.setLayoutParams(dividerParams);

                headerContainer.addView(headerText);
                headerContainer.addView(resizeHandle);

                TableRow.LayoutParams params = new TableRow.LayoutParams(
                    activity.dpToPx(120),
                    ViewGroup.LayoutParams.WRAP_CONTENT
                );
                headerContainer.setLayoutParams(params);

                // 添加拖拽监听器到表头容器，传入 tableScrollView
                headerContainer.setOnTouchListener(new ColumnResizeTouchListener(i, tableLayout, tableScrollView, resizeHandle));

                headerRow.addView(headerContainer);
            }
            tableLayout.addView(headerRow);

            // 添加数据行（保持原有字体大小）
            for (int rowIndex = 0; rowIndex < data.size(); rowIndex++) {
                Map<String, Object> rowData = (Map<String, Object>) data.get(rowIndex);
                TableRow dataRow = new TableRow(getContext());
                dataRow.setLayoutParams(new TableRow.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ));

                // 交替行颜色
                if (rowIndex % 2 == 0) {
                    dataRow.setBackgroundColor(Color.parseColor("#252525"));
                } else {
                    dataRow.setBackgroundColor(Color.parseColor("#1e1e1e"));
                }

                for (String columnName : columnNames) {
                    TextView dataText = new TextView(getContext());
                    Object value = rowData.get(columnName);
                    String displayValue = value == null ? "NULL" : value.toString();
                    dataText.setText(displayValue);
                    dataText.setTextColor(Color.parseColor("#cccccc"));
                    dataText.setTypeface(Typeface.MONOSPACE);
                    dataText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
                    dataText.setPadding(10, 10, 10, 10);

                    TableRow.LayoutParams params = new TableRow.LayoutParams(
                        activity.dpToPx(120),
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    );
                    dataText.setLayoutParams(params);

                    dataRow.addView(dataText);
                }
                tableLayout.addView(dataRow);
            }
        }

        tableScrollView.addView(tableLayout);
        contentLayout.addView(tableScrollView);
    }

    private void toggleExpansion() {
        isExpanded = !isExpanded;

        if (isExpanded) {
            contentLayout.setVisibility(VISIBLE);
            // 更新表头按钮文本
            if (toggleButton != null) {
                toggleButton.setText("▼");
            }
        } else {
            contentLayout.setVisibility(GONE);
            // 更新表头按钮文本
            if (toggleButton != null) {
                toggleButton.setText("▶");
            }
        }
    }

    // 简化更新按钮文本的方法，直接使用保存的引用
    private void updateHeaderButtonText(String text) {
        if (toggleButton != null) {
            toggleButton.setText(text);
        }
    }

    public boolean isExpanded() {
        return isExpanded;
    }

    public void setExpanded(boolean expanded) {
        if (isExpanded != expanded) {
            isExpanded = expanded;
            contentLayout.setVisibility(expanded ? VISIBLE : GONE);
            updateHeaderButtonText(expanded ? "▼" : "▶");
        }
    }

    public boolean isAttachedToParent() {
        return getParent() != null;
    }
}
