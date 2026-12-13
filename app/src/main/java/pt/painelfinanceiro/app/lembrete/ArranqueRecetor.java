package pt.painelfinanceiro.app.lembrete;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/*
 * ArranqueRecetor.java
 * 2026-12-08
 *
 * >>> MATÉRIA QUE NÃO FOI DADA NAS AULAS <<<
 *
 * Problema: os alarmes do AlarmManager APAGAM-SE quando o telemóvel desliga ou reinicia.
 * Solução: o sistema envia a todas as apps interessadas o broadcast BOOT_COMPLETED quando acaba
 * de arrancar. Este recetor ouve esse broadcast e volta a marcar o lembrete.
 *
 * Também ouve MY_PACKAGE_REPLACED (a app foi atualizada), pela mesma razão.
 *
 * No manifesto:
 *  - permissão RECEIVE_BOOT_COMPLETED ("normal": dada na instalação, sem pergunta ao utilizador);
 *  - <receiver ... android:exported="true"> com um <intent-filter> para estas duas ações,
 *    porque é o sistema que envia o Intent (um Intent IMPLÍCITO: diz a ação, não a classe).
 *    É seguro: o recetor só volta a marcar o alarme, e só para estas duas ações.
 */
public class ArranqueRecetor extends BroadcastReceiver {

    @Override
    public void onReceive(Context pContexto, Intent pIntent) {
        String acao = pIntent.getAction();
        boolean bArrancou = Intent.ACTION_BOOT_COMPLETED.equals(acao);
        boolean bAtualizou = Intent.ACTION_MY_PACKAGE_REPLACED.equals(acao);

        if (bArrancou || bAtualizou) {
            // só marca se o utilizador tiver o lembrete ligado nas Definições
            Notificacoes.agendarSeAtivo(pContexto.getApplicationContext());
        }
    }//onReceive
}//ArranqueRecetor
