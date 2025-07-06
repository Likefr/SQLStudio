package com.likefr.sqlstudio;

import android.graphics.Rect;
import android.view.View;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

public class SpaceItemDecoration extends RecyclerView.ItemDecoration {

    private final int verticalSpaceHeight; // 垂直间距
    private final int horizontalSpaceWidth; // 水平边距

    public SpaceItemDecoration(int verticalSpaceHeight, int horizontalSpaceWidth) {
        this.verticalSpaceHeight = verticalSpaceHeight;
        this.horizontalSpaceWidth = horizontalSpaceWidth;
    }

    @Override
    public void getItemOffsets(@NonNull Rect outRect, @NonNull View view, RecyclerView parent, @NonNull RecyclerView.State state) {
        int position = parent.getChildAdapterPosition(view);

        // 设置上下间距
        if (position == 0) {
            outRect.top = 16; // 第一个 item 上方不留白
        } else {
            outRect.top = 0; // 或者设置为 verticalSpaceHeight / 2
        }
        outRect.bottom = verticalSpaceHeight;

        // 设置左右间距（模拟 padding 效果）
        outRect.left = horizontalSpaceWidth;
        outRect.right = horizontalSpaceWidth;
    }
}
