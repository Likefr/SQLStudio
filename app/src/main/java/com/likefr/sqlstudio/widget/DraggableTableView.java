package com.likefr.sqlstudio.widget;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * A table view with draggable column dividers in the header.
 * Tokyo Night color scheme.
 */
public class DraggableTableView extends LinearLayout {

    private static final String BG_HEADER = "#2F3448";
    private static final String COLOR_BLUE = "#7AA2F7";
    private static final String COLOR_ROW_A = "#1A1B26";
    private static final String COLOR_ROW_B = "#1F2335";
    private static final String COLOR_TEXT = "#C0CAF5";
    private static final String COLOR_NULL = "#565F89";
    private static final String COLOR_DIVIDER = "#414868";
    private static final String COLOR_DIVIDER_ACTIVE = "#7AA2F7";

    private int[] colWidths;
    private float dp;
    private int minColWidthPx;
    private int dividerWidthPx;
    private int dividerTouchWidthPx;
    private final LinearLayout headerRow;
    private final LinearLayout bodyLayout;
    private List<List<View>> dataCells = new ArrayList<>();

    // ── Constructor ──

    public DraggableTableView(Context context) {
        super(context);
        dp = context.getResources().getDisplayMetrics().density;
        minColWidthPx = (int) (80 * dp);
        dividerWidthPx = Math.max(2, (int) (2 * dp));
        dividerTouchWidthPx = Math.max(20, (int) (20 * dp));

        setOrientation(VERTICAL);

        // Header row (horizontal)
        headerRow = new LinearLayout(context);
        headerRow.setOrientation(HORIZONTAL);
        headerRow.setBackgroundColor(Color.parseColor(BG_HEADER));
        headerRow.setPadding(0, (int) (8 * dp), 0, (int) (8 * dp));
        GradientDrawable hBg = new GradientDrawable();
        hBg.setColor(Color.parseColor(BG_HEADER));
        float[] radii = {12 * dp, 12 * dp, 12 * dp, 12 * dp, 0, 0, 0, 0};
        hBg.setCornerRadii(radii);
        headerRow.setBackground(hBg);
        addView(headerRow, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        // Body
        bodyLayout = new LinearLayout(context);
        bodyLayout.setOrientation(VERTICAL);
        addView(bodyLayout, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
    }

    // ── Public API ──

    public void setData(List<String> columns, List<List<String>> rows) {
        // Clear previous
        headerRow.removeAllViews();
        bodyLayout.removeAllViews();
        dataCells.clear();

        int colCount = columns.size();
        colWidths = computeInitialWidths(columns, rows);

        // Build header
        for (int c = 0; c < colCount; c++) {
            TextView tv = mkCell(columns.get(c), COLOR_BLUE, true);
            tv.setLayoutParams(new LayoutParams(colWidths[c], LayoutParams.WRAP_CONTENT));
            headerRow.addView(tv);

            // Add divider handle between columns (not after last)
            if (c < colCount - 1) {
                View divider = createDividerHandle(c);
                headerRow.addView(divider);
            }
        }

        // Build rows
        for (int r = 0; r < rows.size(); r++) {
            LinearLayout row = new LinearLayout(getContext());
            row.setOrientation(HORIZONTAL);
            String bgColor = (r % 2 == 0) ? COLOR_ROW_A : COLOR_ROW_B;
            row.setBackgroundColor(Color.parseColor(bgColor));
            row.setPadding(0, (int) (6 * dp), 0, (int) (6 * dp));

            List<View> rowCells = new ArrayList<>();
            for (int c = 0; c < colCount; c++) {
                String val = rows.get(r).size() > c ? rows.get(r).get(c) : null;
                boolean isNull = (val == null || val.equals("NULL"));
                String color = isNull ? COLOR_NULL : COLOR_TEXT;
                TextView tv = mkCell(val != null ? val : "NULL", color, false);
                tv.setLayoutParams(new LayoutParams(colWidths[c], LayoutParams.WRAP_CONTENT));
                row.addView(tv);
                rowCells.add(tv);

                // Add invisible spacer matching divider width
                if (c < colCount - 1) {
                    View spacer = new View(getContext());
                    spacer.setLayoutParams(new LayoutParams(dividerWidthPx, LayoutParams.MATCH_PARENT));
                    row.addView(spacer);
                }
            }

            // Last row bottom radius
            if (r == rows.size() - 1) {
                GradientDrawable rowBg = new GradientDrawable();
                rowBg.setColor(Color.parseColor(bgColor));
                float[] br = {0, 0, 0, 0, 12 * dp, 12 * dp, 12 * dp, 12 * dp};
                rowBg.setCornerRadii(br);
                row.setBackground(rowBg);
            }

            bodyLayout.addView(row, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
            dataCells.add(rowCells);
        }
    }

    // ── Width Calculation ──

    private int[] computeInitialWidths(List<String> columns, List<List<String>> rows) {
        int colCount = columns.size();
        int[] widths = new int[colCount];
        Paint paint = new Paint();
        paint.setTextSize(12 * dp);
        paint.setTypeface(Typeface.MONOSPACE);
        int padX = (int) (16 * dp); // 8dp padding each side

        for (int c = 0; c < colCount; c++) {
            float maxW = paint.measureText(columns.get(c));
            for (List<String> row : rows) {
                String val = row.size() > c ? row.get(c) : "NULL";
                float w = paint.measureText(val != null ? val : "NULL");
                if (w > maxW) maxW = w;
            }
            widths[c] = Math.max(minColWidthPx, (int) maxW + padX);
        }
        return widths;
    }

    // ── Divider Handle ──

    private View createDividerHandle(final int colIndex) {
        View divider = new View(getContext());
        LinearLayout.LayoutParams lp = new LayoutParams(dividerWidthPx, LayoutParams.MATCH_PARENT);
        divider.setLayoutParams(lp);
        divider.setBackgroundColor(Color.parseColor(COLOR_DIVIDER));

        divider.setOnTouchListener(new OnTouchListener() {
            private int lastX;

            @Override
            public boolean onTouch(View v, MotionEvent event) {
                int action = event.getAction();
                if (action == MotionEvent.ACTION_DOWN) {
                    lastX = (int) event.getRawX();
                    v.setBackgroundColor(Color.parseColor(COLOR_DIVIDER_ACTIVE));
                    // Prevent parent HorizontalScrollView from stealing touch
                    v.getParent().requestDisallowInterceptTouchEvent(true);
                    return true;
                } else if (action == MotionEvent.ACTION_MOVE) {
                    int rawX = (int) event.getRawX();
                    int dx = rawX - lastX;

                    int newLeft = colWidths[colIndex] + dx;
                    int newRight = colWidths[colIndex + 1] - dx;

                    if (newLeft >= minColWidthPx && newRight >= minColWidthPx) {
                        colWidths[colIndex] = newLeft;
                        colWidths[colIndex + 1] = newRight;
                        lastX = rawX;
                        applyWidths();
                    }
                    return true;
                } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                    v.setBackgroundColor(Color.parseColor(COLOR_DIVIDER));
                    v.getParent().requestDisallowInterceptTouchEvent(false);
                    return true;
                }
                return false;
            }
        });

        // Expand touch target
        final View touchTarget = divider;
        touchTarget.setPadding(0, 0, 0, 0);
        // We use a wrapper to expand touch area
        LinearLayout wrapper = new LinearLayout(getContext());
        wrapper.setOrientation(HORIZONTAL);
        wrapper.addView(touchTarget, new LayoutParams(dividerWidthPx, LayoutParams.MATCH_PARENT));
        // Add invisible padding views on each side for easier grabbing
        View padLeft = new View(getContext());
        padLeft.setLayoutParams(new LayoutParams((dividerTouchWidthPx - dividerWidthPx) / 2, LayoutParams.MATCH_PARENT));
        View padRight = new View(getContext());
        padRight.setLayoutParams(new LayoutParams((dividerTouchWidthPx - dividerWidthPx) / 2, LayoutParams.MATCH_PARENT));
        wrapper.addView(padLeft, 0);
        wrapper.addView(padRight);
        wrapper.setOnTouchListener(new OnTouchListener() {
            // Forward touch to divider
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                return touchTarget.dispatchTouchEvent(event);
            }
        });
        return wrapper;
    }

    // ── Apply Widths to All Cells ──

    private void applyWidths() {
        // Header cells: index pattern is [tv, dividerWrapper, tv, dividerWrapper, ...]
        int headerChildCount = headerRow.getChildCount();
        int headerCellIdx = 0;
        for (int i = 0; i < headerChildCount; i++) {
            View child = headerRow.getChildAt(i);
            if (child instanceof TextView) {
                if (headerCellIdx < colWidths.length) {
                    LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) child.getLayoutParams();
                    lp.width = colWidths[headerCellIdx];
                    child.setLayoutParams(lp);
                }
                headerCellIdx++;
            }
        }

        // Data rows
        for (int r = 0; r < dataCells.size(); r++) {
            List<View> cells = dataCells.get(r);
            for (int c = 0; c < cells.size() && c < colWidths.length; c++) {
                View tv = cells.get(c);
                LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) tv.getLayoutParams();
                lp.width = colWidths[c];
                tv.setLayoutParams(lp);
            }
        }
    }

    // ── Cell Factory ──

    private TextView mkCell(String text, String color, boolean bold) {
        TextView tv = new TextView(getContext());
        tv.setText(text);
        tv.setTextColor(Color.parseColor(color));
        tv.setTypeface(Typeface.MONOSPACE, bold ? Typeface.BOLD : Typeface.NORMAL);
        tv.setTextSize(12);
        tv.setPadding((int) (8 * dp), (int) (4 * dp), (int) (8 * dp), (int) (4 * dp));
        tv.setMaxLines(10);
        tv.setEllipsize(android.text.TextUtils.TruncateAt.END);
        return tv;
    }
}
