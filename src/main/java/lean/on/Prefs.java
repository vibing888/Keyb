package lean.on;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.View;
import android.util.TypedValue;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;

/** Settings screen, built in code (no layouts). Every change is saved at once and shows live on the button. */
public class Prefs extends Activity {
    private SharedPreferences p;
    private LinearLayout col;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        p = Kb.prefs(this);
        col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(20), dp(8), dp(20), dp(24));
        ScrollView s = new ScrollView(this);
        s.setId(1); // keeps scroll position when recreated
        s.setFitsSystemWindows(true);
        s.addView(col);
        setContentView(s);

        head("Features (switch any off)");
        toggle("plug", "Show button only while a keyboard is connected (appears when you plug one in)");
        toggle("menu", "Long-press menu (Settings, Close)");
        toggle("auto", "Auto-off: turn keyboard off while touching the screen");
        head("Turn keyboard back on after");
        slider("grace", 1, 10, 3, " s");
        toggle("keep", "Keep real typing done while off, offer it when I tap a text box");
        toggle("snap", "Snap to screen edge after moving");
        toggle("haptic", "Vibrate when tapped");
        head("Colour when keyboard is ON");
        colors("cOn", Kb.DEF_ON);
        head("Colour when keyboard is OFF");
        colors("cOff", Kb.DEF_OFF);
        head("Symbol");
        choice("sym", "\u2328", "K", "None");
        head("Button size");
        resize();
        head("Opacity");
        slider("alpha", 30, 100, Kb.DEF_ALPHA, " %");
        head("Reset");
        button("Reset position", () -> p.edit().remove("x").remove("y").apply());
        button("Reset to basic on/off switch", () -> {
            // Basic = white/dark grey button, default size and symbol, every new feature off.
            // Keeps the button's position and current on/off state.
            p.edit().remove("cOn").remove("cOff").remove("sym").remove("size").remove("alpha").remove("grace")
                    .putBoolean("plug", false).putBoolean("menu", false).putBoolean("auto", false).putBoolean("keep", false)
                    .putBoolean("snap", false).putBoolean("haptic", false).apply();
            recreate();
        });
        TextView note = text("Only physical keyboards are blocked. Settings also open from the LeanOn Test app icon. "
                + "\"Close\" in the long-press menu hides the button and turns the keyboard back on; "
                + "open LeanOn Test to bring it back. "
                + "Kept typing stays in memory only, is never saved or sent, is never offered in password boxes, "
                + "and is forgotten after 2 minutes.", 13);
        note.setPadding(0, dp(24), 0, 0);
        note.setAlpha(0.6f);
    }

    private void button(String t, Runnable r) {
        Button b = new Button(this);
        b.setText(t);
        b.setOnClickListener(v -> r.run());
        col.addView(b);
    }

    private TextView text(String t, float size) {
        TextView v = new TextView(this);
        v.setText(t);
        v.setTextSize(size);
        col.addView(v);
        return v;
    }

    private void head(String t) {
        TextView v = text(t, 14);
        v.setPadding(0, dp(20), 0, dp(8));
        v.setAlpha(0.7f);
    }

    private void colors(String key, int def) {
        LinearLayout row = new LinearLayout(this);
        int sel = p.getInt(key, def);
        for (int c : Kb.COLORS) {
            GradientDrawable d = new GradientDrawable();
            d.setColor(c);
            d.setCornerRadius(dp(8));
            d.setStroke(dp(c == sel ? 3 : 1), c == sel ? 0xFF2196F3 : 0x809E9E9E);
            View v = new View(this);
            v.setBackground(d);
            v.setOnClickListener(x -> { p.edit().putInt(key, c).apply(); recreate(); });
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(0, dp(36), 1);
            l.setMargins(dp(3), 0, dp(3), 0);
            row.addView(v, l);
        }
        col.addView(row);
    }

    /** Resize row: [-] live preview of the button [+], plus a slider. All stay in step. */
    private void resize() {
        int min = 32, max = 80;
        LinearLayout row = new LinearLayout(this);
        row.setGravity(android.view.Gravity.CENTER);
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(p.getInt("cOn", Kb.DEF_ON));
        d.setStroke(dp(1), 0x809E9E9E);
        TextView dot = new TextView(this);
        dot.setGravity(android.view.Gravity.CENTER);
        dot.setText(Kb.SYMBOLS[p.getInt("sym", 0)]);
        dot.setTextColor(Kb.ink(p.getInt("cOn", Kb.DEF_ON)));
        dot.setBackground(d);
        FrameLayout box = new FrameLayout(this); // fixed space so the row doesn't jump
        box.addView(dot, new FrameLayout.LayoutParams(0, 0, android.view.Gravity.CENTER));
        Button minus = new Button(this), plus = new Button(this);
        minus.setText("\u2212");
        plus.setText("+");
        minus.setTextSize(22);
        plus.setTextSize(22);
        row.addView(minus, new LinearLayout.LayoutParams(dp(64), dp(56)));
        row.addView(box, new LinearLayout.LayoutParams(dp(max + 24), dp(max + 8)));
        row.addView(plus, new LinearLayout.LayoutParams(dp(64), dp(56)));
        col.addView(row);
        SeekBar s = new SeekBar(this);
        s.setMax(max - min);
        s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar b, int v, boolean user) {
                int px = dp(v + min);
                FrameLayout.LayoutParams l = (FrameLayout.LayoutParams) dot.getLayoutParams();
                l.width = l.height = px;
                dot.setLayoutParams(l);
                dot.setTextSize(TypedValue.COMPLEX_UNIT_PX, px * 0.45f);
                p.edit().putInt("size", v + min).apply();
            }
            @Override public void onStartTrackingTouch(SeekBar b) {}
            @Override public void onStopTrackingTouch(SeekBar b) {}
        });
        s.setProgress(p.getInt("size", Kb.DEF_SIZE) - min);
        if (s.getProgress() == 0) s.setProgress(1); // force first draw
        s.setProgress(p.getInt("size", Kb.DEF_SIZE) - min);
        minus.setOnClickListener(v -> s.setProgress(s.getProgress() - 4));
        plus.setOnClickListener(v -> s.setProgress(s.getProgress() + 4));
        col.addView(s);
    }

    private void choice(String key, String... opts) {
        RadioGroup g = new RadioGroup(this);
        g.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < opts.length; i++) {
            RadioButton r = new RadioButton(this);
            r.setId(100 + i);
            r.setText(opts[i]);
            r.setTextSize(18);
            r.setPadding(0, 0, dp(20), 0);
            g.addView(r);
        }
        g.check(100 + p.getInt(key, 0));
        g.setOnCheckedChangeListener((gr, id) -> p.edit().putInt(key, id - 100).apply());
        col.addView(g);
    }

    private void slider(String key, int min, int max, int def, String unit) {
        TextView label = text(p.getInt(key, def) + unit, 14);
        SeekBar s = new SeekBar(this);
        s.setMax(max - min);
        s.setProgress(p.getInt(key, def) - min);
        s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar b, int v, boolean user) {
                label.setText((v + min) + unit);
                p.edit().putInt(key, v + min).apply();
            }
            @Override public void onStartTrackingTouch(SeekBar b) {}
            @Override public void onStopTrackingTouch(SeekBar b) {}
        });
        col.addView(s);
    }

    private void toggle(String key, String t) {
        Switch s = new Switch(this);
        s.setText(t);
        s.setTextSize(16);
        s.setPadding(0, dp(12), 0, dp(12));
        s.setChecked(p.getBoolean(key, true));
        s.setOnCheckedChangeListener((v, c) -> p.edit().putBoolean(key, c).apply());
        col.addView(s);
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
}
