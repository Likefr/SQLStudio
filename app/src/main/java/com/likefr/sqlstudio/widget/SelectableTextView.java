package com.likefr.sqlstudio.widget;

import android.content.Context;
import android.graphics.Color;
import android.text.Layout;
import android.text.Spannable;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.method.ScrollingMovementMethod;
import android.text.style.AbsoluteSizeSpan;
import android.text.style.BackgroundColorSpan;
import android.util.AttributeSet;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.*;
import androidx.appcompat.widget.AppCompatTextView;

public class SelectableTextView extends AppCompatTextView {
    private int selectionStart = -1;
    private int selectionEnd = -1;
    private BackgroundColorSpan highlightSpan;

    // 缩放相关
    private ScaleGestureDetector scaleGestureDetector;
    private float currentTextSize;
    private final float MIN_TEXT_SIZE = 9;
    private final float MAX_TEXT_SIZE = 36;

    public SelectableTextView(Context context) {
        super(context);
        // 在 onCreate 方法中，初始化 outputTextView 之后添加以下代码
        DisplayMetrics displayMetrics = getResources().getDisplayMetrics();
        int screenWidth = displayMetrics.widthPixels;
        ViewGroup.LayoutParams layoutParams = this.getLayoutParams();
        layoutParams.width = screenWidth * 2; // 设置为屏幕宽度的两倍
        this.setLayoutParams(layoutParams);

        init();
    }

    public SelectableTextView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        setMovementMethod(new ScrollingMovementMethod());
        setTextIsSelectable(true);
        setCustomSelectionActionModeCallback(new ActionMode.Callback() {
            @Override
            public boolean onCreateActionMode(ActionMode mode, Menu menu) {
                return false;
            }

            @Override
            public boolean onPrepareActionMode(ActionMode mode, Menu menu) {
                return false;
            }

            @Override
            public boolean onActionItemClicked(ActionMode mode, MenuItem item) {
                return false;
            }

            @Override
            public void onDestroyActionMode(ActionMode mode) {
            }
        });

        // 初始化缩放检测器
        scaleGestureDetector = new ScaleGestureDetector(getContext(), new ScaleListener());
        currentTextSize = getTextSize(); // 初始字体大小（像素）
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        scaleGestureDetector.onTouchEvent(event); // 处理缩放手势

/*        Layout layout = getLayout();
        if (layout == null) return super.onTouchEvent(event);

        int action = event.getAction();
        int x = (int) event.getX();
        int y = (int) event.getY();

        switch (action) {
            case MotionEvent.ACTION_DOWN:
                selectionStart = getCharIndex(layout, x, y);
                selectionEnd = selectionStart;
                break;

            case MotionEvent.ACTION_MOVE:
                if (selectionStart != -1) {
                    selectionEnd = getCharIndex(layout, x, y);
                    highlightText(selectionStart, selectionEnd);
                }
                break;

            case MotionEvent.ACTION_UP:
                clearHighlight();
                selectionStart = -1;
                selectionEnd = -1;
                break;
        }*/

        return true;
    }

    // 缩放监听器
    private class ScaleListener extends ScaleGestureDetector.SimpleOnScaleGestureListener {
        private float scaleFactor = 1.0f;
        private int baseTextSizeSp = 11; // 初始字体大小（sp）
        private int currentTextSizeSp = baseTextSizeSp;

        @Override
        public boolean onScale(ScaleGestureDetector detector) {
            scaleFactor *= detector.getScaleFactor();

            currentTextSizeSp = (int) (baseTextSizeSp * scaleFactor);
            currentTextSizeSp = Math.max((int) MIN_TEXT_SIZE, Math.min(currentTextSizeSp, (int) MAX_TEXT_SIZE));

            applyNewTextSize(currentTextSizeSp);
            return true;
        }

        private void applyNewTextSize(int sizeSp) {
            CharSequence text = getText();
            if (!(text instanceof Spannable)) {
                // 如果不是 Spannable，先转成 Spannable
                setText(new SpannableStringBuilder(text));
                text = getText();
            }

            Spannable spannable = (Spannable) text;

            // 移除旧的 AbsoluteSizeSpan
            AbsoluteSizeSpan[] oldSpans = spannable.getSpans(0, text.length(), AbsoluteSizeSpan.class);
            for (AbsoluteSizeSpan span : oldSpans) {
                spannable.removeSpan(span);
            }

            // 添加新的 AbsoluteSizeSpan
            spannable.setSpan(new AbsoluteSizeSpan(sizeSp, true),
                    0, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);

            setText(spannable);
        }
    }


    private int getCharIndex(Layout layout, int x, int y) {
        int line = layout.getLineForVertical(getScrollY() + y);
        return layout.getOffsetForHorizontal(line, x);
    }

    private void highlightText(int start, int end) {
        if (start == -1 || end == -1 || start == end) return;

        int min = Math.min(start, end);
        int max = Math.max(start, end);

        SpannableStringBuilder ssb = new SpannableStringBuilder(getText());

        if (highlightSpan != null) {
            ssb.removeSpan(highlightSpan);
        }

        highlightSpan = new BackgroundColorSpan(Color.GRAY);
        ssb.setSpan(highlightSpan, min, max, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);

        setText(ssb);
    }

    private void clearHighlight() {
        if (highlightSpan == null) return;

        SpannableStringBuilder ssb = new SpannableStringBuilder(getText());
        ssb.removeSpan(highlightSpan);
        setText(ssb);

        highlightSpan = null;
    }
}
