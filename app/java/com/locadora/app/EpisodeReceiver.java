package com.locadora.app;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
public class EpisodeReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context ctx, Intent intent) {
        Notifier.mostrar(ctx, intent.getStringExtra("titulo"), intent.getStringExtra("episodio"));
    }
}
