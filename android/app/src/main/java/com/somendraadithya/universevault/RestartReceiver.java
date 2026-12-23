package com.somendraadithya.universevault;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Sets the hourly alarm again after the phone restarts or the app updates. */
public class RestartReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (Abundance.isOn(context)) Abundance.scheduleNext(context);
    }
}
