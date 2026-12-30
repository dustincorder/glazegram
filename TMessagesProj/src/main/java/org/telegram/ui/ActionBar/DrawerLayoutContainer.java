/*
 * This is the source code of Telegram for Android v. 5.x.x.
 * It is licensed under GNU GPL v. 2 or later.
 * You should have received a copy of the license in this archive (see LICENSE).
 *
 * Copyright Nikolai Kudashov, 2013-2018.
 */

package org.telegram.ui.ActionBar;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;

import androidx.annotation.Keep;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.BuildVars;
import org.telegram.messenger.FileLog;

public class DrawerLayoutContainer extends FrameLayout {

    private INavigationLayout parentActionBarLayout;
    private ActionBarLayout actionBarLayout;
    private ViewGroup drawerLayout;
    private boolean inLayout;
    private boolean drawerOpened;
    private boolean allowOpenDrawer = true;
    private float drawerPosition;
    private AnimatorSet currentAnimation;
    private final Paint scrimPaint = new Paint();
    private boolean scrimTapDown;

    public DrawerLayoutContainer(Context context) {
        super(context);

        ViewCompat.setOnApplyWindowInsetsListener(this, this::onApplyWindowInsets);
        setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
    }

    public void setParentActionBarLayout(INavigationLayout layout) {
        parentActionBarLayout = layout;
    }

    public void setActionBarLayout(ActionBarLayout actionBarLayout) {
        this.actionBarLayout = actionBarLayout;
    }

