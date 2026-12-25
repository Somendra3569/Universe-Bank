package com.somendraadithya.infinitymoney;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.net.Uri;
import android.os.Build;
import android.os.PowerManager;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.text.NumberFormat;
import java.util.Calendar;
import java.util.Locale;
import java.util.Random;

/**
 * The hourly make-believe arrivals. Each one is shown as a notification and
 * queued, so the app offers exactly the same amount when it is opened.
 */
final class Abundance {
    private static final long HOUR = 60 * 60 * 1000L;
    private static final int MAX_WAITING = 12;
    private static final String DAY = "abundance_coins";   // a channel keeps its first sound for good
    private static final String NIGHT = "abundance_night";

    // code, name, symbol: the same wallets as in index.html
    private static final String[][] CASH = {
        {"USD", "US Dollar", "$"}, {"EUR", "Euro", "€"}, {"GBP", "British Pound", "£"},
        {"INR", "Indian Rupee", "₹"}, {"AED", "UAE Dirham", "AED "},
        {"SGD", "Singapore Dollar", "S$"}, {"AUD", "Australian Dollar", "A$"},
    };
    // form, title: the same as in index.html
    private static final String[][] ASSETS = {
        {"stocks", "Abundance from stocks"}, {"shares", "Abundance from shares"},
        {"equity", "Abundance from your business"}, {"bonds", "Abundance from savings"},
        {"gold", "A golden blessing"}, {"silver", "A silver blessing"},
    };

