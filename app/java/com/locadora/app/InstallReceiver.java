package com.locadora.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.widget.Toast;

/** Recebe o resultado da instalação da atualização (PackageInstaller).
 *  Quando o Android pede confirmação, abre a tela dele; sucesso/erro
 *  viram aviso na tela, sem inventar nada. */
public class InstallReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        int status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, -999);
        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            Intent confirmacao = intent.getParcelableExtra(Intent.EXTRA_INTENT);
            if (confirmacao != null) {
                confirmacao.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                try { context.startActivity(confirmacao); return; }
                catch (Exception ignored) { }
            }
            Toast.makeText(context,
                "O Android não abriu a confirmação de instalação. Tente o Atualizar de novo.",
                Toast.LENGTH_LONG).show();
        } else if (status == PackageInstaller.STATUS_SUCCESS) {
            Toast.makeText(context,
                "Locadora atualizada! 🎬 Seus “já assisti” continuam guardados.",
                Toast.LENGTH_LONG).show();
        } else {
            String detalhe = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE);
            Toast.makeText(context,
                "A atualização não instalou" + (detalhe != null ? " (" + detalhe + ")" : "")
                    + ". Nada foi perdido — tente de novo pelo Atualizar.",
                Toast.LENGTH_LONG).show();
        }
    }
}
