package pt.painelfinanceiro.app.ui;

import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.Toast;

import androidx.annotation.LayoutRes;
import androidx.appcompat.app.AppCompatActivity;

import java.util.function.Consumer;

import pt.painelfinanceiro.app.PainelApp;
import pt.painelfinanceiro.app.R;
import pt.painelfinanceiro.app.data.PainelRepository;
import pt.painelfinanceiro.app.domain.Dados;

/*
 * BaseActivity.java
 *
 * A "mãe" de todos os ecrãs da app. Cada ecrã (MainActivity, HistoricoActivity, ...) faz
 * "extends BaseActivity" e herda daqui o que é igual em todos, para não repetir código:
 *  - a barra de topo (Toolbar) com o título e, se for o caso, a seta de voltar;
 *  - a barra de navegação (logo abaixo da barra de topo), com os 5 ecrãs principais;
 *  - o menu dos três pontos ("Partilhar resumo" e "Definições da app");
 *  - o acesso aos dados (o repositório) e as mensagens Toast.
 *
 * É "abstract": não se abre sozinha, só através de um ecrã concreto, que tem de dizer qual é o seu
 * separador (método separador()).
 *
 * NAVEGAÇÃO COM INTENTS (matéria das aulas):
 * mudar de ecrã é sempre um Intent EXPLÍCITO: new Intent(este ecrã, classe do outro ecrã) + startActivity.
 * Para não empilhar ecrãs repetidos usamos flags do Intent (FLAG_ACTIVITY_CLEAR_TOP / SINGLE_TOP)
 * e finish() para fechar o ecrã de onde saímos.
 */
public abstract class BaseActivity extends AppCompatActivity {
    // ---- os 5 ecrãs da barra de navegação (a posição de cada um) ----
    public final static int ESTE_MES = 0;
    public final static int HISTORICO = 1;
    public final static int RENTABILIDADE = 2;
    public final static int VALORES = 3;
    public final static int DADOS = 4;
    // para os ecrãs que não fazem parte da barra (Definições, Registo, Navegador, ...)
    public final static int NENHUM = -1;

    // a classe de cada ecrã e o id do seu botão na barra, pela mesma ordem das constantes acima
    private final static Class<?>[] DESTINOS = {
        MainActivity.class,
        HistoricoActivity.class,
        RentabilidadeActivity.class,
        ValoresActivity.class,
        DadosActivity.class
    };
    private final static int[] BOTOES = {
        R.id.idNavEsteMes,
        R.id.idNavHistorico,
        R.id.idNavRentabilidade,
        R.id.idNavValores,
        R.id.idNavDados
    };

    // o repositório: a única porta para a base de dados (protected: os ecrãs filhos usam-no)
    protected PainelRepository mRepo;

    // ---- o que cada ecrã filho diz sobre si ----

    /** Qual dos cinco ecrãs da barra de navegação é este (ou NENHUM). Obrigatório em cada ecrã. */
    protected abstract int separador();

    /** O ecrã mostra o menu dos três pontos? (por omissão, sim) */
    protected boolean temMenu() {
        return true;
    }//temMenu

    /** O ecrã mostra a seta de voltar na barra de topo? (por omissão, não) */
    protected boolean temSetaVoltar() {
        return false;
    }//temSetaVoltar

    // ---- preparação comum ----

    /**
     * Prepara o ecrã. Cada ecrã chama-o no seu onCreate, em vez de chamar setContentView diretamente:
     *  1) põe o layout (setContentView);
     *  2) obtém o repositório partilhado (criado na PainelApp);
     *  3) liga a barra de topo (setSupportActionBar) e a seta de voltar;
     *  4) dá comportamento aos 5 botões da barra de navegação.
     */
    protected void iniciar(@LayoutRes int pLayout, Bundle pSavedInstanceState) {
        setContentView(pLayout);
        mRepo = PainelApp.repositorio();

        setSupportActionBar(findViewById(R.id.idToolbar));
        boolean bComSeta = temSetaVoltar() && getSupportActionBar() != null;
        if (bComSeta) getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        tituloNoIdiomaDaApp();

        for (int i = 0; i < BOTOES.length; i++) {
            View botao = findViewById(BOTOES[i]);
            if (botao == null) break; // este layout não tem barra de navegação
            final int destino = i;
            botao.setSelected(i == separador()); // o botão do ecrã atual fica destacado
            botao.setOnClickListener(v -> irPara(destino));
        }
    }//iniciar

