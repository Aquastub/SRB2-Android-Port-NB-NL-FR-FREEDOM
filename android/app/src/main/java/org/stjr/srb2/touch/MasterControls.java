package org.stjr.srb2.touch;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;

import org.stjr.srb2.layout.MenuNavigation;
import org.libsdl.app.SDLActivity;
import org.stjr.srb2.SRB2Game;

import java.util.HashMap;
import java.util.Map;

public class MasterControls extends View {
    private static final int POINTER_IGNORED = 0;
    private static final int POINTER_HOOK = 1;
    private static final int POINTER_CONTROLS = 2;
    private static final int POINTER_CAMERA = 3;

    private final Paint paint, pressedPaint, textPaint;
    private Layout currentLayout;
    private String currentLayoutName;
    private final Map<Integer, Integer> pointerOwners = new HashMap<>();

    private int cameraId = -1;
    private float cameraX;
    private float cameraY;

    public MasterControls(Context context, String layoutName) {
        super(context);

        paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(Color.RED);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(5);

        pressedPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        pressedPaint.setColor(Color.RED);
        pressedPaint.setStyle(Paint.Style.FILL_AND_STROKE);
        pressedPaint.setAlpha(128);

        textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        textPaint.setColor(Color.WHITE);
        textPaint.setTextSize(30);
        textPaint.setTextAlign(Paint.Align.CENTER);

        setLayoutByName(layoutName);
    }

    public void setLayoutByName(String layoutName) {
        currentLayoutName = layoutName;
        post(() -> {
            try {
                String className = "org.stjr.srb2.layout." + layoutName;
                Class<? extends Layout> layoutClass =
                        Class.forName(className).asSubclass(Layout.class);
                Layout newLayout = layoutClass.getDeclaredConstructor().newInstance();
                setLayout(newLayout);
            } catch (Exception e) {
                android.util.Log.e("MasterControls",
                        "Could not find or create layout: " + layoutName, e);
            }
        });
    }

    public void setControlsVisible(final boolean visible) {
        post(() -> setVisibility(visible ? VISIBLE : GONE));
    }

    public boolean getControlsVisible() {
        return getVisibility() == VISIBLE;
    }

    public String getLayoutName() {
        return currentLayoutName;
    }

    public void setLayout(Layout layout) {
        if (currentLayout != null) {
            currentLayout.releaseAll();
        }

        pointerOwners.clear();
        cameraId = -1;
        currentLayout = layout;
        invalidate();
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (currentLayout == null) return false;

        final int action = event.getActionMasked();
        final int width = getWidth();
        final int height = getHeight();

        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
            handlePointerDown(event, event.getActionIndex(), width, height);
        } else if (action == MotionEvent.ACTION_MOVE) {
            handlePointerMove(event, width, height);
        } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_POINTER_UP) {
            handlePointerUp(event, event.getActionIndex(), width, height);
        } else if (action == MotionEvent.ACTION_CANCEL) {
            cancelAllPointers(event, width, height);
        }

        invalidate();
        return true;
    }

    private void handlePointerDown(MotionEvent event, int index, int width, int height) {
        final int id = event.getPointerId(index);
        final float x = event.getX(index);
        final float y = event.getY(index);

        // The Lua hook gets first refusal, but is called only once for this pointer.
        if (SRB2Game.nativeOnTouchDown(id, x, y)) {
            pointerOwners.put(id, POINTER_HOOK);
            return;
        }

        if (currentLayout.handleTouch(event.getActionMasked(), x, y, id, width, height)) {
            pointerOwners.put(id, POINTER_CONTROLS);
            return;
        }

        // One unclaimed finger controls camera look. Additional unclaimed fingers
        // are ignored instead of stealing the active camera pointer.
        if (cameraId == -1) {
            cameraId = id;
            cameraX = x;
            cameraY = y;
            pointerOwners.put(id, POINTER_CAMERA);
        } else {
            pointerOwners.put(id, POINTER_IGNORED);
        }
    }

    private void handlePointerMove(MotionEvent event, int width, int height) {
        for (int i = 0; i < event.getPointerCount(); i++) {
            final int id = event.getPointerId(i);
            final float x = event.getX(i);
            final float y = event.getY(i);
            Integer owner = pointerOwners.get(id);

            if (owner == null) continue;

            if (owner == POINTER_CAMERA && id == cameraId) {
                float offsetX = x - cameraX;
                float offsetY = y - cameraY;
                SDLActivity.onNativeMouse(0, MotionEvent.ACTION_MOVE,
                        offsetX, offsetY, true);
                cameraX = x;
                cameraY = y;
            } else if (owner == POINTER_CONTROLS) {
                currentLayout.handleTouch(MotionEvent.ACTION_MOVE,
                        x, y, id, width, height);
            }
        }
    }

    private void handlePointerUp(MotionEvent event, int index, int width, int height) {
        final int id = event.getPointerId(index);
        final float x = event.getX(index);
        final float y = event.getY(index);
        Integer owner = pointerOwners.remove(id);

        if (owner == null) return;

        if (owner == POINTER_HOOK) {
            SRB2Game.nativeOnTouchUp(id, x, y);
        } else if (owner == POINTER_CONTROLS) {
            currentLayout.handleTouch(event.getActionMasked(), x, y, id, width, height);
        } else if (owner == POINTER_CAMERA && id == cameraId) {
            cameraId = -1;
        }
    }

    private void cancelAllPointers(MotionEvent event, int width, int height) {
        for (int i = 0; i < event.getPointerCount(); i++) {
            final int id = event.getPointerId(i);
            final float x = event.getX(i);
            final float y = event.getY(i);
            Integer owner = pointerOwners.get(id);

            if (owner == null) continue;

            if (owner == POINTER_HOOK) {
                SRB2Game.nativeOnTouchUp(id, x, y);
            } else if (owner == POINTER_CONTROLS) {
                currentLayout.handleTouch(MotionEvent.ACTION_CANCEL,
                        x, y, id, width, height);
            }
        }

        currentLayout.releaseAll();
        pointerOwners.clear();
        cameraId = -1;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (currentLayout != null) {
            currentLayout.draw(canvas, paint, pressedPaint, textPaint);
        }
    }
}
