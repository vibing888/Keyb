package lean.on;

import android.accessibilityservice.AccessibilityService;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.hardware.input.InputManager;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Floating button that switches external keyboards on/off.
 * Tap = toggle, drag = move, long-press = menu (Settings, Close).
 * Auto mode: touching the screen blocks the keyboard until a few seconds after the last touch,
 * or until a text box is tapped. Real typing done while blocked is kept in memory (see Typing)
 * and offered when a text box is tapped.
 * All looks come from SharedPreferences and update live. Everything runs on the main thread.
 */
public class Kb extends AccessibilityService
        implements SharedPreferences.OnSharedPreferenceChangeListener, InputManager.InputDeviceListener {
    static final int[] COLORS = {0xFFFFFFFF, 0xFF424242, 0xFF000000, 0xFF1E88E5, 0xFF43A047, 0xFFE53935, 0xFFFB8C00, 0xFF8E24AA};
    static final String[] SYMBOLS = {"\u2328", "K", ""};
    static final int DEF_ON = 0xFFFFFFFF, DEF_OFF = 0xFF424242, DEF_SIZE = 48, DEF_ALPHA = 100;

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("s", MODE_PRIVATE); }

    private final GradientDrawable bg = new GradientDrawable();
    private final Handler h = new Handler(Looper.getMainLooper());
    private final Runnable longPress = this::showMenu;
    private final Typing typing = new Typing();
    private final Runnable autoEnd = () -> { auto = false; paint(); };
    private final Runnable expire = typing::clear;              // forget typing after 2 minutes
    private final Runnable askTimeout = () -> { closeAsk(); typing.clear(); };
    private SharedPreferences p;
    private WindowManager wm;
    private InputManager im;
    private WindowManager.LayoutParams lp;
    private TextView btn;
    private View menu, ask;
    private boolean on, auto, shown, dragged, longed, autoOff, keep, menuOn;
    private int grace;
    private int slop, sx, sy;
    private float rx, ry;

    @Override protected void onServiceConnected() {
        p = prefs(this);
        wm = getSystemService(WindowManager.class);
        slop = ViewConfiguration.get(this).getScaledTouchSlop();
        on = p.getBoolean("on", true);
        lp = overlay(0, 0);
        lp.flags |= WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH; // a ping on every touch elsewhere
        bg.setShape(GradientDrawable.OVAL);
        btn = new TextView(this);
        btn.setGravity(Gravity.CENTER);
        btn.setBackground(bg);
        btn.setOnTouchListener(this::onTouch);
        p.registerOnSharedPreferenceChangeListener(this);
        im = getSystemService(InputManager.class);
        im.registerInputDeviceListener(this, h); // keyboard plugged in or out (USB or Bluetooth)
        apply();
    }

    /** Swallow physical keyboard presses while blocked, feeding them to the typing detector. Hot path. */
    @Override protected boolean onKeyEvent(KeyEvent e) {
        InputDevice d = e.getDevice();
        if (!isKeyboard(d)) return false;
        int code = e.getKeyCode();
        boolean mod = KeyEvent.isModifierKey(code);
        if (e.getAction() == KeyEvent.ACTION_UP) { // never swallow a release: no stuck keys
            if (keep && !mod) typing.up();
            return false;
        }
        if (on && !auto) return false;
        if (keep && !mod) {
            typing.down(e.getEventTime(), e.getRepeatCount(), code == KeyEvent.KEYCODE_DEL, e.getUnicodeChar());
            h.removeCallbacks(expire);
            h.postDelayed(expire, 120_000);
        }
        return true;
    }

    /** A text box was tapped or focused: give the keyboard back and offer the saved typing. */
    @Override public void onAccessibilityEvent(AccessibilityEvent e) {
        if (!shown) return;
        AccessibilityNodeInfo n = e.getSource();
        if (n == null || !n.isEditable()) return;
        stopAuto();
        if (keep && !n.isPassword()) offer(n);
    }

    @Override public void onSharedPreferenceChanged(SharedPreferences sp, String key) {
        if (!"on".equals(key)) apply(); // "on" is only written by us
    }

    /** Reads every setting into the button, then adds, updates or removes it. */
    private void apply() {
        if (p.getBoolean("hidden", false) || (p.getBoolean("plug", true) && !keyboardConnected())) {
            setOn(true); // never leave the keyboard blocked behind a hidden button
            stopAuto();
            closeAsk();
            typing.clear();
            closeMenu();
            if (shown) { wm.removeView(btn); shown = false; }
            return;
        }
        menuOn = p.getBoolean("menu", true);
        if (!menuOn) closeMenu();
        autoOff = p.getBoolean("auto", true);
        grace = p.getInt("grace", 3) * 1000;
        keep = p.getBoolean("keep", true);
        if (!keep) typing.clear();
        if (!autoOff) stopAuto();
        lp.width = lp.height = dp(p.getInt("size", DEF_SIZE));
        lp.alpha = p.getInt("alpha", DEF_ALPHA) / 100f;
        lp.x = p.getInt("x", 0);
        lp.y = p.getInt("y", dp(200));
        bg.setStroke(dp(1), 0x809E9E9E);
        btn.setText(SYMBOLS[p.getInt("sym", 0)]);
        btn.setTextSize(TypedValue.COMPLEX_UNIT_PX, lp.width * 0.45f);
        paint();
        if (shown) wm.updateViewLayout(btn, lp);
        else { wm.addView(btn, lp); shown = true; }
    }

    private static boolean isKeyboard(InputDevice d) {
        return d != null && !d.isVirtual() && d.getKeyboardType() == InputDevice.KEYBOARD_TYPE_ALPHABETIC
                && (Build.VERSION.SDK_INT < 29 || d.isExternal()); // USB or Bluetooth, never a built-in device
    }

    private static boolean keyboardConnected() {
        for (int id : InputDevice.getDeviceIds()) if (isKeyboard(InputDevice.getDevice(id))) return true;
        return false;
    }

    /** Keyboard plugged in: show the button again (even after Close). */
    @Override public void onInputDeviceAdded(int id) {
        if (p.getBoolean("plug", true) && isKeyboard(InputDevice.getDevice(id)) && p.getBoolean("hidden", false))
            p.edit().putBoolean("hidden", false).apply(); // triggers apply()
        else apply();
    }

    @Override public void onInputDeviceRemoved(int id) { apply(); }
    @Override public void onInputDeviceChanged(int id) { apply(); }

    private void paint() {
        boolean live = on && !auto;
        int c = live ? p.getInt("cOn", DEF_ON) : p.getInt("cOff", DEF_OFF);
        bg.setColor(c);
        btn.setTextColor(ink(c));
        btn.setContentDescription(live ? "Keyboard on" : "Keyboard off");
    }

    /** Dark or white symbol, whichever is readable on colour c. */
    static int ink(int c) {
        int lum = (299 * Color.red(c) + 587 * Color.green(c) + 114 * Color.blue(c)) / 1000;
        return lum > 150 ? 0xFF303030 : 0xFFFFFFFF;
    }

    private void setOn(boolean v) {
        if (on == v) return;
        on = v;
        p.edit().putBoolean("on", v).apply();
    }

    private boolean onTouch(View v, MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                sx = lp.x; sy = lp.y; rx = e.getRawX(); ry = e.getRawY();
                dragged = longed = false;
                if (menuOn) h.postDelayed(longPress, ViewConfiguration.getLongPressTimeout());
                return true;
            case MotionEvent.ACTION_MOVE:
                int dx = (int) (e.getRawX() - rx), dy = (int) (e.getRawY() - ry);
                if (longed || (!dragged && Math.abs(dx) + Math.abs(dy) < slop)) return true;
                h.removeCallbacks(longPress);
                dragged = true;
                lp.x = sx + dx; lp.y = sy + dy;
                wm.updateViewLayout(btn, lp);
                return true;
            case MotionEvent.ACTION_UP:
                h.removeCallbacks(longPress);
                if (dragged) save();
                else if (!longed) toggle();
                return true;
            case MotionEvent.ACTION_CANCEL:
                h.removeCallbacks(longPress);
                return true;
            case MotionEvent.ACTION_OUTSIDE:
                touched();
                return false;
        }
        return false;
    }

    /** The screen was touched somewhere else: block until `grace` ms after the last touch. */
    private void touched() {
        if (!autoOff || !on) return;
        h.removeCallbacks(autoEnd);
        h.postDelayed(autoEnd, grace);
        if (!auto) { auto = true; paint(); }
    }

    private void stopAuto() {
        h.removeCallbacks(autoEnd);
        if (auto) { auto = false; paint(); }
    }

    /** Ask whether to type the saved text into text box n. */
    private void offer(AccessibilityNodeInfo n) {
        String s = typing.peek();
        if (s.isEmpty()) return;
        closeAsk();
        LinearLayout a = new LinearLayout(this);
        a.setOrientation(LinearLayout.VERTICAL);
        a.setBackground(card());
        TextView t = new TextView(this);
        t.setText("Type what you wrote while the keyboard was off?\n\u201c"
                + (s.length() > 60 ? "\u2026" + s.substring(s.length() - 60) : s) + "\u201d");
        t.setTextColor(0xFFFFFFFF);
        t.setTextSize(14);
        t.setPadding(dp(20), dp(14), dp(20), 0);
        a.addView(t);
        LinearLayout row = new LinearLayout(this);
        row.addView(item("Type it", () -> { insert(n, typing.peek()); typing.clear(); }));
        row.addView(item("Discard", typing::clear));
        a.addView(row);
        WindowManager.LayoutParams al = overlay(WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT);
        al.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        al.y = dp(48);
        wm.addView(a, al);
        ask = a;
        h.postDelayed(askTimeout, 15_000);
    }

    /** Put s into text box n at its cursor. */
    private static void insert(AccessibilityNodeInfo n, String s) {
        if (s.isEmpty() || !n.refresh()) return;
        CharSequence cur = n.getText();
        if (cur == null || (Build.VERSION.SDK_INT >= 26 && n.isShowingHintText())) cur = "";
        int len = cur.length(), st = n.getTextSelectionStart(), en = n.getTextSelectionEnd();
        if (st < 0 || st > len) st = len;
        if (en < st || en > len) en = st;
        Bundle b = new Bundle();
        b.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,
                cur.subSequence(0, st) + s + cur.subSequence(en, len));
        if (!n.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, b)) return;
        Bundle c = new Bundle();
        c.putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT, st + s.length());
        c.putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_END_INT, st + s.length());
        n.performAction(AccessibilityNodeInfo.ACTION_SET_SELECTION, c);
    }

    private void closeAsk() {
        h.removeCallbacks(askTimeout);
        if (ask != null) { wm.removeView(ask); ask = null; }
    }

    private GradientDrawable card() {
        GradientDrawable d = new GradientDrawable();
        d.setColor(0xF2303030);
        d.setCornerRadius(dp(12));
        return d;
    }

    private void toggle() {
        setOn(!on);
        paint();
        if (p.getBoolean("haptic", true)) btn.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
    }

    /** Store the dropped position, snapped to the nearest side edge if enabled. */
    private void save() {
        if (p.getBoolean("snap", true)) {
            int w = getResources().getDisplayMetrics().widthPixels;
            lp.x = lp.x + lp.width / 2 < w / 2 ? 0 : w - lp.width;
        }
        p.edit().putInt("x", lp.x).putInt("y", lp.y).apply(); // triggers apply() -> moves the button
    }

    private void showMenu() {
        longed = true;
        btn.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        if (menu != null) return;

        LinearLayout m = new LinearLayout(this);
        m.setOrientation(LinearLayout.VERTICAL);
        m.setBackground(card());
        m.addView(item("Settings", () -> startActivity(
                new Intent(this, Prefs.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))));
        m.addView(item("Close", () -> p.edit().putBoolean("hidden", true).apply()));
        m.setOnTouchListener((v, e) -> {
            if (e.getActionMasked() == MotionEvent.ACTION_OUTSIDE) closeMenu();
            return false;
        });

        WindowManager.LayoutParams ml = overlay(WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT);
        ml.flags |= WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH;
        int w = getResources().getDisplayMetrics().widthPixels;
        boolean left = lp.x + lp.width / 2 < w / 2; // open toward the middle of the screen
        ml.gravity = Gravity.TOP | (left ? Gravity.LEFT : Gravity.RIGHT);
        ml.x = left ? lp.x + lp.width + dp(8) : w - lp.x + dp(8);
        ml.y = lp.y;
        wm.addView(m, ml);
        menu = m;
    }

    private TextView item(String text, Runnable action) {
        TextView v = new TextView(this);
        v.setText(text);
        v.setTextColor(0xFFFFFFFF);
        v.setTextSize(16);
        v.setPadding(dp(20), dp(12), dp(32), dp(12));
        v.setOnClickListener(x -> { closeMenu(); closeAsk(); action.run(); });
        return v;
    }

    private void closeMenu() {
        if (menu != null) { wm.removeView(menu); menu = null; }
    }

    private static WindowManager.LayoutParams overlay(int w, int h) {
        WindowManager.LayoutParams l = new WindowManager.LayoutParams(w, h,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT);
        l.gravity = Gravity.TOP | Gravity.LEFT;
        return l;
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    @Override public void onDestroy() {
        h.removeCallbacksAndMessages(null);
        typing.clear();
        closeAsk();
        if (im != null) im.unregisterInputDeviceListener(this);
        if (p != null) p.unregisterOnSharedPreferenceChangeListener(this);
        closeMenu();
        if (shown) wm.removeView(btn);
        super.onDestroy();
    }

    @Override public void onInterrupt() {}
}
