package pt.painelfinanceiro.app.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.List;

import pt.painelfinanceiro.app.Preferencias;
import pt.painelfinanceiro.app.R;
import pt.painelfinanceiro.app.domain.Dados;
import pt.painelfinanceiro.app.domain.Desempenho;
import pt.painelfinanceiro.app.domain.Operacoes;
import pt.painelfinanceiro.app.domain.Ordenacao;
import pt.painelfinanceiro.app.domain.Tempo;

/*
 * RentabilidadeActivity.java
 *
 * Ecrã "Rentabilidade": quanto rendeu o dinheiro investido ao longo dos anos.
 *  - Resumo: valor atual, capital investido, ganho, rentabilidade acumulada e do último período;
 *  - Gráfico de barras (GraficoBarrasView, uma View desenhada por nós com Canvas): investido vs valor;
 *  - Lista dos registos (31 de dezembro, aniversários), cada um com "Editar" e "Remover".
 * Os cálculos (rentabilidade por período, encadeada) estão em domain.Desempenho, em Java puro.
 *
 * PREPARADO PARA MUITOS ANOS DE UTILIZAÇÃO (2026-11-30):
 *  - a lista ordena-se como o utilizador quiser (Spinner); a escolha fica nas SharedPreferences;
 *  - mostra só os primeiros 10 registos (Ordenacao.LIMITE_REGISTOS) até pedir "Mostrar todos";
 *  - o gráfico mostra só os 10 mais recentes, para as barras não ficarem finas demais.
 *
 * Navegação: "Novo registo" e "Editar" abrem o RegistoActivity com um Intent explícito;
 * ao editar, a data do registo segue no Intent como extra (putExtra).
 */
public class RentabilidadeActivity extends BaseActivity {
    // 2026-11-30
    // trio da lista = {visualização, intermediário|adapter, dados}
    LinearLayout mListaRegistos;
    RegistosAdapter mAdRegistos;
    List<Desempenho.Linha> mLinhas = new ArrayList<>();

    GraficoBarrasView mGrafico;
    TextView mTvGraficoNota;
    Spinner mSpOrdem;
    Button mBtnMostrarTodos;

    // a ordem escolhida e se o utilizador pediu para ver todos os registos
    int mOrdem;
    boolean mbTodos;

    // para guardar o estado ao rodar o ecrã
    public final static String KEY_TODOS = "KEY_TODOS";

    /** O separador da barra de navegação que fica destacado neste ecrã. */
    @Override
    protected int separador() {
        return RENTABILIDADE;
    }//separador

