package pt.painelfinanceiro.app.ui;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.GridLayout;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.time.LocalDate;
import java.time.Month;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import pt.painelfinanceiro.app.R;
import pt.painelfinanceiro.app.data.PainelRepository;
import pt.painelfinanceiro.app.domain.Aviso;
import pt.painelfinanceiro.app.domain.Dados;
import pt.painelfinanceiro.app.domain.Operacoes;
import pt.painelfinanceiro.app.domain.Plano;
import pt.painelfinanceiro.app.domain.PlanoService;
import pt.painelfinanceiro.app.domain.Tempo;

/*
 * MainActivity.java
 *
 * Ecrã "Este mês", o ecrã de arranque (no manifesto tem o intent-filter MAIN + LAUNCHER).
 * O utilizador:
 *  1) escolhe o mês: no próprio cartão da receita (Spinner do mês e do ano), com as setas,
 *     "Hoje", ou o diálogo com o ano e os 12 meses;
 *  2) escreve quanto recebeu (receita) e guarda;
 *  3) vê a divisão da receita (necessidades, desejos, fundo de emergência, investir...);
 *  4) vê ONDE investir, por tipo de ativo (ETFs, ações, ...);
 *  5) carrega em "Já investi" e marca o que já investiu (um tipo de cada vez ou todos).
 *
 * Outros ecrãs (Histórico, a notificação do lembrete) podem abri-lo num mês concreto:
 * mandam o mês no extra EXTRA_MES do Intent (putExtra / getStringExtra, como nas aulas).
 *
 * Os cálculos NÃO estão aqui: estão no pacote domain (PlanoService, Operacoes), em Java puro.
 * Este ecrã só lê o que o utilizador escreve, pede o cálculo e mostra o resultado (padrão MVC:
 * o layout XML é a View, esta Activity é o Controller, o domain e o SQLite são o Model).
 */
public class MainActivity extends BaseActivity {
    // chave do extra com o mês a abrir, por exemplo "2026-12"
    public final static String EXTRA_MES = "pt.painelfinanceiro.app.EXTRA_MES";

    // chaves do Bundle onde guardamos o estado ao rodar o ecrã (onSaveInstanceState)
    public final static String
        KEY_MES = "KEY_MES",
        KEY_SOMAR = "KEY_SOMAR",
        KEY_EDITADA = "KEY_EDITADA";

    // ---- estado do ecrã ----
    final String mHoje = Tempo.chaveMes(LocalDate.now()); // o mês de hoje, "2026-12"
    String mChave = mHoje;      // o mês que está a ser mostrado
    Dados mDados;               // todos os dados, lidos da base de dados
    Plano mPlano;               // o resultado do cálculo para o mês e a receita escrita
    boolean mbEHoje = true;     // o mês mostrado é o de hoje?
    boolean mbFuturo;           // o mês mostrado é depois de hoje?
    boolean mbReceitaEditada;   // o utilizador mexeu na receita e ainda não guardou (não se apaga o que escreveu)
    boolean mbAPreencher;       // somos nós a escrever no campo (não conta como edição do utilizador)
    String mMesPedido;          // mês pedido por outro ecrã, à espera de os dados chegarem

    // ---- Views ----
    EditText mEtReceita;
    Spinner mSpMesReceita, mSpAnoReceita; // 2026-12-09 - mês e ano escolhidos no cartão da receita
    CheckBox mCbSomar;
    LinearLayout mLlDivisao, mLlBarraDivisao, mLlAvisos, mLlDestinos, mLlHistorico;

    // ---- dados do Spinner do ano: os anos, pela mesma ordem das posições ----
    final List<Integer> mAnos = new ArrayList<>();

    // ---- adapters (o "intermediário" entre os dados e as linhas desenhadas) ----
    DestinosAdapter mAdDestinos;
    MesesRegistadosAdapter mAdHistorico;

    // ---- como este ecrã se comporta dentro da BaseActivity ----

    @Override
    protected int separador() {
        return ESTE_MES;
    }//separador

    /** Este ecrã sabe partilhar o resumo do mês ("Partilhar resumo" aparece no menu). */
    @Override
    protected boolean aceitaPartilha() {
        return true;
    }//aceitaPartilha

    // ---- listeners em membros ----

    /* Todos os botões do ecrã usam este listener; o id diz qual foi tocado (como o mBtnHandler do professor). */
    View.OnClickListener mBtnHandler = new View.OnClickListener() {
        @Override
        public void onClick(View pV) {
            int id = pV.getId();
            if (id == R.id.idBtnAnterior) selecionarMes(Tempo.somarMeses(mChave, -1));
            else if (id == R.id.idBtnSeguinte) selecionarMes(Tempo.somarMeses(mChave, 1));
            else if (id == R.id.idBtnHoje) selecionarMes(mHoje);
            else if (id == R.id.idBtnEscolherMes) escolherMes();
            else if (id == R.id.idBtnGuardarReceita) guardarReceita();
            else if (id == R.id.idBtnInvestir) escolherInvestidos(false);
            else if (id == R.id.idBtnAlterarInvestido || id == R.id.idBtnCorrigirParcial) escolherInvestidos(true);
            else if (id == R.id.idBtnAnular) confirmarAnular();
        }//onClick
    };//mBtnHandler

