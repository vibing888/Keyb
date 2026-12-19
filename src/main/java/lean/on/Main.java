package lean.on;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;

/**
 * Launcher icon. Service off: open Accessibility settings to enable it.
 * Button closed: bring it back. Button showing: open LeanOn settings.
 */
public class Main extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        String enabled = Settings.Secure.getString(getContentResolver(),
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        if (enabled == null || !enabled.contains(getPackageName() + "/")) {
            startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
        } else if (Kb.prefs(this).getBoolean("hidden", false)) {
            Kb.prefs(this).edit().putBoolean("hidden", false).apply();
        } else {
            startActivity(new Intent(this, Prefs.class));
        }
        finish();
    }
}
