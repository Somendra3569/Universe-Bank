package com.somendraadithya.infinitymoney;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.util.Base64;
import android.widget.RemoteViews;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.Calendar;

/**
 * The home screen widgets. The page draws them, in the person's theme and with their own
 * words and balance, and hands the pictures over here. A widget shows one picture with
 * invisible buttons on top, each leading to a place in the app.
 */
public class Widgets extends AppWidgetProvider {
    private static final int[] ZONES = {R.id.z0, R.id.z1, R.id.z2, R.id.z3, R.id.z4, R.id.z5};

    private static final class Kind {
        final String id;
        final Class<?> provider;
        final int layout, sample, wide, high;
        final boolean free;
        final String[] zones;       // where a tap on zone 0, 1, 2 … leads

        Kind(String id, Class<?> provider, int layout, int sample, int wide, int high,
                boolean free, String zones) {
            this.id = id;
            this.provider = provider;
            this.layout = layout;
            this.sample = sample;
            this.wide = wide;
            this.high = high;
            this.free = free;
            this.zones = zones.split(" ");
        }
    }

    private static final Kind[] KINDS = {
        new Kind("balance", AtBalance.class, R.layout.w_one, R.drawable.wp_balance, 2, 2, true, "home"),
        new Kind("gratitude", AtGratitude.class, R.layout.w_one, R.drawable.wp_gratitude, 2, 2, true, "gratitude"),
        new Kind("words", AtWords.class, R.layout.w_one, R.drawable.wp_words, 4, 2, true, "words"),
        new Kind("card", AtCard.class, R.layout.w_card, R.drawable.wp_card, 4, 2, false, "home pay receive"),
        new Kind("flow", AtFlow.class, R.layout.w_one, R.drawable.wp_flow, 4, 2, false, "claim"),
        new Kind("pay", AtPay.class, R.layout.w_three, R.drawable.wp_pay, 4, 1, false, "home pay receive"),
        new Kind("world", AtWorld.class, R.layout.w_one, R.drawable.wp_world, 4, 2, false, "home"),
        new Kind("garden", AtGarden.class, R.layout.w_one, R.drawable.wp_garden, 2, 2, false, "vault"),
        new Kind("music", AtMusic.class, R.layout.w_one, R.drawable.wp_music, 2, 2, false, "music"),
        new Kind("mornings", AtMornings.class, R.layout.w_one, R.drawable.wp_mornings, 4, 2, false, "guide"),
        new Kind("breathe", AtBreathe.class, R.layout.w_one, R.drawable.wp_breathe, 2, 2, false, "breathe"),
        new Kind("vision", AtVision.class, R.layout.w_one, R.drawable.wp_vision, 2, 2, false, "vision"),
        new Kind("weather", AtWeather.class, R.layout.w_six, R.drawable.wp_weather, 4, 1, false, "mood-sunny mood-breezy mood-cloudy mood-foggy mood-windy mood-stormy"),
        new Kind("all", AtEverything.class, R.layout.w_all, R.drawable.wp_all, 4, 4, false, "home pay receive gratitude breathe guide"),
    };

    private final Kind kind;

    Widgets(String id) {
        kind = find(id);
    }

    public static final class AtBalance extends Widgets {
        public AtBalance() { super("balance"); }
    }

    public static final class AtGratitude extends Widgets {
        public AtGratitude() { super("gratitude"); }
    }

    public static final class AtWords extends Widgets {
        public AtWords() { super("words"); }
    }

    public static final class AtCard extends Widgets {
        public AtCard() { super("card"); }
    }

    public static final class AtFlow extends Widgets {
        public AtFlow() { super("flow"); }
    }

    public static final class AtPay extends Widgets {
        public AtPay() { super("pay"); }
    }

    public static final class AtWorld extends Widgets {
        public AtWorld() { super("world"); }
    }

    public static final class AtGarden extends Widgets {
        public AtGarden() { super("garden"); }
    }

    public static final class AtMusic extends Widgets {
        public AtMusic() { super("music"); }
    }

    public static final class AtMornings extends Widgets {
        public AtMornings() { super("mornings"); }
    }

    public static final class AtBreathe extends Widgets {
        public AtBreathe() { super("breathe"); }
    }

    public static final class AtVision extends Widgets {
        public AtVision() { super("vision"); }
    }

    public static final class AtWeather extends Widgets {
        public AtWeather() { super("weather"); }
    }

    public static final class AtEverything extends Widgets {
        public AtEverything() { super("all"); }
    }

    private static Kind find(String id) {
        for (Kind k : KINDS) if (k.id.equals(id)) return k;
        throw new IllegalArgumentException(id);
    }

