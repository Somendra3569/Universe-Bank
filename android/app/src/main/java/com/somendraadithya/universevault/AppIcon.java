package com.somendraadithya.universevault;

import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;

import java.util.Arrays;
import java.util.List;

/** The launcher icon, in the theme colour the person chose. */
final class AppIcon {
    private static final List<String> COLOURS = Arrays.asList("sunset", "ruby", "rose", 
            "amethyst", "sapphire", "aqua", "emerald", 
            "lime", "gold", "pearl");

    private AppIcon() {}

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("icon", Context.MODE_PRIVATE);
    }

    static void choose(Context c, String colour) {
        if (COLOURS.contains(colour)) prefs(c).edit().putString("colour", colour).apply();
    }

    /** Switches the icon. Called when the app is left, as some launchers close it on a switch. */
    static void apply(Context c) {
        String wanted = prefs(c).getString("colour", "sunset");
        set(c, wanted, true);       // first, so there is always one icon
        for (String colour : COLOURS) {
            if (!colour.equals(wanted)) set(c, colour, false);
        }
    }

    private static void set(Context c, String colour, boolean on) {
        PackageManager pm = c.getPackageManager();
        ComponentName icon = new ComponentName(c, "com.somendraadithya.universevault.Icon"
                + Character.toUpperCase(colour.charAt(0)) + colour.substring(1));
        int now = pm.getComponentEnabledSetting(icon);
        boolean isOn = now == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT
                ? colour.equals("sunset") : now == PackageManager.COMPONENT_ENABLED_STATE_ENABLED;
        if (isOn == on) return;
        pm.setComponentEnabledSetting(icon, on ? PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                : PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP);
    }
}