    public void setDrawerLayout(ViewGroup layout) {
        if (drawerLayout != null) {
            removeView(drawerLayout);
        }
        drawerLayout = layout;
        if (drawerLayout != null) {
            drawerLayout.setVisibility(drawerPosition > 0 ? VISIBLE : INVISIBLE);
            drawerLayout.setTag("drawer");
            addView(drawerLayout, new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }
    }

    public View getDrawerLayout() {
        return drawerLayout;
    }

    public boolean isDrawerOpened() {
        return drawerOpened;
    }

    public void setAllowOpenDrawer(boolean value, boolean animated) {
        allowOpenDrawer = value;
        if (!allowOpenDrawer && drawerPosition != 0) {
            if (!animated) {
                setDrawerPosition(0);
                onDrawerAnimationEnd(false);
            } else {
                closeDrawer(false);
            }
        }
    }

    public void openDrawer(boolean fast) {
        if (!allowOpenDrawer || drawerLayout == null) {
            return;
        }
        cancelCurrentAnimation();
        if (fast) {
            setDrawerPosition(drawerLayout.getMeasuredWidth() > 0 ? drawerLayout.getMeasuredWidth() : AndroidUtilities.dp(320));
            onDrawerAnimationEnd(true);
            return;
        }
        drawerLayout.setVisibility(VISIBLE);
        int width = drawerLayout.getMeasuredWidth() > 0 ? drawerLayout.getMeasuredWidth() : AndroidUtilities.dp(320);
        currentAnimation = new AnimatorSet();
        currentAnimation.playTogether(ObjectAnimator.ofFloat(this, "drawerPosition", width));
        currentAnimation.setInterpolator(new DecelerateInterpolator());
        currentAnimation.setDuration(220);
        currentAnimation.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                onDrawerAnimationEnd(true);
            }
        });
        currentAnimation.start();
    }

    public void closeDrawer(boolean fast) {
        cancelCurrentAnimation();
        if (drawerLayout == null) {
            onDrawerAnimationEnd(false);
            return;
        }
        if (fast) {
            setDrawerPosition(0);
            onDrawerAnimationEnd(false);
            return;
        }
        currentAnimation = new AnimatorSet();
        currentAnimation.playTogether(ObjectAnimator.ofFloat(this, "drawerPosition", 0));
        currentAnimation.setInterpolator(new DecelerateInterpolator());
        currentAnimation.setDuration(200);
        currentAnimation.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                onDrawerAnimationEnd(false);
            }
        });
        currentAnimation.start();
    }

    public void presentFragment(BaseFragment fragment) {
        if (parentActionBarLayout != null) {
            parentActionBarLayout.presentFragment(fragment);
        }
        closeDrawer(false);
    }

    private void cancelCurrentAnimation() {
        if (currentAnimation != null) {
            currentAnimation.cancel();
            currentAnimation = null;
        }
    }

    private void onDrawerAnimationEnd(boolean opened) {
        drawerOpened = opened;
        currentAnimation = null;
        if (drawerLayout != null) {
            drawerLayout.setVisibility(opened ? VISIBLE : INVISIBLE);
        }
        invalidate();
    }

    @Keep
    public void setDrawerPosition(float value) {
        drawerPosition = value;
        if (drawerLayout != null) {
            if (drawerPosition > drawerLayout.getMeasuredWidth() && drawerLayout.getMeasuredWidth() > 0) {
                drawerPosition = drawerLayout.getMeasuredWidth();
            } else if (drawerPosition < 0) {
                drawerPosition = 0;
            }
            drawerLayout.setTranslationX(drawerPosition - drawerLayout.getMeasuredWidth());
            drawerLayout.setVisibility(drawerPosition > 0 ? VISIBLE : INVISIBLE);
        }
        invalidate();
    }

    @Keep
    public float getDrawerPosition() {
        return drawerPosition;
    }

    public boolean isDrawCurrentPreviewFragmentAbove() {
        return false;
    }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        if (drawerOpened && drawerLayout != null) {
            if (ev.getX() > drawerPosition) {
                if (ev.getAction() == MotionEvent.ACTION_DOWN) {
                    scrimTapDown = true;
                    return true;
                } else if (ev.getAction() == MotionEvent.ACTION_UP && scrimTapDown) {
                    scrimTapDown = false;
                    closeDrawer(false);
                    return true;
                } else if (ev.getAction() == MotionEvent.ACTION_CANCEL) {
                    scrimTapDown = false;
                }
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent ev) {
        if (drawerOpened && drawerLayout != null && ev.getX() > drawerPosition) {
            return true;
        }
        return parentActionBarLayout != null && parentActionBarLayout.checkTransitionAnimation();
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        inLayout = true;
        final int childCount = getChildCount();
        for (int i = 0; i < childCount; i++) {
            final View child = getChildAt(i);

            if (child.getVisibility() == GONE) {
                continue;
            }

            final LayoutParams lp = (LayoutParams) child.getLayoutParams();
            try {
                if (child == drawerLayout) {
                    child.layout(0, lp.topMargin + getPaddingTop(), child.getMeasuredWidth(), lp.topMargin + child.getMeasuredHeight() + getPaddingTop());
                    child.setTranslationX(drawerOpened ? 0 : -child.getMeasuredWidth());
                } else {
                    child.layout(lp.leftMargin, lp.topMargin + getPaddingTop(), lp.leftMargin + child.getMeasuredWidth(), lp.topMargin + child.getMeasuredHeight() + getPaddingTop());
                }
            } catch (Exception e) {
                FileLog.e(e);
                if (BuildVars.DEBUG_VERSION) {
                    throw e;
                }
            }
        }
        inLayout = false;
    }

    @Override
    public void requestLayout() {
        if (!inLayout) {
            super.requestLayout();
        }
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int widthSize = MeasureSpec.getSize(widthMeasureSpec);
        int heightSize = MeasureSpec.getSize(heightMeasureSpec);

        setMeasuredDimension(widthSize, heightSize);

        final int newDisplayWidth = widthSize
            - systemAndCutoutInsets.left
            - systemAndCutoutInsets.right;

        final int newDisplayHeight = heightSize
            - systemAndCutoutInsets.top
            - systemAndCutoutInsets.bottom;

        AndroidUtilities.displaySize.x = newDisplayWidth;
        AndroidUtilities.displaySize.y = newDisplayHeight;

        final int childCount = getChildCount();
        for (int i = 0; i < childCount; i++) {
            final View child = getChildAt(i);

            if (child.getVisibility() == GONE) {
                continue;
            }

            final LayoutParams lp = (LayoutParams) child.getLayoutParams();
            if (child == drawerLayout) {
                int drawerWidth = Math.min(AndroidUtilities.dp(320), Math.max(AndroidUtilities.dp(240), widthSize - AndroidUtilities.dp(56)));
                child.measure(
                    MeasureSpec.makeMeasureSpec(drawerWidth, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(heightSize, MeasureSpec.EXACTLY)
                );
                continue;
            }

            final int contentWidthSpec = MeasureSpec.makeMeasureSpec(widthSize - lp.leftMargin - lp.rightMargin, MeasureSpec.EXACTLY);
            final int contentHeightSpec;
            if (lp.height > 0) {
                contentHeightSpec = MeasureSpec.makeMeasureSpec(lp.height, MeasureSpec.EXACTLY);
            } else {
                contentHeightSpec = MeasureSpec.makeMeasureSpec(heightSize - lp.topMargin - lp.bottomMargin, MeasureSpec.EXACTLY);
            }
            if (child instanceof ActionBarLayout) {
                ActionBarLayout actionBarLayout = (ActionBarLayout) child;
                if (actionBarLayout.storyViewerAttached()) {
                    child.forceLayout();
                }
            }
            child.measure(contentWidthSpec, contentHeightSpec);
        }
    }

    @Override
    protected boolean drawChild(@NonNull Canvas canvas, View child, long drawingTime) {
        boolean result = super.drawChild(canvas, child, drawingTime);
        if (child != drawerLayout && drawerPosition > 0 && drawerLayout != null && drawerLayout.getMeasuredWidth() > 0) {
            float progress = Math.max(0f, Math.min(1f, drawerPosition / drawerLayout.getMeasuredWidth()));
            scrimPaint.setColor(((int) (0x99 * progress)) << 24);
            canvas.drawRect(drawerPosition, 0, getWidth(), getHeight(), scrimPaint);
        }
        return result;
    }

    @Override
    protected void dispatchDraw(@NonNull Canvas canvas) {
        if (actionBarLayout != null && actionBarLayout.getParent() == this) {
            actionBarLayout.parentDraw(this, canvas);
        }

        super.dispatchDraw(canvas);
    }

    @Override
    public boolean hasOverlappingRendering() {
        return false;
    }

    private final Paint internalNavbarPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public Paint getInternalNavbarPaint() {
        return internalNavbarPaint;
    }

    public void setInternalNavigationBarColor(int color) {
        if (internalNavbarPaint.getColor() != color) {
            internalNavbarPaint.setColor(color);
            invalidate();

            for (int a = 0, N = getChildCount(); a < N; a++) {
                getChildAt(a).invalidate();
            }
        }
    }

    @Override
    public void addView(View child, int index, ViewGroup.LayoutParams params) {
        super.addView(child, index, params);
        if (lastWindowInsetsCompat != null) {
            dispatchApplyWindowInsetsInternal(child, lastWindowInsetsCompat);
        }
    }

    private @Nullable WindowInsetsCompat lastWindowInsetsCompat;
    private @NonNull Insets systemAndCutoutInsets = Insets.NONE;
    private @NonNull Insets systemAndCutoutAndImeInsets = Insets.NONE;

    private void dispatchApplyWindowInsetsInternal(View child, WindowInsetsCompat insets) {
        boolean canApplyInsets = child instanceof ActionBarLayout || child.getTag() == null;
        if (canApplyInsets) {
            ViewCompat.dispatchApplyWindowInsets(child, insets);
        }
    }

    @NonNull
    private WindowInsetsCompat onApplyWindowInsets(@NonNull View ignoredV, @NonNull WindowInsetsCompat insets) {
        lastWindowInsetsCompat = insets;

        final Insets systemInsets = AndroidUtilities.getDefaultWindowInsets(insets, false);
        final Insets systemAndImeInsets = AndroidUtilities.getDefaultWindowInsets(insets, true);

        if (!systemAndCutoutInsets.equals(systemInsets) || !systemAndCutoutAndImeInsets.equals(systemAndImeInsets)) {
            AndroidUtilities.statusBarHeight = systemInsets.top;
            AndroidUtilities.navigationBarHeight = systemInsets.bottom;

            systemAndCutoutInsets = systemInsets;
            systemAndCutoutAndImeInsets = systemAndImeInsets;
            requestLayout();
        }

        for (int a = 0, N = getChildCount(); a < N; a++) {
            final View child = getChildAt(a);
            dispatchApplyWindowInsetsInternal(child, insets);
        }

        invalidate();
        return WindowInsetsCompat.CONSUMED;
    }
}