    private static int[] placed(Context c, Kind k) {
        return AppWidgetManager.getInstance(c).getAppWidgetIds(new ComponentName(c, k.provider));
    }

    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        for (int id : ids) show(c, m, kind, id);
        MainActivity.drawWidgets();
        Abundance.keepGoing(c);
    }

    @Override
    public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, Bundle options) {
        show(c, m, kind, id);
        MainActivity.drawWidgets();
    }

    @Override
    public void onDeleted(Context c, int[] ids) {
        for (int id : ids) {
            for (int i = 0; i < 6; i++) file(c, "w" + id, i).delete();
            prefs(c).edit().remove("w" + id).apply();
        }
    }

    static void refresh(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        for (Kind k : KINDS) for (int id : placed(c, k)) show(c, m, k, id);
    }

    // ---- pictures

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("widgets", Context.MODE_PRIVATE);
    }

    private static File file(Context c, String key, int i) {
        return new File(new File(c.getFilesDir(), "widgets"), key + "-" + i + ".webp");
    }

    /**
     * What the page should draw: every placed widget in its own size, and with all also one
     * of each kind, so a widget added later has its picture straight away.
     */
    static String wanted(Context c, boolean all) {
        JSONArray list = new JSONArray();
        float density = Math.min(3f, c.getResources().getDisplayMetrics().density);
        try {
            for (Kind k : KINDS) {
                int w = k.wide * 85, h = k.high == 1 ? 82 : k.high * 88;
                if (all) list.put(want("k" + k.id, k, w, h, density));
                for (int id : placed(c, k)) {
                    Bundle o = AppWidgetManager.getInstance(c).getAppWidgetOptions(id);
                    int ow = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH);
                    int oh = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT);
                    list.put(want("w" + id, k, ow > 40 ? ow : w, oh > 40 ? oh : h, density));
                }
            }
        } catch (JSONException e) {
            // numbers and plain strings only: cannot happen
        }
        return list.toString();
    }

    private static JSONObject want(String key, Kind k, int w, int h, float density)
            throws JSONException {
        return new JSONObject().put("k", key).put("id", k.id)
                .put("w", w).put("h", h).put("d", density);
    }

    static void put(Context c, String key, int count, int i, String picture) {
        if (!key.matches("[a-z0-9]+") || i < 0 || i > 5) return;
        File f = file(c, key, i);
        f.getParentFile().mkdirs();
        try (FileOutputStream out = new FileOutputStream(f)) {
            out.write(Base64.decode(picture, Base64.DEFAULT));
        } catch (IOException e) {
            return;
        }
        prefs(c).edit().putInt(key, count).putInt("day", day()).apply();
    }

    private static int day() {
        Calendar d = Calendar.getInstance();
        return d.get(Calendar.YEAR) * 1000 + d.get(Calendar.DAY_OF_YEAR);
    }

    /** Some widgets have several pictures: new words every four hours, news, a new day. */
    private static int which(Context c, Kind k, int count) {
        if (count < 2) return 0;
        switch (k.id) {
            case "flow": return Abundance.isWaiting(c) ? 1 : 0;
            case "gratitude": return prefs(c).getInt("day", 0) == day() ? 1 : 0;
            default:
                Calendar now = Calendar.getInstance();
                return (now.get(Calendar.DAY_OF_YEAR) * 6 + now.get(Calendar.HOUR_OF_DAY) / 4) % count;
        }
    }

    private static Bitmap picture(Context c, Kind k, String key) {
        int count = prefs(c).getInt(key, 0);
        return count == 0 ? null
                : BitmapFactory.decodeFile(file(c, key, which(c, k, count)).getPath());
    }

    private static void show(Context c, AppWidgetManager m, Kind k, int id) {
        RemoteViews v = new RemoteViews(c.getPackageName(), k.layout);
        Bitmap b = picture(c, k, "w" + id);
        if (b == null) b = picture(c, k, "k" + k.id);
        if (b != null) v.setImageViewBitmap(R.id.picture, b);
        else v.setImageViewResource(R.id.picture, k.sample);
        boolean locked = !k.free && !Pro.isOwned(c);
        for (int i = 0; i < k.zones.length; i++) {
            String place = locked ? "pro" : k.zones[i];
            Intent open = new Intent(c, MainActivity.class).setData(Uri.parse("place:" + place))
                    .putExtra("open", place).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            v.setOnClickPendingIntent(ZONES[i], PendingIntent.getActivity(c, 3, open,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        }
        m.updateAppWidget(id, v);
    }

    /** Asks the launcher to add one; false when this launcher cannot. */
    static boolean add(Context c, String id) {
        if (Build.VERSION.SDK_INT < 26) return false;
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        return m.isRequestPinAppWidgetSupported()
                && m.requestPinAppWidget(new ComponentName(c, find(id).provider), null, null);
    }
}
