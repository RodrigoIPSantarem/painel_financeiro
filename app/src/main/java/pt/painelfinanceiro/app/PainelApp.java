package pt.painelfinanceiro.app;

import android.app.Application;

import pt.painelfinanceiro.app.data.PainelRepository;
import pt.painelfinanceiro.app.lembrete.Notificacoes;

/*
 * PainelApp.java
 *
 * A classe Application é criada pelo Android ANTES de qualquer Activity ou BroadcastReceiver,
 * uma só vez por processo. Está declarada no AndroidManifest.xml (android:name=".PainelApp").
 * Serve para preparar o que é comum a toda a app:
 *  - aplicar o tema guardado nas preferências;
 *  - criar o repositório (a porta de acesso à base de dados) uma só vez e partilhá-lo;
 *  - criar o canal de notificações e voltar a marcar o lembrete mensal (2026-12-08).
 */
public class PainelApp extends Application {
    /*
     * static: todos os ecrãs obtêm o MESMO repositório com PainelApp.repositorio().
     * volatile: garante que o valor escrito aqui é visto pelos outros threads (o do Executor).
     * Nos testes (Robolectric) há uma Application nova por teste, por isso o valor é renovado em cada onCreate.
     */
    private static volatile PainelRepository mRepositorio;

    /** Arranque da app. */
    @Override
    public void onCreate() {
        super.onCreate();
        // 1 - o tema (claro / escuro / sistema) guardado nas SharedPreferences
        Preferencias.aplicarTema(this);

        // 2 - o repositório, que abre a base de dados SQLite
        mRepositorio = new PainelRepository(this);

        // 3 - notificações: o canal tem de existir antes da primeira notificação;
        //     e o alarme do lembrete volta a marcar-se (perde-se, por exemplo, se a app for forçada a parar)
        Notificacoes.criarCanal(this);
        Notificacoes.agendarSeAtivo(this);
    }//onCreate

    /** O repositório partilhado por todos os ecrãs (e pelo LembreteRecetor). */
    public static PainelRepository repositorio() {
        return mRepositorio;
    }//repositorio
}//PainelApp
