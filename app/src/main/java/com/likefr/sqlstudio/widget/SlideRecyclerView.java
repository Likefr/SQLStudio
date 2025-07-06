package com.likefr.sqlstudio.widget;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Rect;
import android.util.AttributeSet;
import android.util.Log;
import android.view.*;
import android.view.animation.DecelerateInterpolator;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

/**
 * 支持侧滑删除的RecyclerView，使用ValueAnimator做滑动动画，流畅不卡顿
 */
public class SlideRecyclerView extends RecyclerView {

    private static final String TAG = "SlideRecyclerView";
    private static final int INVALID_POSITION = -1; // 触摸到的点不在子View范围内
    private static final int INVALID_CHILD_WIDTH = -1;  // 子ItemView不含两个子View
    private static final int SNAP_VELOCITY = 600;   // 最小滑动速度

    private VelocityTracker mVelocityTracker;   // 速度追踪器
    private int mTouchSlop; // 认为是滑动的最小距离（一般由系统提供）
    private Rect mTouchFrame;   // 子View所在的矩形范围

    private float mLastX;   // 滑动过程中记录上次触碰点X
    private float mFirstX, mFirstY; // 首次触碰范围

    private boolean mIsSlide;   // 是否滑动子View
    private boolean mIsShowSlideView;   // 是否显示子View

    private ViewGroup mFlingView;   // 触碰的子View
    private int mPosition;  // 触碰的view的位置
    private int mMenuViewWidth;    // 菜单按钮宽度

    private ValueAnimator mOpenAnimator;
    private ValueAnimator mCloseAnimator;

    private float xVelocityValue;

    public SlideRecyclerView(Context context) {
        this(context, null);
    }

