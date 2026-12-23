package com.somendraadithya.universevault;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Runs once an hour: a new arrival, its notification, then the next alarm. */
public class AbundanceReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (!Abundance.isOn(context) || !Abundance.isDue(context)) return;
        Abundance.scheduleNext(context);
        Abundance.arrive(context);
        MainActivity.refreshIfOpen();
    }
}
