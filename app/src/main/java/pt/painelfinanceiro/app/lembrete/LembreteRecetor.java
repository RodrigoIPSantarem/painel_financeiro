package pt.painelfinanceiro.app.lembrete;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

import java.time.LocalDate;

import pt.painelfinanceiro.app.PainelApp;
import pt.painelfinanceiro.app.data.PainelRepository;
import pt.painelfinanceiro.app.domain.Dados;
import pt.painelfinanceiro.app.domain.Lembrete;
import pt.painelfinanceiro.app.domain.Tempo;

/*
 * LembreteRecetor.java
 * 2026-12-08
 *
 * >>> MATÉRIA QUE NÃO FOI DADA NAS AULAS <<<
 *
 * BroadcastReceiver: um componente da app (como a Activity) que não tem ecrã; só "acorda" quando
 * recebe um Intent em broadcast. Os slides de generalidades dizem que uma app pode "receber um intent"
 * se se registar como "intent receiver": é isto, registado no AndroidManifest.xml com <receiver>.
 *
 * Quem nos envia o Intent é o AlarmManager, no dia e hora marcados (ver Notificacoes.agendar).
 * Aqui: lemos os dados do mês atual, e se ainda houver alguma coisa por fazer, mostramos a notificação.
 * No fim marcamos o alarme do mês seguinte.
 *
 * No manifesto está com android:exported="false": só o sistema (em nome do nosso PendingIntent)
 * e a própria app lhe podem enviar Intents; outras apps não.
 */
public class LembreteRecetor extends BroadcastReceiver {
    public final static String STAMP = "@LembreteRecetor";

    @Override
    public void onReceive(Context pContexto, Intent pIntent) {
        // só respondemos ao nosso alarme
        boolean bEOAlarme = Notificacoes.ACAO_LEMBRETE.equals(pIntent.getAction());
        if (!bEOAlarme) return;

        Context app = pContexto.getApplicationContext();
        PainelRepository repo = PainelApp.repositorio();

        /*
         * O onReceive corre no thread principal e o sistema só lhe dá uns 10 segundos.
         * Ler a base de dados aqui seria arriscado (ANR), por isso fazemos como na aula do async
         * (MyModernAsyncTask): mandamos o trabalho para um Executor, fora do thread principal.
         * goAsync() diz ao sistema "ainda não acabei, espera por mim"; finish() diz "já acabei".
         */
        PendingResult pendente = goAsync();
        repo.io().execute(() -> {
            try {
                Dados dados = repo.lerAgora();
                String chaveDesteMes = Tempo.chaveMes(LocalDate.now());
                Lembrete.Situacao situacao = Lembrete.situacao(dados, chaveDesteMes);

                // mês já todo investido: não incomodamos o utilizador
                if (Lembrete.precisaDeLembrete(situacao)) {
                    Notificacoes.mostrarLembrete(app, dados, chaveDesteMes);
                }
            }
            catch (RuntimeException e) {
                Log.e(STAMP, e.toString());
            }
            finally {
                // aconteça o que acontecer, fica marcado o lembrete do mês seguinte
                Notificacoes.agendarSeAtivo(app);
                if (pendente != null) pendente.finish();
            }
        });
    }//onReceive
}//LembreteRecetor
