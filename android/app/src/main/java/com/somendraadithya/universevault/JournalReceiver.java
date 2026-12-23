package com.somendraadithya.universevault;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Runs at 10 am: the journal reminder, then the alarm for tomorrow. */
public class JournalReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        Journal.remind(context);
    }
}