    /* TextWatcher: avisa-nos sempre que o texto do campo da receita muda (tecla a tecla). */
    TextWatcher mEtReceitaHandler = new TextWatcher() {
        @Override
        public void beforeTextChanged(CharSequence pS, int pInicio, int pQuantos, int pDepois) {
            // não usado: só interessa depois de o texto mudar
        }//beforeTextChanged

        @Override
        public void onTextChanged(CharSequence pS, int pInicio, int pAntes, int pQuantos) {
            // não usado
        }//onTextChanged

        @Override
        public void afterTextChanged(Editable pS) {
            // se fomos nós a escrever (preencherReceita), não conta como edição do utilizador
            if (!mbAPreencher) mbReceitaEditada = true;
            recalcular(); // o plano atualiza-se enquanto se escreve
        }//afterTextChanged
    };//mEtReceitaHandler

    /*
     * 2026-12-09 - os dois Spinner do cartão da receita (mês e ano) partilham este listener.
     * O Spinner também chama onItemSelected quando é o CÓDIGO a mudar a posição (setSelection) e ao ser
     * desenhado pela primeira vez; por isso só muda de mês se a escolha for diferente do mês aberto.
     */
    AdapterView.OnItemSelectedListener mSpMesAnoHandler = new AdapterView.OnItemSelectedListener() {
        @Override
        public void onItemSelected(AdapterView<?> pPai, View pV, int pPosicao, long pId) {
            if (mAnos.isEmpty()) return;
            int mes = mSpMesReceita.getSelectedItemPosition() + 1;   // posição 0 = janeiro
            int ano = mAnos.get(Math.max(0, mSpAnoReceita.getSelectedItemPosition()));
            String escolhido = YearMonth.of(ano, mes).toString();     // "2025-03"
            boolean bMudou = !escolhido.equals(mChave);
            if (bMudou) selecionarMes(escolhido);
        }//onItemSelected

        @Override
        public void onNothingSelected(AdapterView<?> pPai) {
        }//onNothingSelected
    };//mSpMesAnoHandler

    /* CheckBox "Somar aos totais": muda os avisos e o plano, por isso recalcula. */
    CompoundButton.OnCheckedChangeListener mCbSomarHandler = new CompoundButton.OnCheckedChangeListener() {
        @Override
        public void onCheckedChanged(CompoundButton pBotao, boolean pbMarcado) {
            recalcular();
        }//onCheckedChanged
    };//mCbSomarHandler

    // ---- ciclo de vida ----

    @Override
    protected void onCreate(Bundle pSavedInstanceState) {
        super.onCreate(pSavedInstanceState);
        iniciar(R.layout.activity_main, pSavedInstanceState);
        init(pSavedInstanceState);
    }//onCreate

    void init(Bundle pSavedInstanceState) {
        // 1 - bindings
        mEtReceita = findViewById(R.id.idEtReceita);
        mCbSomar = findViewById(R.id.idCbSomar);
        mLlDivisao = findViewById(R.id.idListaDivisao);
        mLlBarraDivisao = findViewById(R.id.idBarraDivisao);
        mLlAvisos = findViewById(R.id.idListaAvisos);
        mLlDestinos = findViewById(R.id.idListaDestinos);
        mLlHistorico = findViewById(R.id.idListaHistorico);
        mSpMesReceita = findViewById(R.id.idSpMesReceita);
        mSpAnoReceita = findViewById(R.id.idSpAnoReceita);

        // 2 - dados e adapters
        mAdDestinos = new DestinosAdapter(this);
        // tocar num mês do histórico abre esse mês (o adapter chama selecionarMes)
        mAdHistorico = new MesesRegistadosAdapter(this, this::selecionarMes);

        // 3 - estado: por omissão o mês de hoje soma aos totais;
        //     depois de rodar o ecrã, recupera o que estava (Bundle não é null)
        mCbSomar.setChecked(true);
        if (pSavedInstanceState != null) {
            mChave = pSavedInstanceState.getString(KEY_MES, mHoje);
            mbReceitaEditada = pSavedInstanceState.getBoolean(KEY_EDITADA, false);
            mCbSomar.setChecked(pSavedInstanceState.getBoolean(KEY_SOMAR, true));
        }
        mMesPedido = mesDoIntent(getIntent());
        popularSpinnerMeses();
        sincronizarMesAno(); // os Spinner mostram logo o mês aberto (antes de ligar o listener)

        // 4 - behaviors
        mEtReceita.addTextChangedListener(mEtReceitaHandler);
        mCbSomar.setOnCheckedChangeListener(mCbSomarHandler);
        mSpMesReceita.setOnItemSelectedListener(mSpMesAnoHandler);
        mSpAnoReceita.setOnItemSelectedListener(mSpMesAnoHandler);
        int[] botoes = {
            R.id.idBtnAnterior, R.id.idBtnSeguinte, R.id.idBtnHoje, R.id.idBtnEscolherMes,
            R.id.idBtnGuardarReceita, R.id.idBtnInvestir, R.id.idBtnAlterarInvestido, R.id.idBtnAnular,
            R.id.idBtnCorrigirParcial
        };
        for (int id : botoes) findViewById(id).setOnClickListener(mBtnHandler);
    }//init