    public SlideRecyclerView(Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public SlideRecyclerView(Context context, @Nullable AttributeSet attrs, int defStyle) {
        super(context, attrs, defStyle);
        mTouchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent e) {
        int x = (int) e.getX();
        int y = (int) e.getY();
        obtainVelocity(e);
        switch (e.getAction()) {
            case MotionEvent.ACTION_DOWN:
                // 触摸时关闭动画
                cancelAnimations();

                mFirstX = mLastX = x;
                mFirstY = y;
                mPosition = pointToPosition(x, y);
                if (mPosition != INVALID_POSITION) {
                    ViewGroup oldFlingView = mFlingView;
                    mFlingView = (ViewGroup) getChildAt(mPosition - ((LinearLayoutManager) getLayoutManager()).findFirstVisibleItemPosition());

                    // 如果旧菜单打开且不是当前菜单，则关闭旧菜单
                    if (oldFlingView != null && mFlingView != oldFlingView && oldFlingView.getScrollX() != 0) {
                        smoothCloseMenu(oldFlingView, oldFlingView.getScrollX(), 0);
                 break;
                    }

                    if (mFlingView != null && mFlingView.getChildCount() == 2) {
                        mMenuViewWidth = mFlingView.getChildAt(1).getWidth();
                    } else {
                        mMenuViewWidth = INVALID_CHILD_WIDTH;
                    }
                }
                break;
            case MotionEvent.ACTION_MOVE:
                mVelocityTracker.computeCurrentVelocity(1000);
                float xVelocity = mVelocityTracker.getXVelocity();
                xVelocityValue = xVelocity;
                float yVelocity = mVelocityTracker.getYVelocity();
                if (Math.abs(xVelocity) > SNAP_VELOCITY && Math.abs(xVelocity) > Math.abs(yVelocity)
                        || Math.abs(x - mFirstX) >= mTouchSlop
                        && Math.abs(x - mFirstX) > Math.abs(y - mFirstY)) {
                    mIsSlide = true;
                    return true;
                }
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                releaseVelocity();
                break;
        }
        return super.onInterceptTouchEvent(e);
    }
    public boolean isMenuOpen() {
        return mFlingView != null && mFlingView.getScrollX() != 0;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (mIsSlide && mPosition != INVALID_POSITION && mFlingView != null) {
            float x = e.getX();
            obtainVelocity(e);
            switch (e.getAction()) {
                case MotionEvent.ACTION_MOVE:
                    if (mMenuViewWidth != INVALID_CHILD_WIDTH) {
                        float dx = mLastX - x;
                        int newScrollX = mFlingView.getScrollX() + (int) dx;

                        if (newScrollX < 0) newScrollX = 0;
                        if (newScrollX > mMenuViewWidth) newScrollX = mMenuViewWidth;

                        mFlingView.scrollTo(newScrollX, 0);
                        mLastX = x;
                    }
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    if (mMenuViewWidth != INVALID_CHILD_WIDTH) {
                        int scrollX = mFlingView.getScrollX();
                        mVelocityTracker.computeCurrentVelocity(1000);
                        float velocityX = mVelocityTracker.getXVelocity();

                        if (velocityX < -SNAP_VELOCITY) { // 快速左滑打开
                            mIsShowSlideView = true;
                            smoothOpenMenu(mFlingView, scrollX, mMenuViewWidth);
                        } else if (velocityX > SNAP_VELOCITY) { // 快速右滑关闭
                            mIsShowSlideView = false;
                            smoothCloseMenu(mFlingView, scrollX, 0);
                        } else if (scrollX >= mMenuViewWidth / 2) { // 超过一半打开
                            mIsShowSlideView = true;
                            smoothOpenMenu(mFlingView, scrollX, mMenuViewWidth);
                        } else { // 否则关闭
                            mIsShowSlideView = false;
                            smoothCloseMenu(mFlingView, scrollX, 0);
                        }
                    }
                    mMenuViewWidth = INVALID_CHILD_WIDTH;
                    mIsSlide = false;
                    mPosition = INVALID_POSITION;
                    releaseVelocity();
                    break;
            }
            return true;
        } else {
            // 用户滑动RecyclerView时，关闭菜单
            closeMenu();
            releaseVelocity();
        }
        return super.onTouchEvent(e);
    }

    private void smoothOpenMenu(final ViewGroup view, int startX, int endX) {
        cancelAnimations();

        mOpenAnimator = ValueAnimator.ofInt(startX, endX);
        mOpenAnimator.setDuration(200);
        mOpenAnimator.setInterpolator(new DecelerateInterpolator());
        mOpenAnimator.addUpdateListener(animation -> {
            int currX = (int) animation.getAnimatedValue();
            view.scrollTo(currX, 0);
        });
        mOpenAnimator.start();

        mIsShowSlideView = true;
        mFlingView = view;
    }

    private void smoothCloseMenu(final ViewGroup view, int startX, int endX) {
        cancelAnimations();

        mCloseAnimator = ValueAnimator.ofInt(startX, endX);
        mCloseAnimator.setDuration(200);
        mCloseAnimator.setInterpolator(new DecelerateInterpolator());
        mCloseAnimator.addUpdateListener(animation -> {
            int currX = (int) animation.getAnimatedValue();
            view.scrollTo(currX, 0);
            view.invalidate(); // 强制重绘
        });
        mCloseAnimator.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(android.animation.Animator animation) {
                // 强制scroll回0，避免残影
                view.scrollTo(0, 0);
                view.invalidate();

                if (mFlingView == view) {
                    mFlingView = null;
                }
                mIsShowSlideView = false;
            }
        });
        mCloseAnimator.start();
    }


    private void cancelAnimations() {
        if (mOpenAnimator != null && mOpenAnimator.isRunning()) {
            mOpenAnimator.cancel();
        }
        if (mCloseAnimator != null && mCloseAnimator.isRunning()) {
            mCloseAnimator.cancel();
        }
    }

    private void releaseVelocity() {
        if (mVelocityTracker != null) {
            mVelocityTracker.clear();
            mVelocityTracker.recycle();
            mVelocityTracker = null;
        }
    }

    private void obtainVelocity(MotionEvent event) {
        if (mVelocityTracker == null) {
            mVelocityTracker = VelocityTracker.obtain();
        }
        mVelocityTracker.addMovement(event);
    }

    public int pointToPosition(int x, int y) {
        int firstPosition = ((LinearLayoutManager) getLayoutManager()).findFirstVisibleItemPosition();
        Rect frame = mTouchFrame;
        if (frame == null) {
            mTouchFrame = new Rect();
            frame = mTouchFrame;
        }

        final int count = getChildCount();
        for (int i = count - 1; i >= 0; i--) {
            final View child = getChildAt(i);
            if (child.getVisibility() == View.VISIBLE) {
                child.getHitRect(frame);
                if (frame.contains(x, y)) {
                    return firstPosition + i;
                }
            }
        }
        return INVALID_POSITION;
    }

    /**
     * 将显示子菜单的子view关闭
     */
    public void closeMenu() {
        mIsShowSlideView = false;
        if (mFlingView != null && mFlingView.getScrollX() != 0) {
            smoothCloseMenu(mFlingView, mFlingView.getScrollX(), 0);
        }
    }

    public boolean isShowSlideView() {
        return mIsShowSlideView;
    }
}
