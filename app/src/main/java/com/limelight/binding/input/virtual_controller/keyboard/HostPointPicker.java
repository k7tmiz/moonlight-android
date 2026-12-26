package com.limelight.binding.input.virtual_controller.keyboard;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.Gravity;
import android.view.MotionEvent;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.limelight.Game;
import com.limelight.utils.UiHelper;

import java.util.Locale;

/** Full-screen crosshair for choosing a position on the live PC picture. */
final class HostPointPicker extends FrameLayout {
    interface Listener {
        void onPicked(float x, float y);

        void onClosed();
    }

    private static final float NUDGE = 0.001f;

    private final Game game;
    private final TextView label;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float x, y;

    HostPointPicker(Context context, Game game, float x, float y, Listener listener) {
        super(context);
        this.game = game;
        this.x = x;
        this.y = y;
        setWillNotDraw(false);
        // Nothing below may react while the crosshair is being placed.
        setClickable(true);

        LinearLayout bar = new LinearLayout(context);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackgroundColor(0xCC000000);
        // Taps on the bar must not move the crosshair underneath it.
        bar.setClickable(true);
        label = new TextView(context);
        label.setTextColor(Color.WHITE);
        label.setTextSize(12);
        int padding = UiHelper.dpToPx(context, 8);
        label.setPadding(padding, 0, padding, 0);
        bar.addView(label);
        addButton(bar, "◀", v -> nudge(-NUDGE, 0));
        addButton(bar, "▲", v -> nudge(0, -NUDGE));
        addButton(bar, "▼", v -> nudge(0, NUDGE));
        addButton(bar, "▶", v -> nudge(NUDGE, 0));
        addButton(bar, "取消", v -> listener.onClosed());
        addButton(bar, "确定", v -> {
            listener.onPicked(this.x, this.y);
            listener.onClosed();
        });
        addView(bar, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT,
                Gravity.CENTER_HORIZONTAL | (y < 0.5f ? Gravity.BOTTOM : Gravity.TOP)));
        updateLabel();
    }

    private void addButton(LinearLayout bar, String text, OnClickListener action) {
        Button button = new Button(getContext());
        button.setText(text);
        button.setMinWidth(0);
        button.setMinimumWidth(UiHelper.dpToPx(getContext(), 44));
        button.setOnClickListener(action);
        bar.addView(button);
    }

    private void nudge(float dx, float dy) {
        x = HostPointInput.clamp(x + dx);
        y = HostPointInput.clamp(y + dy);
        updateLabel();
    }

    private void updateLabel() {
        label.setText(String.format(Locale.ROOT, "点击画面设置点位  %.1f%%, %.1f%%", x * 100, y * 100));
        invalidate();
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE) {
            float[] point = game.viewToHostPoint(event.getX(), event.getY());
            if (point != null) {
                x = point[0];
                y = point[1];
                updateLabel();
            }
        }
        return true;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float[] point = game.hostPointToView(x, y);
        if (point == null) {
            return;
        }
        float px = point[0];
        float py = point[1];
        paint.setStrokeWidth(UiHelper.dpToPx(getContext(), 1));
        paint.setStyle(Paint.Style.STROKE);
        paint.setColor(0xFFFF3B30);
        canvas.drawLine(px, 0, px, getHeight(), paint);
        canvas.drawLine(0, py, getWidth(), py, paint);
        canvas.drawCircle(px, py, UiHelper.dpToPx(getContext(), 14), paint);
    }
}