    // 2026-11-30
    /**
     * O título vem do android:label do manifesto, mas o Android lê-o no idioma do telemóvel, antes de a app
     * aplicar o idioma escolhido nas definições. Volta a lê-lo aqui, já com os recursos no idioma da app
     * (sem isto, "Definições da app" ficava em português com a app em inglês).
     */
    void tituloNoIdiomaDaApp() {
        try {
            int titulo = getPackageManager().getActivityInfo(getComponentName(), 0).labelRes;
            if (titulo != 0) setTitle(titulo);
        }
        catch (PackageManager.NameNotFoundException e) {
            // fica o título que o sistema pôs
        }
    }//tituloNoIdiomaDaApp

    /**
     * Abre outro ecrã da barra de navegação, com um Intent explícito.
     * "Este mês" é a raiz: voltar a ele fecha os ecrãs que estão por cima (CLEAR_TOP) e reaproveita-o
     * se já estiver aberto (SINGLE_TOP: recebe o Intent em onNewIntent em vez de criar outro).
     * Os outros ecrãs substituem o atual (finish), para o botão "voltar" levar sempre a "Este mês".
     */
    protected void irPara(int pDestino) {
        if (pDestino == separador()) return; // já estamos neste ecrã

        Intent intentIr = new Intent(this, DESTINOS[pDestino]);
        if (pDestino == ESTE_MES) {
            intentIr.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(intentIr);
        }
        else {
            startActivity(intentIr);
            if (separador() != ESTE_MES) finish();
        }
    }//irPara

    // ---- menu dos três pontos (res/menu/menu_principal.xml) ----

    /** Cria o menu (só nos ecrãs que o têm); "Partilhar" só aparece nos ecrãs que sabem partilhar. */
    @Override
    public boolean onCreateOptionsMenu(Menu pMenu) {
        if (!temMenu()) return false;
        getMenuInflater().inflate(R.menu.menu_principal, pMenu);
        pMenu.findItem(R.id.idMenuPartilhar).setVisible(aceitaPartilha());
        return true;
    }//onCreateOptionsMenu

    /** Trata os itens do menu: "Partilhar resumo" e "Definições da app" (Intent explícito). */
    @Override
    public boolean onOptionsItemSelected(MenuItem pItem) {
        if (pItem.getItemId() == R.id.idMenuPartilhar) {
            partilhar();
            return true;
        }
        if (pItem.getItemId() == R.id.idMenuDefinicoesApp) {
            startActivity(new Intent(this, DefinicoesActivity.class));
            return true;
        }
        return super.onOptionsItemSelected(pItem);
    }//onOptionsItemSelected

    /** A seta de voltar da barra de topo: fecha este ecrã e regressa ao anterior. */
    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }//onSupportNavigateUp

    /** Os ecrãs que sabem partilhar o seu conteúdo redefinem isto para devolver true. */
    protected boolean aceitaPartilha() {
        return false;
    }//aceitaPartilha

    /** Partilha o conteúdo do ecrã (só nos ecrãs onde aceitaPartilha() é true). */
    protected void partilhar() {
    }//partilhar

    // ---- mensagens e dados ----

    /** Mostra uma mensagem curta ao utilizador (Toast), como o fb() da AmUtil do professor. */
    protected void mensagem(String pTexto) {
        Toast.makeText(this, pTexto, Toast.LENGTH_LONG).show();
    }//mensagem

    /** Mostra uma mensagem a partir de um texto do strings.xml. */
    protected void mensagem(int pRecurso) {
        mensagem(getString(pRecurso));
    }//mensagem

    /**
     * O ecrã ainda existe? O resultado de um trabalho em segundo plano pode chegar depois de o
     * utilizador ter fechado o ecrã; nesse caso não se mexe nas Views (já não existem).
     */
    protected boolean vivo() {
        return !isFinishing() && !isDestroyed();
    }//vivo

    /**
     * Cria a resposta para o repositório: quando o trabalho em segundo plano acaba,
     * mostra o erro (se houver) ou entrega os dados ao ecrã. Só corre se o ecrã ainda estiver aberto.
     * pAoSucesso é uma lambda (Consumer) que recebe os dados.
     */
    protected PainelRepository.AoTerminar resposta(Consumer<Dados> pAoSucesso) {
        return (dados, erro) -> {
            if (!vivo()) return;
            if (erro != null) mensagem(erro);
            else if (pAoSucesso != null) pAoSucesso.accept(dados);
        };
    }//resposta

    /** Lê os dados em segundo plano e entrega-os a aoReceberDados (no thread principal). */
    protected void carregarDados() {
        mRepo.carregar(resposta(this::aoReceberDados));
    }//carregarDados

    /** Chamado no thread principal quando os dados chegam. Cada ecrã redefine-o para se atualizar. */
    protected void aoReceberDados(Dados pDados) {
    }//aoReceberDados
}//BaseActivity
