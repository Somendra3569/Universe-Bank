package com.somendraadithya.infinitymoney;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;

import java.util.Calendar;

/** The 10 am reminder to write in the gratitude journal. */
final class Journal {
    static final String OPEN = "gratitude";
    private static final int HOUR = 10;
    private static final String CHANNEL = "journal";
    private static final int ID = 10;

    private Journal() {}

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("journal", Context.MODE_PRIVATE);
    }

    static boolean isOn(Context c) {
        return prefs(c).getBoolean("on", true);
    }

    static void setOn(Context c, boolean on) {
        prefs(c).edit().putBoolean("on", on).apply();
        schedule(c);
    }

    private static int today() {
        Calendar d = Calendar.getInstance();
        return d.get(Calendar.YEAR) * 1000 + d.get(Calendar.DAY_OF_YEAR);
    }

    private static PendingIntent alarm(Context c, int request) {
        return PendingIntent.getBroadcast(c, request, new Intent(c, JournalReceiver.class),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    /**
     * Two alarms for the same morning, as in Abundance: one is punctual while the phone
     * is in use, the other also comes in deep sleep. The first to fire handles the day.
     */
    static void schedule(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (!isOn(c)) {
            am.cancel(alarm(c, 0));
            am.cancel(alarm(c, 1));
            return;
        }
        Calendar at = Calendar.getInstance();
        at.set(Calendar.HOUR_OF_DAY, HOUR);
        at.set(Calendar.MINUTE, 0);
        at.set(Calendar.SECOND, 0);
        // Today's may still be on its way for a while after ten; do not replace it by tomorrow's
        long late = System.currentTimeMillis() - at.getTimeInMillis();
        if (prefs(c).getInt("done", 0) == today() || late > 60 * 60 * 1000L) {
            at.add(Calendar.DAY_OF_YEAR, 1);
        }
        am.setWindow(AlarmManager.RTC_WAKEUP, at.getTimeInMillis(), 10 * 60 * 1000L, alarm(c, 0));
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at.getTimeInMillis(), alarm(c, 1));
    }

    /** Written today: no reminder needed any more. */
    static void written(Context c) {
        prefs(c).edit().putInt("done", today()).commit();
        notifier(c).cancel(ID);
        schedule(c);
    }

    static void remind(Context c) {
        boolean due = isOn(c) && prefs(c).getInt("done", 0) != today()
                && Calendar.getInstance().get(Calendar.HOUR_OF_DAY) >= HOUR;
        if (due) {
            prefs(c).edit().putInt("done", today()).commit();
            show(c);
        }
        schedule(c);
    }

    private static NotificationManager notifier(Context c) {
        return (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
    }

    private static void show(Context c) {
        Notification.Builder b;
        if (Build.VERSION.SDK_INT >= 26) {
            notifier(c).createNotificationChannel(new NotificationChannel(CHANNEL,
                    "Gratitude journal", NotificationManager.IMPORTANCE_HIGH));
            b = new Notification.Builder(c, CHANNEL);
        } else {
            b = new Notification.Builder(c).setPriority(Notification.PRIORITY_HIGH)
                    .setDefaults(Notification.DEFAULT_ALL);
        }
        String text = "Write one thing you are thankful for today.";
        PendingIntent open = PendingIntent.getActivity(c, 2,
                new Intent(c, MainActivity.class).putExtra("open", OPEN),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        notifier(c).notify(ID, b.setSmallIcon(R.drawable.ic_stat_mark)
                .setColor(0xFFFF7A1A)
                .setContentTitle("Time for your gratitude journal")
                .setContentText(text)
                .setContentIntent(open)
                .setAutoCancel(true)
                .build());
    }
}