    /**
     * Outro ecrã pediu um mês (Histórico > Abrir, ou a notificação) e este ecrã JÁ estava aberto:
     * por causa da flag SINGLE_TOP, o Android não cria outro, entrega o Intent novo aqui.
     */
    @Override
    protected void onNewIntent(Intent pIntent) {
        super.onNewIntent(pIntent);
        setIntent(pIntent);
        mMesPedido = mesDoIntent(pIntent);
    }//onNewIntent

    /** O mês pedido no Intent (extra EXTRA_MES), ou null se não vier nenhum. */
    static String mesDoIntent(Intent pIntent) {
        return pIntent == null ? null : pIntent.getStringExtra(EXTRA_MES);
    }//mesDoIntent

    /**
     * onResume corre sempre que o ecrã volta a ficar visível (ciclo de vida: onCreate -> onStart -> onResume).
     * Os dados podem ter mudado noutro ecrã (valores, importação...), por isso lemo-los sempre aqui.
     */
    @Override
    protected void onResume() {
        super.onResume();
        carregarDados();
    }//onResume

    /** O Android repõe sozinho o texto da receita ao rodar: isso não conta como o utilizador a editá-la. */
    @Override
    protected void onRestoreInstanceState(Bundle pSavedInstanceState) {
        mbAPreencher = true;
        super.onRestoreInstanceState(pSavedInstanceState);
        mbAPreencher = false;
    }//onRestoreInstanceState

    /**
     * Antes de o ecrã ser destruído (por exemplo, ao rodar), guarda o que o Android não repõe sozinho:
     * o mês escolhido, a opção "somar" e se a receita foi editada.
     */
    @Override
    protected void onSaveInstanceState(Bundle pOutState) {
        super.onSaveInstanceState(pOutState);
        pOutState.putString(KEY_MES, mChave);
        pOutState.putBoolean(KEY_SOMAR, mCbSomar.isChecked());
        pOutState.putBoolean(KEY_EDITADA, mbReceitaEditada);
    }//onSaveInstanceState

    /**
     * Os dados chegaram da base de dados (chamado pela BaseActivity, no thread principal).
     * Se outro ecrã pediu um mês, abre-o; senão mostra a receita guardada (sem apagar o que o
     * utilizador está a escrever) e recalcula o plano.
     */
    @Override
    protected void aoReceberDados(Dados pDados) {
        mDados = pDados;
        if (mMesPedido != null) {
            String pedido = mMesPedido;
            mMesPedido = null;
            getIntent().removeExtra(EXTRA_MES); // para não voltar a abrir esse mês no próximo onResume
            selecionarMes(pedido);
            return;
        }
        if (!mbReceitaEditada) preencherReceita(receitaGuardadaEmTexto(mChave));
        recalcular();
    }//aoReceberDados

    // ================================================================== mês e receita

    /** Muda de mês: mostra a receita guardada e, por omissão, só os meses de hoje em diante somam aos totais. */
    void selecionarMes(String pChave) {
        mChave = pChave;
        mbReceitaEditada = false;
        mCbSomar.setChecked(pChave.compareTo(mHoje) >= 0); // "2026-12" >= "2026-11": as chaves ordenam-se como texto
        preencherReceita(mDados == null ? "" : receitaGuardadaEmTexto(pChave));
        recalcular();
    }//selecionarMes

