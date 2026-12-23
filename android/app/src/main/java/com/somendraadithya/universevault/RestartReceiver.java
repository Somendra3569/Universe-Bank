package com.somendraadithya.universevault;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Sets the alarms again after a restart, an update of the app or a change of the clock. */
public class RestartReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (Abundance.isOn(context)) Abundance.scheduleNext(context);
        Journal.schedule(context);
    }
}