    private Abundance() {}

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("abundance", Context.MODE_PRIVATE);
    }

    private static NotificationManager notifier(Context c) {
        return (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
    }

    static boolean isOn(Context c) {
        return prefs(c).getBoolean("on", false);
    }

    /** new (never asked), on, off, or blocked (on here, but Android refuses). */
    static String state(Context c) {
        if (!prefs(c).contains("on")) return "new";
        if (!isOn(c)) return "off";
        return notifier(c).areNotificationsEnabled() ? "on" : "blocked";
    }

    static void setOn(Context c, boolean on) {
        prefs(c).edit().putBoolean("on", on).apply();
        if (on) {
            scheduleNext(c);
            Heartbeat.start(c);
        } else {
            Heartbeat.stop(c);
            alarms(c).cancel(alarm(c, 0));
            alarms(c).cancel(alarm(c, 1));
        }
    }

    /** For the health check in Settings. */
    static String health(Context c) {
        boolean muted = false;
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel day = notifier(c).getNotificationChannel(DAY);
            muted = day != null && day.getImportance() == NotificationManager.IMPORTANCE_NONE;
        }
        PowerManager power = (PowerManager) c.getSystemService(Context.POWER_SERVICE);
        try {
            return new JSONObject().put("last", prefs(c).getLong("last", 0))
                    .put("next", prefs(c).getLong("nextAt", 0)).put("muted", muted)
                    .put("free", power.isIgnoringBatteryOptimizations(c.getPackageName()))
                    .put("maker", Build.MANUFACTURER).toString();
        } catch (JSONException e) {
            return "{}";
        }
    }

    private static AlarmManager alarms(Context c) {
        return (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
    }

    private static PendingIntent alarm(Context c, int request) {
        return PendingIntent.getBroadcast(c, request, new Intent(c, AbundanceReceiver.class),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    /**
     * Sets two normal alarms for the same hour; the first to fire replaces both.
     * One comes within ten minutes while the phone is in use. The other may be
     * later, but also comes while the phone is in deep sleep.
     */
    static void scheduleNext(Context c) {
        long now = System.currentTimeMillis();
        long at = prefs(c).getLong("nextAt", 0) + HOUR;     // keep to the same minute
        if (at < now + HOUR / 2 || at > now + HOUR) at = now + HOUR;
        prefs(c).edit().putLong("nextAt", at).commit();
        setAlarms(c, at);
    }

    /**
     * Puts the alarms back without moving their time. Phones drop them on a restart, and
     * many also when the app is swiped away or put to sleep by the battery saver.
     */
    static synchronized void keepGoing(Context c) {
        if (!isOn(c)) return;
        Heartbeat.start(c);
        long now = System.currentTimeMillis(), at = prefs(c).getLong("nextAt", 0);
        if (at > now && at <= now + HOUR) setAlarms(c, at);
        else if (at > now) scheduleNext(c);          // the clock was set back
        else tick(c);                                // one was missed
    }

    /** The one place where an hour is handled, whoever wakes the app first. */
    static synchronized void tick(Context c) {
        if (!isOn(c) || !isDue(c)) return;
        scheduleNext(c);
        arrive(c);
        MainActivity.refreshIfOpen();
    }

    private static void setAlarms(Context c, long at) {
        alarms(c).setWindow(AlarmManager.RTC_WAKEUP, at, 10 * 60 * 1000L, alarm(c, 0));
        alarms(c).setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, alarm(c, 1));
    }

    /** False for the second alarm of an hour that was already handled. */
    static boolean isDue(Context c) {
        long wait = prefs(c).getLong("nextAt", 0) - System.currentTimeMillis();
        return wait <= 0 || wait > HOUR;
    }

    /** Makes one arrival of six figures or more, queues it and notifies. */
    static synchronized void arrive(Context c) {
        Random r = new Random();
        long amount = 100_000 + r.nextInt(4_900_000);
        int pick = r.nextInt(ASSETS.length + 1);
        String form, title, code, symbol;
        if (pick == ASSETS.length) {
            String[] w = CASH[r.nextInt(CASH.length)];
            form = "cash";
            title = w[1] + " manifestation";
            code = w[0];
            symbol = w[2];
        } else {
            String[] a = ASSETS[pick];
            form = a[0];
            title = a[1];
            code = "USD";
            symbol = "$";
        }
        long now = System.currentTimeMillis();
        try {
            JSONArray old = queue(c), next = new JSONArray();
            for (int i = Math.max(0, old.length() - MAX_WAITING + 1); i < old.length(); i++) {
                next.put(old.get(i));
            }
            next.put(new JSONObject().put("id", "p" + now + r.nextInt(1000)).put("form", form)
                    .put("title", title).put("sub", "Manifestation").put("amt", amount)
                    .put("code", code).put("ts", now).put("read", false));
            prefs(c).edit().putString("queue", next.toString()).commit();
        } catch (JSONException e) {
            return;
        }
        Locale locale = code.equals("INR") ? new Locale("en", "IN") : Locale.US;
        show(c, "Your manifestation: " + symbol
                        + NumberFormat.getIntegerInstance(locale).format(amount) + " is on its way",
                (int) (now / 1000));
        prefs(c).edit().putLong("last", now).apply();
        Widgets.refresh(c);
    }

    private static JSONArray queue(Context c) {
        try {
            return new JSONArray(prefs(c).getString("queue", "[]"));
        } catch (JSONException e) {
            return new JSONArray();
        }
    }

    static boolean isWaiting(Context c) {
        return queue(c).length() > 0;
    }

    /** Hands the waiting arrivals to the app and clears their notifications. */
    static synchronized String drain(Context c) {
        String waiting = queue(c).toString();
        prefs(c).edit().remove("queue").commit();
        return waiting;
    }

    static void setWords(Context c, String lines) {
        prefs(c).edit().putString("words", lines).apply();
    }

    private static String line(Context c) {
        try {
            JSONArray words = new JSONArray(prefs(c).getString("words", "[]"));
            if (words.length() > 0) return words.getString(new Random().nextInt(words.length()));
        } catch (JSONException e) {
            // fall through to the standard text
        }
        return "Breathe in, and tap to receive it.";
    }

    static void clearShown(Context c) {
        notifier(c).cancelAll();
    }

    private static Uri coins(Context c) {
        return Uri.parse("android.resource://" + c.getPackageName() + "/raw/coins");
    }

    private static void show(Context c, String title, int id) {
        NotificationManager nm = notifier(c);
        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        boolean night = hour >= 22 || hour < 7;
        Notification.Builder b;
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel day = new NotificationChannel(DAY, "Hourly manifestations",
                    NotificationManager.IMPORTANCE_HIGH);
            day.setSound(coins(c), new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
            nm.deleteNotificationChannel("abundance");      // up to 1.3
            nm.createNotificationChannel(day);
            nm.createNotificationChannel(new NotificationChannel(NIGHT, "Night manifestations (silent)",
                    NotificationManager.IMPORTANCE_LOW));
            b = new Notification.Builder(c, night ? NIGHT : DAY);
        } else {
            b = new Notification.Builder(c)
                    .setPriority(night ? Notification.PRIORITY_LOW : Notification.PRIORITY_HIGH)
                    .setDefaults(night ? 0
                            : Notification.DEFAULT_VIBRATE | Notification.DEFAULT_LIGHTS)
                    .setSound(night ? null : coins(c));
        }
        PendingIntent open = PendingIntent.getActivity(c, 1, new Intent(c, MainActivity.class),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        String line = line(c);
        nm.notify(id, b.setSmallIcon(R.drawable.ic_stat_mark)
                .setColor(0xFFFF7A1A)
                .setContentTitle(title)
                .setContentText(line)
                .setStyle(new Notification.BigTextStyle().bigText(line))
                .setSubText("Manifestation")
                .setContentIntent(open)
                .setAutoCancel(true)
                .build());
    }
}
