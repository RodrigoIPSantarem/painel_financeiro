package pt.painelfinanceiro.app.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.Spinner;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import pt.painelfinanceiro.app.Preferencias;
import pt.painelfinanceiro.app.R;
import pt.painelfinanceiro.app.domain.Dados;
import pt.painelfinanceiro.app.domain.Desempenho;
import pt.painelfinanceiro.app.domain.Ordenacao;

/*
 * HistoricoActivity.java
 *
 * Ecrã "Histórico": todos os meses registados, agrupados por ano, numa LISTVIEW (matéria das aulas).
 *
 * O TRIO DA LISTVIEW (como o professor ensinou): {visualização, intermediário, dados}
 *  - visualização  = mLvHistorico (a ListView do layout);
 *  - intermediário = mAd (HistoricoAnosAdapter, que transforma cada item numa linha desenhada);
 *  - dados         = mItens (a lista de anos e meses).
 * Quando os dados mudam: mAd.clear() + mAd.addAll(...) e a ListView redesenha-se.
 * A ListView tem DOIS tipos de linha: o cabeçalho de um ano e um mês (getViewTypeCount no adapter).
 *
 * PREPARADO PARA MUITOS ANOS DE UTILIZAÇÃO (2026-11-30):
 *  - o utilizador escolhe a ordem (mais recentes, mais antigos, maior receita, maior investimento),
 *    guardada nas SharedPreferences;
 *  - cada ano abre e fecha com um toque no cabeçalho (OnItemClickListener); por omissão só o ano mais
 *    recente está aberto, para a lista não ter centenas de linhas;
 *  - os anos abertos sobrevivem à rotação do ecrã (Bundle em onSaveInstanceState).
 *
 * "Abrir" num mês volta ao ecrã "Este mês" já nesse mês: Intent explícito com o extra EXTRA_MES.
 */
public class HistoricoActivity extends BaseActivity {
    // 2026-11-30
    // trio da ListView = {visualização, intermediário|adapter, dados}
    ListView mLvHistorico;
    HistoricoAnosAdapter mAd;
    List<HistoricoAnosAdapter.Item> mItens = new ArrayList<>();

    TextView mTvTotal, mTvVazio;
    Spinner mSpOrdem;

    // os dados lidos, a ordem escolhida e os anos abertos
    Dados mDados;
    int mOrdem;
    Set<Integer> mAnosAbertos = new HashSet<>();
    boolean mbAbertosDefinidos; // falso até se abrir o ano mais recente pela primeira vez

    // para guardar o estado ao rodar o ecrã
    public final static String KEY_ANOS_ABERTOS = "KEY_ANOS_ABERTOS";

    /** O separador da barra de navegação que fica destacado neste ecrã. */
    @Override
    protected int separador() {
        return HISTORICO;
    }//separador

    /** Mudar a ordem na Spinner: guarda a escolha e volta a montar a lista. */
    AdapterView.OnItemSelectedListener mSpOrdemHandler =
    new AdapterView.OnItemSelectedListener() {
        @Override
        public void onItemSelected
        (
            AdapterView<?> pPai,
            View pVista,
            int pPosicao,
            long pId
        )
        {
            boolean bMudou = pPosicao != mOrdem;
            if (bMudou) {
                mOrdem = pPosicao;
                Preferencias.definirOrdemHistorico(HistoricoActivity.this, mOrdem);
                mostrar();
            }
        }//onItemSelected

        @Override
        public void onNothingSelected(AdapterView<?> pPai) {
            // nada a fazer
        }//onNothingSelected
    };//mSpOrdemHandler

    /** Tocar no cabeçalho de um ano abre ou fecha os seus meses. Os meses abrem-se no botão "Abrir". */
    AdapterView.OnItemClickListener mLvHandler =
    new AdapterView.OnItemClickListener() {
        @Override
        public void onItemClick
        (
            AdapterView<?> pPai,
            View pVista,
            int pPosicao,
            long pId
        )
        {
            HistoricoAnosAdapter.Item it = mAd.getItem(pPosicao);
            boolean bAno = it != null && it.eAno();
            if (bAno) alternarAno(it.ano.ano());
        }//onItemClick
    };//mLvHandler

    /** Prepara o ecrã: o layout, as vistas e os comportamentos (ver {@link #init(Bundle)}). */
    @Override
    protected void onCreate(Bundle pEstado) {
        super.onCreate(pEstado);
        iniciar(R.layout.activity_historico, pEstado);
        init(pEstado);
    }//onCreate

