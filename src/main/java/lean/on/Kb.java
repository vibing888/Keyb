package lean.on;

import android.accessibilityservice.AccessibilityService;
import android.content.SharedPreferences;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.widget.TextView;

/** Floating button that switches external keyboards on/off. Everything runs on the main thread. */
public class Kb extends AccessibilityService {
    private static final int WHITE = 0xFFFFFFFF, GREY = 0xFF424242;

    private boolean on;
    private SharedPreferences prefs;
    private WindowManager wm;
    private WindowManager.LayoutParams lp;
    private TextView btn;
    private final GradientDrawable bg = new GradientDrawable();
    private int slop, sx, sy;
    private float rx, ry;
    private boolean dragged;

    @Override protected void onServiceConnected() {
        prefs = getSharedPreferences("s", MODE_PRIVATE);
        on = prefs.getBoolean("on", true);
        slop = ViewConfiguration.get(this).getScaledTouchSlop();
        wm = getSystemService(WindowManager.class);

        int px = (int) (48 * getResources().getDisplayMetrics().density);
        lp = new WindowManager.LayoutParams(px, px,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.START;
        lp.x = prefs.getInt("x", 0);
        lp.y = prefs.getInt("y", px * 4);

        bg.setShape(GradientDrawable.OVAL);
        bg.setStroke(2, 0xFF9E9E9E); // keeps the white button visible on white pages
        btn = new TextView(this);
        btn.setText("\u2328");
        btn.setTextSize(22);
        btn.setGravity(Gravity.CENTER);
        btn.setBackground(bg);
        btn.setOnTouchListener(this::onTouch);
        paint();
        wm.addView(btn, lp);
    }

    /** Swallow keys from physical alphabetic keyboards while switched off. Hot path: no allocation. */
    @Override protected boolean onKeyEvent(KeyEvent e) {
        if (on) return false;
        InputDevice d = e.getDevice();
        return d != null && !d.isVirtual()
                && d.getKeyboardType() == InputDevice.KEYBOARD_TYPE_ALPHABETIC;
    }

    private boolean onTouch(View v, MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                sx = lp.x; sy = lp.y; rx = e.getRawX(); ry = e.getRawY(); dragged = false;
                return true;
            case MotionEvent.ACTION_MOVE:
                int dx = (int) (e.getRawX() - rx), dy = (int) (e.getRawY() - ry);
                if (!dragged && Math.abs(dx) + Math.abs(dy) < slop) return true;
                dragged = true;
                lp.x = sx + dx; lp.y = sy + dy;
                wm.updateViewLayout(btn, lp);
                return true;
            case MotionEvent.ACTION_UP:
                if (dragged) prefs.edit().putInt("x", lp.x).putInt("y", lp.y).apply();
                else { on = !on; prefs.edit().putBoolean("on", on).apply(); paint(); }
                return true;
        }
        return false;
    }

    private void paint() {
        bg.setColor(on ? WHITE : GREY);      // white = keyboard ON, dark grey = OFF
        btn.setTextColor(on ? GREY : WHITE);
        btn.setContentDescription(on ? "Keyboard on" : "Keyboard off");
    }

    @Override public void onDestroy() {
        if (btn != null) wm.removeView(btn);
        super.onDestroy();
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent e) {}
    @Override public void onInterrupt() {}
}
