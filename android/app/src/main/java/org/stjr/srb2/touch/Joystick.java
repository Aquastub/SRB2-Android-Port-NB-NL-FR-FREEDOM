package org.stjr.srb2.touch;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;

public class Joystick extends Button {
    public Button up, down, left, right;
    public float spacing;
    public double joystickInputAngle = 60;

    public Joystick(float sx, float sy, float ox, float oy, float r, float spacing,
                    Integer lb, Integer db, Integer ub, Integer rb) {
        super(sx, sy, ox, oy, r, "Move", -1);
        this.spacing = spacing;
        up = new Button(sx, sy, ox, oy - spacing, r, "U", ub);
        down = new Button(sx, sy, ox, oy + spacing, r, "D", db);
        left = new Button(sx, sy, ox - spacing, oy, r, "L", lb);
        right = new Button(sx, sy, ox + spacing, oy, r, "R", rb);
    }

    @Override
    public void draw(Canvas canvas, Paint paint, Paint pressedPaint, Paint textPaint) {
        if (!visible) return;

        float[] pos = getXYPosition(canvas.getWidth(), canvas.getHeight());
        canvas.drawCircle(pos[0], pos[1], spacing + radius, paint);
        up.draw(canvas, paint, pressedPaint, textPaint);
        down.draw(canvas, paint, pressedPaint, textPaint);
        left.draw(canvas, paint, pressedPaint, textPaint);
        right.draw(canvas, paint, pressedPaint, textPaint);
    }

    public void updateDirectionalInput(float x, float y, int width, int height, int id) {
        float[] pos = getXYPosition(width, height);
        float dx = x - pos[0];
        float dy = y - pos[1];
        double angle = Math.toDegrees(Math.atan2(dy, dx));
        float distance = (float) Math.hypot(dx, dy);
        boolean inDeadzone = distance < spacing / 2f;

        up.press(!inDeadzone
                && angle > -90 - joystickInputAngle
                && angle < -90 + joystickInputAngle, id);
        down.press(!inDeadzone
                && angle > 90 - joystickInputAngle
                && angle < 90 + joystickInputAngle, id);
        left.press(!inDeadzone
                && (angle > 180 - joystickInputAngle
                || angle < -180 + joystickInputAngle), id);
        right.press(!inDeadzone
                && angle > -joystickInputAngle
                && angle < joystickInputAngle, id);
    }

    @Override
    public boolean isPointInside(float x, float y, int width, int height) {
        float[] pos = getXYPosition(width, height);
        float dx = x - pos[0];
        float dy = y - pos[1];
        float hitRadius = spacing + radius;
        return dx * dx + dy * dy <= hitRadius * hitRadius;
    }

    @Override
    public void press(boolean activate, int id) {
        // The joystick itself is a pointer owner, not a keyboard key.
        if (activate) return;

        touchId = -1;
        up.press(false, -1);
        down.press(false, -1);
        left.press(false, -1);
        right.press(false, -1);
    }

    @Override
    public boolean handleTouch(int action, float x, float y, int id,
                               int width, int height) {
        boolean inside = isPointInside(x, y, width, height);

        if ((action == MotionEvent.ACTION_DOWN
                || action == MotionEvent.ACTION_POINTER_DOWN) && inside && touchId == -1) {
            touchId = id;
            updateDirectionalInput(x, y, width, height, id);
        } else if (action == MotionEvent.ACTION_MOVE && touchId == id) {
            updateDirectionalInput(x, y, width, height, id);
        } else if ((action == MotionEvent.ACTION_UP
                || action == MotionEvent.ACTION_POINTER_UP
                || action == MotionEvent.ACTION_CANCEL) && touchId == id) {
            press(false, -1);
        }

        return inside;
    }
}
