package com.sidra.tv;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** A message that was set for later. */
public class MessageReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        String name = i.getStringExtra("name"), text = i.getStringExtra("text");
        if (Messages.on(c) && text != null) Messages.show(c, name, text);
    }
}
