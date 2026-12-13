package pt.painelfinanceiro.app.data;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import pt.painelfinanceiro.app.R;
import pt.painelfinanceiro.app.domain.Dados;
import pt.painelfinanceiro.app.domain.RegraException;
import pt.painelfinanceiro.app.domain.Tempo;

/*
 * PainelRepository.java
 *
 * A ÚNICA PORTA DE ACESSO AOS DADOS: os ecrãs nunca falam diretamente com o PainelDbHelper.
 *
 * TRABALHO EM SEGUNDO PLANO (matéria da aula do async, 30/11):
 * ler e gravar na base de dados pode demorar. Se fosse no thread principal (o da interface),
 * a app "congelava" e o Android mostrava "A app não está a responder" (ANR; objetivo O6 da FUC).
 * Por isso fazemos EXATAMENTE como o MyModernAsyncTask do professor:
 *  - um Executor (Executors.newSingleThreadExecutor) faz o trabalho noutro thread;
 *  - um Handler ligado ao Looper principal (Handler(Looper.getMainLooper())) traz o resultado de volta
 *    ao thread da interface, com handler.post(...), onde já se pode mexer nas Views.
 * (O AsyncTask, que o professor também mostrou, está "deprecated" desde o Android 11.)
 *
 * Um só thread de trabalho ("single"): as operações correm uma de cada vez, pela ordem em que chegam,
 * por isso duas gravações nunca se atropelam.
 *
 * Como o ecrã recebe o resultado? Através da interface AoTerminar (um "callback"): o ecrã dá uma lambda
 * que é chamada no fim, com os dados novos ou com a mensagem de erro.
 */
public class PainelRepository {
    public final static String STAMP = "@PainelRepository";

    /** Uma alteração aos dados: recebe os atuais e devolve os novos (ou lança RegraException). */
    public interface Operacao {
        Dados aplicar(Dados pAtual);
    }//Operacao

    /**
     * Chamado no thread principal quando o trabalho acaba.
     * Se correu bem: pErro é null e pDados traz os dados atuais. Se falhou: pDados é null.
     */
    public interface AoTerminar {
        void feito(Dados pDados, String pErro);
    }//AoTerminar

    final Context mContexto;
    final PainelDbHelper mDb;
    final ExecutorService mExecutor = Executors.newSingleThreadExecutor();   // o thread de trabalho
    final Handler mHandler = new Handler(Looper.getMainLooper());           // o caminho de volta à interface

    /** Guarda o contexto da APLICAÇÃO (nunca o de um ecrã, para não o segurar na memória) e abre a base de dados. */
    public PainelRepository(Context pContexto) {
        this.mContexto = pContexto.getApplicationContext();
        mDb = new PainelDbHelper(this.mContexto);
    }//PainelRepository

    /** O thread de trabalho único; usado pelo LembreteRecetor, pela DadosActivity e pelos testes. */
    public ExecutorService io() {
        return mExecutor;
    }//io

    /** Lê os dados já, no thread de quem chama: usar só FORA do thread principal. */
    public Dados lerAgora() {
        return mDb.lerTudo();
    }//lerAgora

    /** Lê os dados atuais em segundo plano e entrega-os a pAoTerminar no thread principal. */
    public void carregar(AoTerminar pAoTerminar) {
        mExecutor.execute(() -> {
            try {
                Dados d = mDb.lerTudo();
                mHandler.post(() -> pAoTerminar.feito(d, null));
            }
            catch (RuntimeException e) {
                Log.e(STAMP, "Falha ao ler os dados", e);
                String msg = mContexto.getString(R.string.erro_guardar, e.getMessage());
                mHandler.post(() -> pAoTerminar.feito(null, msg));
            }
        });
    }//carregar

    /**
     * Aplica uma regra e grava, em segundo plano:
     *  1) lê os dados atuais;
     *  2) aplica a operação (uma regra do domain, que devolve uma CÓPIA alterada dos dados);
     *  3) grava a cópia (numa transação);
     *  4) devolve os dados novos ao ecrã.
     * Se a regra for violada (RegraException), NÃO grava nada e devolve a mensagem no idioma atual.
     */
    public void executar(Operacao pOperacao, AoTerminar pAoTerminar) {
        mExecutor.execute(() -> {
            try {
                Dados novo = pOperacao.aplicar(mDb.lerTudo());
                mDb.substituirTudo(novo);
                mHandler.post(() -> pAoTerminar.feito(novo, null));
            }
            catch (RegraException e) {
                String msg = texto(e);
                mHandler.post(() -> pAoTerminar.feito(null, msg));
            }
            catch (RuntimeException e) {
                Log.e(STAMP, "Falha ao aplicar a operação", e);
                String msg = mContexto.getString(R.string.erro_guardar, e.getMessage());
                mHandler.post(() -> pAoTerminar.feito(null, msg));
            }
        });
    }//executar

    /**
     * A mensagem de uma regra violada, no idioma atual. A RegraException não traz o texto,
     * traz o ID do texto no strings.xml (@StringRes) e os argumentos: o domain não depende do idioma.
     */
    public String texto(RegraException pE) {
        Object[] args = pE.args();
        return args.length == 0 ? mContexto.getString(pE.recurso()) : mContexto.getString(pE.recurso(), args);
    }//texto

    /** A data e hora atuais, no formato dos carimbos de atualização (ISO 8601, em UTC). */
    public static String agora() {
        return Tempo.agora();
    }//agora
}//PainelRepository
