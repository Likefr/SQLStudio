package com.likefr.sqlstudio;

import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.RecyclerView;
import com.likefr.sqlstudio.adapter.RedEnvelopeAdapter;

public class DragAndSwipeCallback extends ItemTouchHelper.Callback {

    private final RedEnvelopeAdapter adapter;

    public DragAndSwipeCallback(RedEnvelopeAdapter adapter) {
        this.adapter = adapter;
    }

    @Override
    public int getMovementFlags(RecyclerView recyclerView, RecyclerView.ViewHolder viewHolder) {
        int dragFlags = ItemTouchHelper.UP | ItemTouchHelper.DOWN;
        int swipeFlags = 0; // 不支持侧滑
        return makeMovementFlags(dragFlags, swipeFlags);
    }

    @Override
    public boolean onMove(RecyclerView recyclerView, RecyclerView.ViewHolder srcHolder, RecyclerView.ViewHolder targetHolder) {
        return adapter.onItemMove(srcHolder.getAdapterPosition(), targetHolder.getAdapterPosition());
    }

    @Override
    public void onSwiped(RecyclerView.ViewHolder viewHolder, int direction) {
        // 不支持侧滑，不需要实现
    }

    @Override
    public boolean isLongPressDragEnabled() {
        // 如果 SlideRecyclerView 的侧滑菜单已打开，则禁止拖拽
        RecyclerView recyclerView = adapter.getRecyclerView();
        return false; // 默认允许拖拽
//        if (recyclerView instanceof SlideRecyclerView) {
//            return !((SlideRecyclerView) recyclerView).isMenuOpen();
//        }
//        return false; // 默认允许拖拽
    }

    @Override
    public boolean isItemViewSwipeEnabled() {
        return false; // 关闭侧滑
    }
}
