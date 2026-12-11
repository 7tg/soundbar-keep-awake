package com.barbarosgoren.soundbarkeepawake;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Restarts the service after boot and after an app update, if the user left it on. */
public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (new Prefs(context).enabled()) {
            KeepAliveService.start(context);
        }
    }
}
