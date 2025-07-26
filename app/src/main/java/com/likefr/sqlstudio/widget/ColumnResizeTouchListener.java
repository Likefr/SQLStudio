package com.likefr.sqlstudio.widget;

import android.graphics.Color;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;
import android.widget.TableLayout;
import android.widget.TableRow;

// 改进的 ColumnResizeTouchListener
public class ColumnResizeTouchListener implements View.OnTouchListener {
    private int columnIndex;
    private TableLayout tableLayout;
    private float lastX;
    private static final int RESIZE_THRESHOLD = 20;
    private View touchedView;
    private boolean isResizing = false;
    private HorizontalScrollView horizontalScrollView;
    private View resizeHandle; // 保存调整手柄的引用
    public ColumnResizeTouchListener(int columnIndex, TableLayout tableLayout, HorizontalScrollView horizontalScrollView, View resizeHandle) {
        this.columnIndex = columnIndex;
        this.tableLayout = tableLayout;
        this.horizontalScrollView = horizontalScrollView;
        this.resizeHandle = resizeHandle;
    }

    // 为了兼容性，保留旧的构造函数
    public ColumnResizeTouchListener(int columnIndex, TableLayout tableLayout, HorizontalScrollView horizontalScrollView) {
        this(columnIndex, tableLayout, horizontalScrollView, null);
    }

    @Override
    public boolean onTouch(View v, MotionEvent event) {
        switch (event.getAction()) {
            case MotionEvent.ACTION_DOWN:
                lastX = event.getX();
                touchedView = v;
                // 检查是否在调整大小区域
                if (lastX >= v.getWidth() - RESIZE_THRESHOLD) {
                    isResizing = true;
                    // 改变手柄颜色以指示正在调整
                    if (resizeHandle != null) {
                        resizeHandle.setBackgroundColor(Color.parseColor("#00ff88")); // 绿色
                    }
                    // 禁用 HorizontalScrollView 的滚动
                    if (horizontalScrollView != null) {
                        horizontalScrollView.requestDisallowInterceptTouchEvent(true);
                    }
                    return true;
                }
                return false;

            case MotionEvent.ACTION_MOVE:
                // 只有在调整大小模式下才处理
                if (isResizing) {
                    float currentX = event.getX();
                    float deltaX = currentX - lastX;

                    // 调整指定列的宽度
                    adjustColumnWidth(columnIndex, (int) deltaX);
                    lastX = currentX;
                    return true;
                }
                return false;

            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                // 重置手柄颜色
                if (resizeHandle != null) {
                    resizeHandle.setBackgroundColor(Color.parseColor("#555555")); // 恢复灰色
                }
                // 重置状态
                isResizing = false;
                // 重新启用 HorizontalScrollView 的滚动
                if (horizontalScrollView != null) {
                    horizontalScrollView.requestDisallowInterceptTouchEvent(false);
                }
                touchedView = null;
                return true;
        }
        return false;
    }

    private void adjustColumnWidth(int columnIndex, int deltaWidth) {
        // 遍历所有行，调整指定列的宽度
        for (int i = 0; i < tableLayout.getChildCount(); i++) {
            View row = tableLayout.getChildAt(i);
            if (row instanceof TableRow) {
                TableRow tableRow = (TableRow) row;
                if (columnIndex < tableRow.getChildCount()) {
                    View cell = tableRow.getChildAt(columnIndex);
                    ViewGroup.LayoutParams params = cell.getLayoutParams();
                    if (params instanceof TableRow.LayoutParams) {
                        TableRow.LayoutParams rowParams = (TableRow.LayoutParams) params;
                        // 设置最小宽度为50dp
                        rowParams.width = Math.max(rowParams.width + deltaWidth, dpToPx(50));
                        cell.setLayoutParams(rowParams);
                    }
                }
            }
        }
    }

    private int dpToPx(int dp) {
        if (touchedView != null) {
            return (int) (dp * touchedView.getContext().getResources().getDisplayMetrics().density);
        }
        return dp;
    }
}
