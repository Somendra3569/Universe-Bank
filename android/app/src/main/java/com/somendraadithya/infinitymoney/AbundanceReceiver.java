package com.somendraadithya.infinitymoney;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Runs once an hour: a new arrival, its notification, then the next alarm. */
public class AbundanceReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        Abundance.tick(context);
    }
}