    /** 1 - ligações às vistas; 2 - comportamentos; 3 - respeitar a ordem guardada e o estado antes de rodar. */
    void init(Bundle pEstado) {
        // 1 - bindings
        mTvTotal = findViewById(R.id.idTvTotal);
        mTvVazio = findViewById(R.id.idTvVazio);
        mSpOrdem = findViewById(R.id.idSpOrdemHistorico);
        mLvHistorico = findViewById(R.id.idLvHistorico);
        // o adapter recebe a ação do botão "Abrir" de cada mês (referência ao método abrirMes)
        mAd = new HistoricoAnosAdapter(this, this::abrirMes);
        mLvHistorico.setAdapter(mAd); // liga a visualização ao intermediário

        // 2 - behaviors
        mLvHistorico.setOnItemClickListener(mLvHandler);

        // 3 - preferências e estado
        mOrdem = Preferencias.ordemHistorico(this);
        if (pEstado != null && pEstado.containsKey(KEY_ANOS_ABERTOS)) {
            for (int ano : pEstado.getIntArray(KEY_ANOS_ABERTOS)) mAnosAbertos.add(ano);
            mbAbertosDefinidos = true;
        }
        String[] ordens = {
            getString(R.string.ordem_recentes),
            getString(R.string.ordem_antigos),
            getString(R.string.ordem_maior_receita),
            getString(R.string.ordem_maior_investimento)
        };
        mSpOrdem.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, ordens));
        mSpOrdem.setSelection(mOrdem);
        mSpOrdem.setOnItemSelectedListener(mSpOrdemHandler);
    }//init

    /** Guarda os anos abertos, para a rotação não os fechar (a ordem já está nas preferências). */
    @Override
    protected void onSaveInstanceState(Bundle pSaida) {
        super.onSaveInstanceState(pSaida);
        int[] abertos = new int[mAnosAbertos.size()];
        int i = 0;
        for (int ano : mAnosAbertos) abertos[i++] = ano;
        pSaida.putIntArray(KEY_ANOS_ABERTOS, abertos);
    }//onSaveInstanceState

    /** Volta a ler os dados sempre que o ecrã reaparece. */
    @Override
    protected void onResume() {
        super.onResume();
        carregarDados();
    }//onResume

    /** "Abrir": volta ao ecrã "Este mês" já nesse mês (Intent com um extra). */
    void abrirMes(String pChave) {
        Intent intent = new Intent(this, MainActivity.class);
        intent.putExtra(MainActivity.EXTRA_MES, pChave);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        startActivity(intent);
    }//abrirMes

    /** Abre um ano fechado ou fecha um ano aberto. */
    void alternarAno(int pAno) {
        // remove() devolve false se o ano não estava no conjunto (estava fechado): então abre-se
        if (!mAnosAbertos.remove(pAno)) mAnosAbertos.add(pAno);
        mostrar();
    }//alternarAno

    /** Os dados chegaram: da primeira vez abre só o ano mais recente; depois mostra a lista. */
    @Override
    protected void aoReceberDados(Dados pDados) {
        mDados = pDados;
        if (!mbAbertosDefinidos && !pDados.meses.isEmpty()) {
            // meses é um TreeMap ordenado pela chave "2026-12": lastKey() é o mês mais recente; os 4 primeiros caracteres são o ano
            mAnosAbertos.add(Integer.parseInt(pDados.meses.lastKey().substring(0, 4)));
            mbAbertosDefinidos = true;
        }
        mostrar();
    }//aoReceberDados

    /** Calcula o resumo por ano, enche a lista e mostra o total recebido e investido desde o início. */
    void mostrar() {
        if (mDados == null) return;
        Desempenho.Resumo r = Desempenho.calcular(mDados);
        mItens = montar(mDados, r, mOrdem, mAnosAbertos);
        mAd.clear();
        mAd.addAll(mItens);
        mTvVazio.setVisibility(mItens.isEmpty() ? View.VISIBLE : View.GONE);
        mTvTotal.setText(getString(R.string.total_desde_inicio, Fmt.eur(r.receitaTotal()), Fmt.eur(r.investidoNosMeses())));
    }//mostrar

    /**
     * O cabeçalho de cada ano (pela ordem escolhida) e, se o ano estiver aberto, os seus meses com receita
     * ou investimento, também pela ordem escolhida.
     *
     * @param pAbertos os anos cujos meses aparecem
     */
    static List<HistoricoAnosAdapter.Item> montar
    (
        Dados pDados,
        Desempenho.Resumo pResumo,
        int pOrdem,
        Set<Integer> pAbertos
    )
    {
        List<HistoricoAnosAdapter.Item> itens = new ArrayList<>();
        for (Desempenho.Ano ano : Ordenacao.ordenarAnos(pResumo.anos(), pOrdem)) {
            boolean bAberto = pAbertos.contains(ano.ano());
            itens.add(new HistoricoAnosAdapter.Item(ano, null, 0, null, bAberto));
            if (!bAberto) continue;

            List<Map.Entry<String, Dados.Mes>> doAno = new ArrayList<>();
            for (Map.Entry<String, Dados.Mes> e : pDados.meses.entrySet()) {
                boolean bDoAno = e.getKey().startsWith(ano.ano() + "-");
                boolean bComDados = e.getValue().receita() > 0 || e.getValue().algumInvestido();
                if (bDoAno && bComDados) doAno.add(e);
            }
            for (Map.Entry<String, Dados.Mes> e : Ordenacao.ordenarMeses(doAno, pOrdem)) {
                Dados.Mes m = e.getValue();
                itens.add(new HistoricoAnosAdapter.Item(null, e.getKey(), m.receita(), m.investido(), false));
            }
        }
        return itens;
    }//montar
}//HistoricoActivity
