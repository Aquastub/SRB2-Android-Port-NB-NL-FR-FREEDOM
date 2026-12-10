package org.stjr.srb2.touch;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import org.libsdl.app.SDLActivity;

public class Button {
    public float scaleX, scaleY, offsetX, offsetY, radius;
    public String name;
    public Integer bind;
    public boolean inputDown;
    public int touchId = -1;
    public boolean visible = true;

    public Button(float sx, float sy, float ox, float oy, float r, String n, Integer b) {
        scaleX = sx;
        scaleY = sy;
        offsetX = ox;
        offsetY = oy;
        radius = r;
        name = n;
        bind = b;
    }

    public float[] getXYPosition(int width, int height) {
        return new float[]{width * scaleX + offsetX, height * scaleY + offsetY};
    }

    public boolean isPointInside(float x, float y, int width, int height) {
        float[] pos = getXYPosition(width, height);
        float dx = x - pos[0];
        float dy = y - pos[1];
        return dx * dx + dy * dy <= radius * radius;
    }

    public void press(boolean activate, int id) {
        if (inputDown == activate) return;

        inputDown = activate;
        touchId = activate ? id : -1;

        if (bind != null) {
            if (activate) {
                SDLActivity.onNativeKeyDown(bind);
            } else {
                SDLActivity.onNativeKeyUp(bind);
            }
        }
    }

    public boolean handleTouch(int action, float x, float y, int id,
                               int width, int height) {
        boolean inside = isPointInside(x, y, width, height);

        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
            if (inside && !inputDown) {
                press(true, id);
            }
        } else if (action == MotionEvent.ACTION_MOVE) {
            if (touchId == id && !inside && inputDown) {
                press(false, id);
            } else if (touchId == -1 && inside && !inputDown) {
                // Allow a tracked control finger to slide onto another button.
                press(true, id);
            }
        } else if (action == MotionEvent.ACTION_UP
                || action == MotionEvent.ACTION_POINTER_UP
                || action == MotionEvent.ACTION_CANCEL) {
            if (touchId == id && inputDown) {
                press(false, -1);
            }
        }

        return inside;
    }

    public void draw(Canvas canvas, Paint paint, Paint pressedPaint, Paint textPaint) {
        if (!visible) return;

        float[] pos = getXYPosition(canvas.getWidth(), canvas.getHeight());
        canvas.drawCircle(pos[0], pos[1], radius, inputDown ? pressedPaint : paint);
        float textY = pos[1] - ((textPaint.descent() + textPaint.ascent()) / 2);
        canvas.drawText(name, pos[0], textY, textPaint);
    }
}