    /** Mudar a ordem na Spinner: guarda a escolha e volta a encher a lista. */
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
                Preferencias.definirOrdemRegistos(RentabilidadeActivity.this, mOrdem);
                mostrarLista();
            }
        }//onItemSelected

        @Override
        public void onNothingSelected(AdapterView<?> pPai) {
            // nada a fazer
        }//onNothingSelected
    };//mSpOrdemHandler

    /** Os botões deste ecrã: "Novo registo" e "Mostrar todos / Mostrar menos". */
    View.OnClickListener mBtnHandler =
    new View.OnClickListener() {
        @Override
        public void onClick(View pVista) {
            boolean bNovo, bTodos;
            bNovo = pVista.getId() == R.id.idBtnNovo;
            bTodos = pVista.getId() == R.id.idBtnMostrarTodos;

            if (bNovo) novoRegisto();
            if (bTodos) alternarTodos();
        }//onClick
    };//mBtnHandler

    /** Prepara o ecrã: o layout, as vistas e os comportamentos (ver {@link #init(Bundle)}). */
    @Override
    protected void onCreate(Bundle pEstado) {
        super.onCreate(pEstado);
        iniciar(R.layout.activity_rentabilidade, pEstado);
        init(pEstado);
    }//onCreate

    /** 1 - ligações às vistas; 2 - comportamentos; 3 - respeitar a ordem guardada nas preferências. */
    void init(Bundle pEstado) {
        // 1 - bindings
        mGrafico = findViewById(R.id.idGrafico);
        mTvGraficoNota = findViewById(R.id.idTvGraficoNota);
        mListaRegistos = findViewById(R.id.idListaRegistos);
        mSpOrdem = findViewById(R.id.idSpOrdemRegistos);
        mBtnMostrarTodos = findViewById(R.id.idBtnMostrarTodos);
        // o adapter recebe as ações dos botões de cada linha como referências a métodos (this::editar)
        mAdRegistos = new RegistosAdapter(this, this::editar, this::confirmarRemocao);

        // 2 - behaviors
        Button[] mesmoComportamento = {
            findViewById(R.id.idBtnNovo), mBtnMostrarTodos
        };
        for (Button b : mesmoComportamento) b.setOnClickListener(mBtnHandler);

        // 3 - a ordem escolhida da última vez (SharedPreferences) e o estado antes de rodar
        mOrdem = Preferencias.ordemRegistos(this);
        mbTodos = pEstado != null && pEstado.getBoolean(KEY_TODOS, false);
        String[] ordens = {
            getString(R.string.ordem_recentes),
            getString(R.string.ordem_antigos),
            getString(R.string.ordem_melhor_rentabilidade),
            getString(R.string.ordem_pior_rentabilidade),
            getString(R.string.ordem_maior_ganho)
        };
        // trio do Spinner: {Spinner, ArrayAdapter, array de textos}; a posição é a constante de Ordenacao
        mSpOrdem.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, ordens));
        mSpOrdem.setSelection(mOrdem);
        mSpOrdem.setOnItemSelectedListener(mSpOrdemHandler);
    }//init

    /** Guarda se o utilizador pediu para ver todos os registos (a ordem já está nas preferências). */
    @Override
    protected void onSaveInstanceState(Bundle pSaida) {
        super.onSaveInstanceState(pSaida);
        pSaida.putBoolean(KEY_TODOS, mbTodos);
    }//onSaveInstanceState

    /** Volta a ler os dados sempre que o ecrã reaparece (por exemplo, depois de guardar um registo). */
    @Override
    protected void onResume() {
        super.onResume();
        carregarDados();
    }//onResume

    /** "Novo registo": abre o ecrã do registo com um Intent explícito, sem extras. */
    void novoRegisto() {
        startActivity(new Intent(this, RegistoActivity.class));
    }//novoRegisto

    /** Abre o ecrã de registo para editar o registo de uma data (a data segue no Intent, como extra). */
    void editar(String pData) {
        Intent intent = new Intent(this, RegistoActivity.class);
        intent.putExtra(RegistoActivity.EXTRA_DATA, pData);
        startActivity(intent);
    }//editar

    /** Pede confirmação (diálogo) e, se confirmada, apaga o registo em segundo plano e redesenha o ecrã. */
    void confirmarRemocao(String pData) {
        new MaterialAlertDialogBuilder(this)
            .setMessage(getString(R.string.confirmar_remover_registo, Tempo.dataCurta(pData)))
            .setPositiveButton(R.string.remover, (d, i) -> mRepo.executar(
                dados -> Operacoes.removerRegisto(dados, pData), resposta(this::aoReceberDados)))
            .setNegativeButton(R.string.cancelar, null)
            .show();
    }//confirmarRemocao

    /** "Mostrar todos" ou "Mostrar menos". */
    void alternarTodos() {
        mbTodos = !mbTodos;
        mostrarLista();
    }//alternarTodos

    /**
     * Mostra o resumo (valor, capital investido, ganho, rentabilidade acumulada e do último período),
     * o gráfico de barras e a lista de registos pela ordem escolhida.
     */
    @Override
    protected void aoReceberDados(Dados pDados) {
        Desempenho.Resumo r = Desempenho.calcular(pDados);
        mLinhas = r.linhas();
        mostrarResumo(r);
        mostrarGrafico(r.linhas());
        mostrarLista();
    }//aoReceberDados

    /** O cartão do resumo, a partir do registo mais recente. */
    void mostrarResumo(Desempenho.Resumo pResumo) {
        Desempenho.Linha ultima = pResumo.ultima();
        if (ultima == null) {
            texto(R.id.idTvValor, "—");
            texto(R.id.idTvInvestido, "—");
            texto(R.id.idTvGanho, "—");
            texto(R.id.idTvAcumulada, "—");
            texto(R.id.idTvUltimo, "—");
            texto(R.id.idTvAcumuladaNota, getString(R.string.sem_registos));
            texto(R.id.idTvUltimoNota, "");
            return;
        }
        texto(R.id.idTvValor, Fmt.eur(ultima.valor()));
        TextView ganho = findViewById(R.id.idTvGanho);
        if (ultima.investido() != null) {
            texto(R.id.idTvInvestido, Fmt.eur(ultima.investido()));
            ganho.setText(getString(R.string.ganho_valor, RegistosAdapter.sinal(ultima.ganho()),
                Fmt.spct(ultima.ganhoPct() == null ? 0 : ultima.ganhoPct(), 1)));
            ganho.setTextColor(cor(ultima.ganho()));
        }
        else {
            texto(R.id.idTvInvestido, "—");
            ganho.setText(R.string.sem_capital);
            ganho.setTextColor(ContextCompat.getColor(this, R.color.apagado));
        }
        texto(R.id.idTvAcumulada, Fmt.spct(ultima.acumulada(), 1));
        ((TextView) findViewById(R.id.idTvAcumulada)).setTextColor(cor(ultima.acumulada()));
        texto(R.id.idTvAcumuladaNota, getString(R.string.desde, Tempo.dataCurta(pResumo.primeira().registo().data())));
        texto(R.id.idTvUltimo, Fmt.spct(ultima.periodo(), 1));
        ((TextView) findViewById(R.id.idTvUltimo)).setTextColor(cor(ultima.periodo()));
        texto(R.id.idTvUltimoNota, getString(R.string.ate, Tempo.dataCurta(ultima.registo().data())));
    }//mostrarResumo

    /**
     * O gráfico mostra sempre por ordem de data, e no máximo os {@link Ordenacao#LIMITE_REGISTOS} registos mais recentes:
     * com 20 anos de registos as barras ficariam finas demais para se lerem.
     */
    void mostrarGrafico(List<Desempenho.Linha> pLinhas) {
        List<Desempenho.Linha> noGrafico = Ordenacao.ultimos(pLinhas, Ordenacao.LIMITE_REGISTOS);
        List<GraficoBarrasView.Barra> barras = new ArrayList<>();
        for (Desempenho.Linha l : noGrafico) {
            // "31 dez 2025" -> "dez 2025" (tira o dia, com uma expressão regular)
            String rotulo = Tempo.dataCurta(l.registo().data()).replaceFirst("^\\d+ ", "");
            barras.add(new GraficoBarrasView.Barra(rotulo, l.investido(), l.valor()));
        }
        findViewById(R.id.idCardGrafico).setVisibility(barras.isEmpty() ? View.GONE : View.VISIBLE);
        mGrafico.setBarras(barras);

        boolean bCortado = pLinhas.size() > noGrafico.size();
        mTvGraficoNota.setVisibility(bCortado ? View.VISIBLE : View.GONE);
        if (bCortado) mTvGraficoNota.setText(getString(R.string.grafico_ultimos, noGrafico.size(), pLinhas.size()));

        if (!noGrafico.isEmpty()) {
            Desempenho.Linha ultima = noGrafico.get(noGrafico.size() - 1);
            mGrafico.setContentDescription(getResources().getQuantityString(R.plurals.grafico_descricao, barras.size(), barras.size(),
                ultima.investido() == null ? "—" : Fmt.eur(ultima.investido()), Fmt.eur(ultima.valor())));
        }
    }//mostrarGrafico

    /**
     * Enche a lista pela ordem escolhida. Com mais de {@link Ordenacao#LIMITE_REGISTOS} registos mostra só os primeiros,
     * e o botão por baixo deixa ver todos (ou voltar a ver menos).
     */
    void mostrarLista() {
        List<Desempenho.Linha> ordenadas = Ordenacao.ordenarRegistos(mLinhas, mOrdem);
        boolean bHaMais = ordenadas.size() > Ordenacao.LIMITE_REGISTOS;
        List<Desempenho.Linha> visiveis = bHaMais && !mbTodos
            ? Ordenacao.primeiros(ordenadas, Ordenacao.LIMITE_REGISTOS)
            : ordenadas;

        findViewById(R.id.idCardRegistos).setVisibility(ordenadas.isEmpty() ? View.GONE : View.VISIBLE);
        mAdRegistos.clear();
        mAdRegistos.addAll(visiveis);
        Listas.preencher(mListaRegistos, mAdRegistos);

        mBtnMostrarTodos.setVisibility(bHaMais ? View.VISIBLE : View.GONE);
        mBtnMostrarTodos.setText(mbTodos
            ? getString(R.string.mostrar_menos_registos, Ordenacao.LIMITE_REGISTOS)
            : getString(R.string.mostrar_todos_registos, ordenadas.size()));
    }//mostrarLista

    /** Põe um texto numa TextView. */
    void texto(int pId, String pTexto) {
        ((TextView) findViewById(pId)).setText(pTexto);
    }//texto

    /** Verde para valores positivos, vermelho para negativos (cores de res/values/colors.xml, com versão escura). */
    int cor(double pValor) {
        return ContextCompat.getColor(this,
            pValor > 0 ? R.color.positivo : pValor < 0 ? R.color.negativo : R.color.tinta);
    }//cor
}//RentabilidadeActivity
