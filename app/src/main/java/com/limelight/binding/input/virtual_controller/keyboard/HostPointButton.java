package com.limelight.binding.input.virtual_controller.keyboard;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.text.TextUtils;
import android.view.MotionEvent;
import android.view.ViewConfiguration;

import com.limelight.Game;
import com.limelight.ui.gamemenu.bean.GameMenuQuickBean;

/**
 * Holds a position of the PC picture for as long as the finger stays down. It deliberately isn't a
 * KeyBoardDigitalButton: sliding over it from another key must not click the PC.
 */
public class HostPointButton extends keyBoardVirtualControllerElement {
    private static int nextSlot;

    private final int slot = nextSlot++ % 1024;
    private final GameMenuQuickBean bean;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int touchSlop;
    private float downX, downY;
    private boolean dragging;

    HostPointButton(KeyBoardController controller, GameMenuQuickBean bean, Context context) {
        super(controller, context, bean.getId());
        this.bean = bean;
        touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
    }

    @Override
    protected void onElementDraw(Canvas canvas) {
        float cx = getWidth() / 2f;
        float cy = getHeight() / 2f;
        float radius = Math.min(cx, cy) - getDefaultStrokeWidth();
        paint.setStrokeWidth(getDefaultStrokeWidth());
        paint.setColor(isPressed() ? pressedColor : getDefaultColor());
        paint.setStyle(isPressed() || isNomal() ? Paint.Style.FILL : Paint.Style.STROKE);
        canvas.drawCircle(cx, cy, radius, paint);
        paint.setColor(strokeColor);
        paint.setStyle(Paint.Style.STROKE);
        canvas.drawCircle(cx, cy, radius, paint);
        float tick = radius * 0.3f;
        canvas.drawLine(cx, cy - radius, cx, cy - radius + tick, paint);
        canvas.drawLine(cx, cy + radius, cx, cy + radius - tick, paint);
        canvas.drawLine(cx - radius, cy, cx - radius + tick, cy, paint);
        canvas.drawLine(cx + radius, cy, cx + radius - tick, cy, paint);
        if (!TextUtils.isEmpty(bean.getName())) {
            paint.setColor(textColor);
            paint.setStyle(Paint.Style.FILL);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTextSize(radius * 0.5f);
            canvas.drawText(bean.getName(), cx, cy - (paint.ascent() + paint.descent()) / 2f, paint);
        }
    }

    @Override
    public boolean onElementTouchEvent(MotionEvent event) {
        Game game = Game.instance;
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = event.getX();
                downY = event.getY();
                dragging = false;
                setPressed(true);
                if (game != null) {
                    game.pressHostPoint(slot, bean.getPointX(), bean.getPointY());
                }
                break;
            case MotionEvent.ACTION_MOVE:
                float dx = event.getX() - downX;
                float dy = event.getY() - downY;
                // Ordinary finger wobble must not move the click off its target.
                dragging |= Math.hypot(dx, dy) > touchSlop;
                if (bean.isPointDrag() && dragging && isPressed() && game != null) {
                    game.moveHostPoint(slot, bean.getPointX(), bean.getPointY(), dx, dy);
                }
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                releasePoint(event.getActionMasked() == MotionEvent.ACTION_CANCEL);
                break;
            default:
                break;
        }
        invalidate();
        return true;
    }

    private void releasePoint(boolean cancelled) {
        setPressed(false);
        if (Game.instance != null) {
            Game.instance.releaseHostPoint(slot, cancelled);
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        // Layout edits, orientation changes and stream teardown can remove a held control.
        releasePoint(true);
        super.onDetachedFromWindow();
    }
}