    /**
     * 2026-12-09 - enche o Spinner do mês com os 12 nomes no idioma da app ("Janeiro", "Fevereiro"...).
     * Trio do Spinner: {visualização = Spinner, intermediário = ArrayAdapter, dados = lista de nomes}.
     */
    void popularSpinnerMeses() {
        Locale idioma = getResources().getConfiguration().getLocales().get(0);
        List<String> nomes = new ArrayList<>();
        for (Month m : Month.values()) {
            String nome = m.getDisplayName(TextStyle.FULL_STANDALONE, idioma);
            nomes.add(nome.substring(0, 1).toUpperCase(idioma) + nome.substring(1)); // primeira letra maiúscula
        }
        ArrayAdapter<String> ad = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, nomes);
        ad.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        mSpMesReceita.setAdapter(ad);
    }//popularSpinnerMeses

    /**
     * 2026-12-09 - põe os dois Spinner no mês aberto (mChave). Chamado sempre que o mês muda por outro
     * caminho (setas, "Hoje", diálogo, Histórico, notificação), para o cartão da receita dizer sempre a verdade.
     * Os anos vão de 5 anos antes de hoje (ou do primeiro ano com dados, se for mais antigo) até 5 anos depois;
     * a lista só é refeita quando esse intervalo muda.
     */
    void sincronizarMesAno() {
        YearMonth aberto = YearMonth.parse(mChave);
        int anoHoje = LocalDate.now().getYear();
        int primeiro = Math.min(anoHoje - 5, aberto.getYear());
        int ultimo = Math.max(anoHoje + 5, aberto.getYear());
        if (mDados != null && !mDados.meses.isEmpty()) {
            primeiro = Math.min(primeiro, YearMonth.parse(mDados.meses.firstKey()).getYear());
            ultimo = Math.max(ultimo, YearMonth.parse(mDados.meses.lastKey()).getYear());
        }

        boolean bOutroIntervalo = mAnos.isEmpty() || mAnos.get(0) != primeiro || mAnos.get(mAnos.size() - 1) != ultimo;
        if (bOutroIntervalo) {
            mAnos.clear();
            List<String> textos = new ArrayList<>();
            for (int a = primeiro; a <= ultimo; a++) {
                mAnos.add(a);
                textos.add(String.valueOf(a));
            }
            ArrayAdapter<String> ad = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, textos);
            ad.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
            mSpAnoReceita.setAdapter(ad);
        }

        // setSelection(posição, false): muda sem animação; o listener vê que é o mês já aberto e não faz nada
        mSpMesReceita.setSelection(aberto.getMonthValue() - 1, false);
        mSpAnoReceita.setSelection(mAnos.indexOf(aberto.getYear()), false);
    }//sincronizarMesAno

    /** Escreve a receita no campo sem a marcar como editada pelo utilizador. */
    void preencherReceita(String pTexto) {
        mbAPreencher = true;
        if (!pTexto.contentEquals(mEtReceita.getText())) mEtReceita.setText(pTexto);
        mbAPreencher = false;
    }//preencherReceita

    /** A receita guardada para um mês, em texto para o campo ("" se não houver). */
    String receitaGuardadaEmTexto(String pChave) {
        Dados.Mes mes = mDados == null ? null : mDados.meses.get(pChave);
        boolean bSemReceita = mes == null || mes.receita() <= 0;
        return bSemReceita ? "" : Fmt.paraCampo(mes.receita());
    }//receitaGuardadaEmTexto

    /** O valor escrito no campo da receita (0 se estiver vazio ou não for um número). */
    double receitaEscrita() {
        Double valor = Fmt.lerNumero(mEtReceita.getText().toString());
        return valor == null ? 0 : valor;
    }//receitaEscrita

    // ================================================================== ações (gravam na base de dados)

    /*
     * Todas as ações seguem o mesmo padrão:
     *   mRepo.executar( operação , resposta )
     * A operação (uma lambda que chama o domain) corre FORA do thread principal, num Executor
     * (como o MyModernAsyncTask da aula do async); a resposta volta ao thread principal com um Handler
     * e atualiza o ecrã. Assim a app nunca "congela" enquanto grava (evita ANR, objetivo O6 da FUC).
     * Copiamos os valores para variáveis locais (chave, receita) antes, porque a lambda corre mais tarde.
     */

    /** Guarda a receita do mês e atualiza o ecrã. */
    void guardarReceita() {
        String chave = mChave;
        double receita = receitaEscrita();
        mRepo.executar(
            d -> Operacoes.guardarReceita(d, chave, receita, PainelRepository.agora()),
            resposta(novos -> {
                mbReceitaEditada = false;
                mDados = novos;
                recalcular();
            })
        );
    }//guardarReceita

    /**
     * Guarda que tipos de ativo do mês já foram investidos.
     * Se escolheu todos os que faltavam, regista o mês inteiro (marcarInvestido);
     * senão marca só esses e desmarca os que deixou de escolher (definirInvestidos).
     * A opção "somar aos totais" vale para o mês todo.
     */
    void guardarInvestidos(Set<String> pEscolhidos, boolean pbTodos) {
        String chave = mChave;
        double receita = receitaEscrita();
        boolean bSomar = mCbSomar.isChecked();
        boolean bCompleto = mPlano.mes().jaInvestido();
        mRepo.executar(
            d -> pbTodos && !bCompleto
                ? Operacoes.marcarInvestido(d, chave, receita, bSomar, PainelRepository.agora())
                : Operacoes.definirInvestidos(d, chave, receita, pEscolhidos, bSomar, PainelRepository.agora()),
            resposta(novos -> {
                mbReceitaEditada = false;
                mDados = novos;
                recalcular();
            })
        );
    }//guardarInvestidos

    /** Anula o "Já investi" do mês (desmarca tudo) e atualiza o ecrã. */
    void anular() {
        String chave = mChave;
        mRepo.executar(
            d -> Operacoes.desfazerInvestido(d, chave, PainelRepository.agora()),
            resposta(novos -> {
                mDados = novos;
                recalcular();
            })
        );
    }//anular

    // ================================================================== diálogos

    /**
     * Escolher o mês numa escala maior: um diálogo (AlertDialog) com o ano, setas para mudar de ano
     * e os 12 meses numa grelha. O layout do diálogo (dialogo_mes_ano.xml) é "inflado" (inflate)
     * para um objeto View e dado ao diálogo com setView.
     */
    void escolherMes() {
        View conteudo = getLayoutInflater().inflate(R.layout.dialogo_mes_ano, null);
        AlertDialog dialogo = new MaterialAlertDialogBuilder(this)
            .setTitle(R.string.escolher_mes)
            .setView(conteudo)
            .setNegativeButton(R.string.cancelar, null)
            .create();

        // o ano tem de poder mudar dentro das lambdas: um array de 1 posição é uma "caixa" mutável
        int[] ano = {YearMonth.parse(mChave).getYear()};
        conteudo.findViewById(R.id.idBtnAnoAnterior).setOnClickListener(v -> {
            ano[0]--;
            desenharAno(conteudo, ano[0], dialogo);
        });
        conteudo.findViewById(R.id.idBtnAnoSeguinte).setOnClickListener(v -> {
            ano[0]++;
            desenharAno(conteudo, ano[0], dialogo);
        });
        desenharAno(conteudo, ano[0], dialogo);
        dialogo.show();
    }//escolherMes

    /**
     * Preenche o diálogo para um ano: título, setas com os anos vizinhos, os 12 botões dos meses
     * (criados no código, um a um) e o resumo do ano (quanto recebeu e investiu).
     * Cores: o mês aberto fica verde-escuro; os meses com dados ficam verde-claro; o mês de hoje fica a negrito.
     */
    void desenharAno(View pConteudo, int pAno, AlertDialog pDialogo) {
        ((TextView) pConteudo.findViewById(R.id.idTvAno)).setText(String.valueOf(pAno));
        ((Button) pConteudo.findViewById(R.id.idBtnAnoAnterior)).setText(getString(R.string.ano_anterior_botao, pAno - 1));
        ((Button) pConteudo.findViewById(R.id.idBtnAnoSeguinte)).setText(getString(R.string.ano_seguinte_botao, pAno + 1));

        GridLayout grelha = pConteudo.findViewById(R.id.idGradeMeses);
        grelha.removeAllViews();
        Locale idioma = getResources().getConfiguration().getLocales().get(0);
        double recebido = 0;
        double investido = 0;

        for (int m = 1; m <= 12; m++) {
            String chave = YearMonth.of(pAno, m).toString();
            Dados.Mes registado = mDados == null ? null : mDados.meses.get(chave);
            boolean bTemDados = registado != null && (registado.receita() > 0 || registado.algumInvestido());
            if (registado != null) {
                recebido += registado.receita();
                if (registado.algumInvestido()) investido += registado.investido();
            }

            // um botão por mês, com o estilo "contorno" do Material 3
            MaterialButton b = new MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
            b.setText(Tempo.mesCurto(m, idioma));
            b.setTag("mes_" + m);                          // etiqueta usada pelos testes para encontrar o botão
            b.setContentDescription(Tempo.rotuloMes(chave)); // o que o leitor de ecrã diz (acessibilidade)
            if (chave.equals(mChave)) {
                b.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(this, R.color.primaria)));
                b.setTextColor(ContextCompat.getColor(this, R.color.sobre_primaria));
            }
            else if (bTemDados) {
                b.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(this, R.color.menta)));
                b.setTextColor(ContextCompat.getColor(this, R.color.tinta));
            }
            if (chave.equals(mHoje)) b.setTypeface(b.getTypeface(), Typeface.BOLD);

            // GridLayout: cada botão ocupa uma coluna com o mesmo peso (1f), para ficarem todos da mesma largura
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams(
                GridLayout.spec(GridLayout.UNDEFINED), GridLayout.spec(GridLayout.UNDEFINED, 1f));
            lp.width = 0;
            int margem = Math.round(3 * getResources().getDisplayMetrics().density); // 3dp em píxeis
            lp.setMargins(margem, 0, margem, 0);
            b.setLayoutParams(lp);

            b.setOnClickListener(v -> {
                pDialogo.dismiss();
                selecionarMes(chave);
            });
            grelha.addView(b);
        }

        boolean bAnoComDados = recebido > 0 || investido > 0;
        ((TextView) pConteudo.findViewById(R.id.idTvResumoAno)).setText(bAnoComDados
            ? getString(R.string.resumo_ano_dialogo, pAno, Fmt.eur(recebido), Fmt.eur(investido))
            : getString(R.string.resumo_ano_vazio, pAno));
    }//desenharAno

    /**
     * "Já investi": diálogo com uma caixa de escolha (setMultiChoiceItems) por cada tipo de ativo com valor
     * a investir. Há três casos (2026-12-13, depois de experimentar no telemóvel):
     * <ul>
     *   <li>mês sem nada marcado ("Já investi"): aparecem todos, já escolhidos; desmarca o que ainda não investiu;</li>
     *   <li>mês em parte ("Já investi mais"): aparecem SÓ os que faltam, já escolhidos, e o que escolher
     *       é ACRESCENTADO ao que já estava marcado (antes apareciam todos e quem desmarcava um tipo já
     *       investido anulava-o sem querer);</li>
     *   <li>corrigir ({@code pbCorrigir}: "Alterar" ou "Corrigir o que marquei"): aparecem todos com o estado
     *       atual e fica exatamente o que estiver escolhido (desmarcar anula esse tipo).</li>
     * </ul>
     * Só tem dois botões (Guardar e Cancelar): com um terceiro, o Android empilhava-os na vertical.
     */
    void escolherInvestidos(boolean pbCorrigir) {
        if (mPlano == null) return;

        boolean bComecado = mPlano.mes().jaInvestido() || mPlano.mes().parcial();
        boolean bSoOsQueFaltam = bComecado && !pbCorrigir;

        // os tipos com valor a investir (no modo "mais", só os que faltam), do maior para o menor
        List<Plano.DestinoPlano> lista = new ArrayList<>();
        Set<String> jaFeitos = new LinkedHashSet<>();
        for (Plano.DestinoPlano destino : mPlano.destinos()) {
            if (destino.aporte() <= 0) continue;
            if (destino.feito()) jaFeitos.add(destino.id());
            if (bSoOsQueFaltam && destino.feito()) continue;
            lista.add(destino);
        }
        if (lista.isEmpty()) return;
        lista.sort((x, y) -> Double.compare(y.aporte(), x.aporte()));

        String[] rotulos = new String[lista.size()];
        boolean[] marcados = new boolean[lista.size()];
        for (int i = 0; i < lista.size(); i++) {
            Plano.DestinoPlano destino = lista.get(i);
            rotulos[i] = Rotulos.pilar(this, destino.id(), destino.nome()) + " · " + Fmt.eur(destino.aporte());
            // a corrigir: o estado atual; nos outros casos vêm todos escolhidos
            marcados[i] = pbCorrigir && bComecado ? destino.feito() : true;
        }

        int titulo = pbCorrigir && bComecado ? R.string.corrigir_investido_titulo
            : bSoOsQueFaltam ? R.string.investir_mais_titulo : R.string.investir_titulo;

        new MaterialAlertDialogBuilder(this)
            .setTitle(getString(titulo, mPlano.mes().rotulo()))
            .setMultiChoiceItems(rotulos, marcados, (d, i, bEscolhido) -> marcados[i] = bEscolhido)
            .setPositiveButton(R.string.guardar, (d, i) -> {
                // no modo "mais" parte-se do que já estava marcado; nos outros parte-se do zero
                Set<String> escolhidos = new LinkedHashSet<>(bSoOsQueFaltam ? jaFeitos : Set.of());
                boolean bTodos = true;
                boolean bAlgumNovo = false;
                for (int j = 0; j < marcados.length; j++) {
                    if (marcados[j]) {
                        escolhidos.add(lista.get(j).id());
                        bAlgumNovo = true;
                    } else {
                        bTodos = false;
                    }
                }
                if (!pbCorrigir && !bAlgumNovo) return; // não escolheu nada de novo: não há nada a registar
                if (!bComecado && escolhidos.isEmpty()) return;
                guardarInvestidos(escolhidos, bTodos);
            })
            .setNegativeButton(R.string.cancelar, null)
            .show();
    }//escolherInvestidos

    /** Pede confirmação antes de anular o investimento do mês (ação que apaga o registo). */
    void confirmarAnular() {
        if (mPlano == null) return;
        String extra = mPlano.mes().somado() ? getString(R.string.confirmar_anular_somado) : "";
        new MaterialAlertDialogBuilder(this)
            .setMessage(getString(R.string.confirmar_anular, mPlano.mes().rotulo(), extra))
            .setPositiveButton(R.string.confirmar, (d, i) -> anular())
            .setNegativeButton(R.string.cancelar, null)
            .show();
    }//confirmarAnular

    /** Partilha o resumo do mês com outra app (Intent implícito ACTION_SEND: ver classe Partilha). */
    @Override
    protected void partilhar() {
        boolean bSemDados = mPlano == null || mPlano.receita() <= 0;
        if (bSemDados) {
            mensagem(R.string.partilha_sem_dados);
            return;
        }
        boolean bEnviou = Partilha.enviar(this, Partilha.resumo(this, mPlano));
        if (!bEnviou) mensagem(R.string.partilha_sem_apps);
    }//partilhar

    // ================================================================== mostrar no ecrã

    /** Recalcula o plano com a receita escrita (domain.PlanoService) e redesenha o ecrã. */
    void recalcular() {
        if (mDados == null) return; // os dados ainda não chegaram

        double receita = receitaEscrita();
        mPlano = PlanoService.calcular(mDados, mDados.protocolo(), mChave, receita);

        Dados.Mes guardado = mDados.meses.get(mChave);
        double receitaGuardada = guardado == null ? 0 : guardado.receita();
        boolean bComecado = mPlano.mes().jaInvestido() || mPlano.mes().parcial();
        // o botão "Guardar" só aparece se a receita escrita for diferente da guardada
        boolean bAlterada = !bComecado && Math.abs(receita - receitaGuardada) > 1e-9;

        mbEHoje = mChave.equals(mHoje);
        mbFuturo = mChave.compareTo(mHoje) > 0;
        mostrar(bAlterada);
    }//recalcular

    /**
     * Atualiza o ecrã todo a partir do plano: título, cartão do mês registado, divisão da receita,
     * onde investir, avisos e histórico. Os cartões (MaterialCardView) aparecem e desaparecem com
     * setVisibility(VISIBLE / GONE).
     */
    void mostrar(boolean pbAlterada) {
        Plano p = mPlano;
        Plano.MesInfo mes = p.mes();
        boolean bInvestido = mes.jaInvestido();
        boolean bParcial = mes.parcial();
        boolean bTemReceita = p.receita() > 0; // a divisão vê-se sempre que há receita, mesmo depois de investir

        // cabeçalho
        texto(R.id.idTvTitulo, mbEHoje ? getString(R.string.este_mes) : mes.rotulo());
        texto(R.id.idTvSubtitulo, mbEHoje ? mes.rotulo() : getString(mbFuturo ? R.string.mes_futuro : R.string.mes_passado));
        ((Button) findViewById(R.id.idBtnEscolherMes)).setText(mes.rotulo());
        sincronizarMesAno();
        visivel(R.id.idBtnHoje, !mbEHoje);
        texto(R.id.idTvPerguntaReceita, getString(R.string.quanto_recebeu, mes.rotulo()));
        // depois de marcar o primeiro tipo, o plano do mês fica fixo: a receita já não se muda
        mEtReceita.setEnabled(!bInvestido && !bParcial);
        visivel(R.id.idBtnGuardarReceita, pbAlterada);

        // cartão "mês registado"
        visivel(R.id.idCardInvestido, bInvestido);
        if (bInvestido) {
            texto(R.id.idTvInvestidoTitulo, getString(R.string.mes_registado, mes.rotulo()));
            // "ETFs Core 300 €, Ações 100 €" (stream: filtra os valores > 0, transforma em texto e junta com vírgulas)
            String onde = mes.aportes() == null ? "" : mes.aportes().entrySet().stream()
                .filter(x -> x.getValue() > 0)
                .map((Map.Entry<String, Double> x) -> nomeDoTipo(p, x.getKey()) + " " + Fmt.eur(x.getValue()))
                .collect(Collectors.joining(", "));
            String texto = getString(R.string.mes_registado_texto, Fmt.eur(mes.investido()),
                onde.isEmpty() ? getString(R.string.nada) : onde);
            if (!mes.somado()) texto += " " + getString(R.string.totais_nao_alterados);
            texto(R.id.idTvInvestidoTexto, texto);
        }

        // cartão "divisão da receita"
        visivel(R.id.idCardDivisao, bTemReceita);
        if (bTemReceita) preencherDivisao(p);

        // cartão "onde investir"
        boolean bInveste = !bInvestido && bTemReceita && p.investir() > 0;
        visivel(R.id.idCardInvestir, bInveste);
        visivel(R.id.idCardSemInvestimento, !bInvestido && bTemReceita && !bInveste);
        if (bInveste) mostrarOndeInvestir(p, mes, bParcial);

        // avisos e histórico
        preencherAvisos(p.avisos());
        visivel(R.id.idCardHistorico, !p.historico().isEmpty());
        mAdHistorico.definirChaveAberta(mes.chave());
        mAdHistorico.clear();
        mAdHistorico.addAll(p.historico());
        Listas.preencher(mLlHistorico, mAdHistorico);
    }//mostrar

    /** O cartão "onde investir": a lista de tipos de ativo (com o adapter) e o estado do "Já investi". */
    void mostrarOndeInvestir(Plano pPlano, Plano.MesInfo pMes, boolean pbParcial) {
        texto(R.id.idTvOndeInvestir, getString(R.string.onde_investir, Fmt.eur(pPlano.investir())));

        // trio {visualização = LinearLayout, intermediário = DestinosAdapter, dados = lista de destinos}
        List<Plano.DestinoPlano> ordenados = new ArrayList<>(pPlano.destinos());
        ordenados.sort((x, y) -> Double.compare(y.aporte(), x.aporte()));
        mAdDestinos.clear();
        mAdDestinos.addAll(ordenados);
        Listas.preencher(mLlDestinos, mAdDestinos);

        String somarTexto = getString(R.string.somar_aos_totais);
        if (!mbEHoje && !mbFuturo) somarTexto += " " + getString(R.string.somar_passado);
        mCbSomar.setText(somarTexto);

        // com parte já marcada, a escolha de somar já foi feita: em vez da caixa, mostra-se o progresso
        mCbSomar.setVisibility(pbParcial ? View.GONE : View.VISIBLE);
        visivel(R.id.idTvParcial, pbParcial);
        if (pbParcial) {
            String falta = pPlano.destinos().stream()
                .filter(x -> x.aporte() > 0 && !x.feito())
                .map(x -> Rotulos.pilar(this, x.id(), x.nome()))
                .collect(Collectors.joining(", "));
            texto(R.id.idTvParcial,
                getString(R.string.investido_parcial, Fmt.eur(pMes.investido()), Fmt.eur(pPlano.investir()), falta)
                    + " " + getString(pMes.somado() ? R.string.investido_parcial_somado : R.string.investido_parcial_nao_somado));
        }
        ((Button) findViewById(R.id.idBtnInvestir)).setText(pbParcial ? R.string.ja_investi_mais : R.string.ja_investi);
        // num mês em parte, "Corrigir o que marquei" abre a lista toda para desmarcar um tipo marcado por engano
        visivel(R.id.idBtnCorrigirParcial, pbParcial);
    }//mostrarOndeInvestir

    /** Escreve um texto numa TextView, pelo id. */
    void texto(int pId, String pTexto) {
        ((TextView) findViewById(pId)).setText(pTexto);
    }//texto

    /** Mostra (VISIBLE) ou esconde (GONE: não ocupa espaço) uma View, pelo id. */
    void visivel(int pId, boolean pbVisivel) {
        findViewById(pId).setVisibility(pbVisivel ? View.VISIBLE : View.GONE);
    }//visivel

    /** O nome de um tipo de ativo, no idioma atual (ou o nome que o utilizador lhe deu). */
    String nomeDoTipo(Plano pPlano, String pId) {
        String alternativa = pPlano.destinos().stream()
            .filter(d -> d.id().equals(pId))
            .map(Plano.DestinoPlano::nome)
            .findFirst()
            .orElse(pId);
        return Rotulos.pilar(this, pId, alternativa);
    }//nomeDoTipo

    /**
     * Desenha a barra colorida (uma View por parte, com largura proporcional: layout_weight = percentagem)
     * e a lista da divisão (necessidades, desejos, fundo, investir...), com o layout item_linha_divisao.
     */
    void preencherDivisao(Plano pPlano) {
        mLlBarraDivisao.removeAllViews();
        mLlDivisao.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(this);

        for (Plano.Linha l : pPlano.divisao()) {
            int cor = Cores.divisao(this, l.id());

            View parte = new View(this);
            parte.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, (float) l.pct()));
            parte.setBackgroundColor(cor);
            mLlBarraDivisao.addView(parte);

            View linha = inflater.inflate(R.layout.item_linha_divisao, mLlDivisao, false);
            linha.findViewById(R.id.idCor).setBackgroundColor(cor);
            // 1 casa decimal só se a percentagem não for inteira (12,5 % mas 50 %)
            int casas = Math.abs(l.pct() * 100 - Math.round(l.pct() * 100)) > 1e-6 ? 1 : 0;
            ((TextView) linha.findViewById(R.id.idTvNome)).setText(
                getString(R.string.nome_e_percentagem, Rotulos.linha(this, l.id(), l.nome()), Fmt.pct(l.pct(), casas)));
            ((TextView) linha.findViewById(R.id.idTvValor)).setText(Fmt.eur(l.valor()));
            mLlDivisao.addView(linha);
        }
    }//preencherDivisao

    /** Cria no código uma caixa (TextView) por cada aviso do plano; alguns levam ao ecrã "Os meus valores". */
    void preencherAvisos(List<Aviso> pAvisos) {
        mLlAvisos.removeAllViews();
        float densidade = getResources().getDisplayMetrics().density; // para converter dp em píxeis

        for (Aviso aviso : pAvisos) {
            TextView tv = new TextView(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = (int) (12 * densidade);
            tv.setLayoutParams(lp);
            int espaco = (int) (12 * densidade);
            tv.setPadding(espaco, espaco, espaco, espaco);
            tv.setBackgroundColor(ContextCompat.getColor(this, R.color.aviso_fundo));
            tv.setTextColor(ContextCompat.getColor(this, R.color.aviso_texto));

            // o aviso traz o id do texto (@StringRes) e os argumentos; o texto vem do strings.xml no idioma atual
            String texto = aviso.args().length == 0 ? getString(aviso.recurso()) : getString(aviso.recurso(), aviso.args());
            if (aviso.abrirValores()) {
                tv.setText(getString(R.string.aviso_e_ligacao, texto, getString(R.string.aviso_abrir_valores)));
                tv.setOnClickListener(v -> irPara(VALORES));
            }
            else {
                tv.setText(texto);
            }
            mLlAvisos.addView(tv);
        }
    }//preencherAvisos
}//MainActivity
