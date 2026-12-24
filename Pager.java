package com.me.launcher;

import android.content.Context;
import android.view.*;
import android.view.animation.PathInterpolator;
import android.widget.OverScroller;

/** Horizontal home pages with finger tracking, rubber-band edges and eased snapping. */
class Pager extends ViewGroup {
    interface Listener { void onScroll(int x, int page); }

    Listener listener;
    private final OverScroller scroller;
    private final int slop;
    private float downX, downY, lastX;
    private boolean dragging;
    private int page;
    private VelocityTracker velocity;

    Pager(Context c) {
        super(c);
        scroller = new OverScroller(c, new PathInterpolator(.2f, .9f, .25f, 1f));
        slop = ViewConfiguration.get(c).getScaledTouchSlop();
    }

    @Override protected void onMeasure(int ws, int hs) {
        super.onMeasure(ws, hs);
        for (int i = 0; i < getChildCount(); i++) getChildAt(i).measure(ws, hs);
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int w = r - l, h = b - t;
        for (int i = 0; i < getChildCount(); i++) getChildAt(i).layout(i * w, 0, (i + 1) * w, h);
    }

    void snapTo(int target) {
        page = Math.max(0, Math.min(target, getChildCount() - 1));
        scroller.startScroll(getScrollX(), 0, page * getWidth() - getScrollX(), 0, 380);
        postInvalidateOnAnimation();
    }

    @Override public void computeScroll() {
        if (scroller.computeScrollOffset()) {
            scrollTo(scroller.getCurrX(), 0);
            postInvalidateOnAnimation();
        }
    }

    @Override protected void onScrollChanged(int x, int y, int ox, int oy) {
        if (listener != null) listener.onScroll(x, page);
    }

    @Override public boolean onInterceptTouchEvent(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
            downX = lastX = e.getRawX();
            downY = e.getRawY();
            dragging = !scroller.isFinished();
            scroller.forceFinished(true);
        } else if (e.getActionMasked() == MotionEvent.ACTION_MOVE) {
            float dx = Math.abs(e.getRawX() - downX);
            if (dx > slop && dx > Math.abs(e.getRawY() - downY)) {
                dragging = true;
                lastX = e.getRawX();
            }
        }
        return dragging;
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (velocity == null) velocity = VelocityTracker.obtain();
        MotionEvent raw = MotionEvent.obtain(e);
        raw.setLocation(e.getRawX(), e.getRawY());
        velocity.addMovement(raw);
        raw.recycle();
        int action = e.getActionMasked();
        if (action == MotionEvent.ACTION_MOVE) {
            float dx = lastX - e.getRawX();
            lastX = e.getRawX();
            int max = (getChildCount() - 1) * getWidth();
            if (getScrollX() < 0 || getScrollX() > max) dx *= .35f;
            scrollBy((int) dx, 0);
        } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            velocity.computeCurrentVelocity(1000);
            float v = velocity.getXVelocity();
            int target = Math.round(getScrollX() / (float) Math.max(1, getWidth()));
            if (v < -600) target = page + 1;
            else if (v > 600) target = page - 1;
            snapTo(target);
            velocity.recycle();
            velocity = null;
            dragging = false;
        }
        return true;
    }
}
