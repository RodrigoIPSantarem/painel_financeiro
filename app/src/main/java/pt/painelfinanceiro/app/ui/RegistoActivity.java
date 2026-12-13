package pt.painelfinanceiro.app.ui;

import android.app.DatePickerDialog;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.DatePicker;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;

import com.google.android.material.textfield.TextInputLayout;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import pt.painelfinanceiro.app.R;
import pt.painelfinanceiro.app.data.PainelRepository;
import pt.painelfinanceiro.app.domain.Dados;
import pt.painelfinanceiro.app.domain.Operacoes;
import pt.painelfinanceiro.app.domain.Protocolo;
import pt.painelfinanceiro.app.domain.Tempo;

/*
 * RegistoActivity.java
 *
 * Formulário para CRIAR ou EDITAR um registo de rentabilidade: uma "fotografia" do portefólio numa data
 * (31 de dezembro, aniversário ou início), com o valor de cada tipo de ativo, o capital investido,
 * e o que entrou (aportes) e saiu (levantamentos) desde o registo anterior.
 *
 * Como sabe se é novo ou edição? Pelo Intent que o abriu (matéria das aulas: extras do Intent):
 *  - sem extra                 -> registo novo;
 *  - com o extra EXTRA_DATA    -> edita o registo dessa data (RentabilidadeActivity faz putExtra).
 *
 * Os campos dos tipos de ativo são criados no código (classe Campos), um por tipo, menos a reserva
 * (dinheiro parado, não conta para a rentabilidade).
 */
public class RegistoActivity extends BaseActivity {
    // extra com a data do registo a editar, por exemplo "2025-12-31"
    public final static String EXTRA_DATA = "pt.painelfinanceiro.app.EXTRA_DATA";

    // os tipos de registo possíveis, pela ordem do Spinner (são chaves; os nomes vêm do strings.xml)
    final static List<String> TIPOS = List.of("31dez", "aniversario", "inicio");

    // chaves do Bundle (estado ao rodar o ecrã)
    public final static String
        KEY_DATA = "KEY_DATA",
        KEY_PREENCHIDO = "KEY_PREENCHIDO",
        KEY_TEXTOS = "KEY_TEXTOS";

    // ---- estado ----
    String mDataOriginal;   // a data do registo a editar (null se for novo)
    String mData;           // a data escolhida no formulário ("2026-12-31")
    boolean mbPreenchido;   // o formulário já foi preenchido uma vez (não voltamos a apagar o que se escreveu)
    Bundle mTextosPendentes; // o que estava escrito antes de rodar o ecrã

    // ---- Views ----
    Spinner mSpTipo;
    Button mBtnData;
    EditText mEtCapital, mEtAportes, mEtLevantamentos;
    LinearLayout mLlCampos;
    // id do tipo de ativo -> campo com o valor nessa data
    final Map<String, EditText> mCampos = new LinkedHashMap<>();

    @Override
    protected int separador() {
        return NENHUM;
    }//separador

    @Override
    protected boolean temMenu() {
        return false;
    }//temMenu

    @Override
    protected boolean temSetaVoltar() {
        return true;
    }//temSetaVoltar

    // ---- listeners em membros ----

    /* Botões do formulário: data, cancelar e guardar. */
    View.OnClickListener mBtnHandler = new View.OnClickListener() {
        @Override
        public void onClick(View pV) {
            int id = pV.getId();
            if (id == R.id.idBtnData) escolherData();
            else if (id == R.id.idBtnCancelar) finish(); // fecha o ecrã sem gravar
            else if (id == R.id.idBtnGuardarRegisto) guardar();
        }//onClick
    };//mBtnHandler

    /* Resposta do DatePickerDialog: atenção, o mês vem de 0 (janeiro) a 11 (dezembro). */
    DatePickerDialog.OnDateSetListener mDataHandler = new DatePickerDialog.OnDateSetListener() {
        @Override
        public void onDateSet(DatePicker pVista, int pAno, int pMes, int pDia) {
            mData = LocalDate.of(pAno, pMes + 1, pDia).toString();
            mostrarData();
        }//onDateSet
    };//mDataHandler

    // ---- ciclo de vida ----

    @Override
    protected void onCreate(Bundle pSavedInstanceState) {
        super.onCreate(pSavedInstanceState);
        iniciar(R.layout.activity_registo, pSavedInstanceState);
        init(pSavedInstanceState);
        // os campos dos tipos de ativo e os valores iniciais vêm da base de dados (em segundo plano)
        carregarDados();
    }//onCreate

    void init(Bundle pSavedInstanceState) {
        // 1 - quem me chamou? (getIntent) com ou sem a data de um registo a editar
        mDataOriginal = getIntent().getStringExtra(EXTRA_DATA);
        setTitle(mDataOriginal != null ? R.string.editar_registo : R.string.novo_registo_botao);

        // 2 - bindings
        mSpTipo = findViewById(R.id.idSpTipo);
        mBtnData = findViewById(R.id.idBtnData);
        mEtCapital = findViewById(R.id.idEtCapital);
        mEtAportes = findViewById(R.id.idEtAportes);
        mEtLevantamentos = findViewById(R.id.idEtLevantamentos);
        mLlCampos = findViewById(R.id.idListaCamposRegisto);

        // 3 - Spinner do tipo de registo: trio {Spinner, ArrayAdapter, array de nomes traduzidos}
        String[] nomes = TIPOS.stream().map(t -> RegistosAdapter.nomeTipo(this, t)).toArray(String[]::new);
        mSpTipo.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, nomes));

        // 4 - data inicial: 31 de dezembro do ano atual (ou a que estava antes de rodar)
        LocalDate hoje = LocalDate.now();
        mData = LocalDate.of(hoje.getYear(), 12, 31).toString();
        if (pSavedInstanceState != null) {
            mData = pSavedInstanceState.getString(KEY_DATA, mData);
            mbPreenchido = pSavedInstanceState.getBoolean(KEY_PREENCHIDO, false);
            mTextosPendentes = pSavedInstanceState.getBundle(KEY_TEXTOS);
        }
        mostrarData();

        // 5 - behaviors
        mBtnData.setOnClickListener(mBtnHandler);
        findViewById(R.id.idBtnCancelar).setOnClickListener(mBtnHandler);
        findViewById(R.id.idBtnGuardarRegisto).setOnClickListener(mBtnHandler);
    }//init

    /**
     * Ao rodar: guarda a data, se o formulário já foi preenchido, e o texto dos campos dos tipos
     * (criados no código, por isso o Android não os repõe sozinho).
     */
    @Override
    protected void onSaveInstanceState(Bundle pOutState) {
        super.onSaveInstanceState(pOutState);
        pOutState.putString(KEY_DATA, mData);
        pOutState.putBoolean(KEY_PREENCHIDO, mbPreenchido);
        Bundle textos = new Bundle();
        for (Map.Entry<String, EditText> e : mCampos.entrySet()) {
            textos.putString(e.getKey(), e.getValue().getText().toString());
        }
        pOutState.putBundle(KEY_TEXTOS, textos);
    }//onSaveInstanceState

    /**
     * Os dados chegaram: cria os campos e preenche o formulário UMA só vez,
     * com o registo existente (se for edição) ou com os valores atuais do utilizador (se for novo).
     */
    @Override
    protected void aoReceberDados(Dados pDados) {
        Dados.Registo existente = null;
        if (mDataOriginal != null) {
            for (Dados.Registo r : pDados.registos) {
                if (r.data().equals(mDataOriginal)) existente = r;
            }
        }
        criarCampos(pDados.protocolo(), existente);

        if (mbPreenchido) {
            // depois de rodar: repõe o que o utilizador tinha escrito
            if (mTextosPendentes != null) {
                for (Map.Entry<String, EditText> e : mCampos.entrySet()) {
                    String texto = mTextosPendentes.getString(e.getKey());
                    if (texto != null) e.getValue().setText(texto);
                }
                mTextosPendentes = null;
            }
            return;
        }
        mbPreenchido = true;

        if (existente != null) {
            // edição: mostra tudo o que estava guardado, para corrigir sem perder nada
            mData = existente.data();
            mSpTipo.setSelection(Math.max(0, TIPOS.indexOf(existente.tipo())));
            mEtCapital.setText(Fmt.paraCampo(existente.investido()));
            for (Map.Entry<String, EditText> e : mCampos.entrySet()) {
                e.getValue().setText(Fmt.paraCampo(existente.valor(e.getKey())));
            }
            if (existente.aportes() > 0) mEtAportes.setText(Fmt.paraCampo(existente.aportes()));
            if (existente.levantamentos() > 0) mEtLevantamentos.setText(Fmt.paraCampo(existente.levantamentos()));
            mostrarData();
        }
        else {
            // registo novo: começa com os valores que o utilizador tem agora em "Os meus valores"
            for (Map.Entry<String, EditText> e : mCampos.entrySet()) {
                e.getValue().setText(Fmt.paraCampo(pDados.valores.getOrDefault(e.getKey(), 0.0)));
            }
        }
    }//aoReceberDados

    /**
     * Um campo por tipo de ativo visível (menos a reserva). Ao editar, aparecem também:
     *  - os tipos escondidos que tinham valor nesse registo;
     *  - os tipos de base que foram apagados mas têm valor no registo;
     *  - os tipos criados pelo utilizador que já não existem (guardados em "outros").
     * Assim, corrigir um registo antigo nunca apaga valores sem o utilizador ver.
     */
    void criarCampos(Protocolo pProtocolo, Dados.Registo pExistente) {
        if (!mCampos.isEmpty()) return; // já criados
        mLlCampos.removeAllViews();

        for (Map.Entry<String, String> tipo : pProtocolo.pilares.entrySet()) {
            String id = tipo.getKey();
            if (Protocolo.RESERVA.equals(id)) continue;
            boolean bTemValor = pExistente != null && pExistente.valor(id) > 0;
            if (pProtocolo.ocultos.contains(id) && !bTemValor) continue;
            adicionarCampo(id, Rotulos.pilar(this, id, tipo.getValue()));
        }

        if (pExistente != null) {
            for (String id : List.of("etfs", "acoes", "terras", "cripto")) {
                if (mCampos.containsKey(id) || pExistente.valor(id) <= 0) continue;
                adicionarCampo(id, Rotulos.pilar(this, id, Protocolo.nomePadrao(id)));
            }
            for (Map.Entry<String, Double> outro : pExistente.outros().entrySet()) {
                if (mCampos.containsKey(outro.getKey())) continue;
                adicionarCampo(outro.getKey(), outro.getKey());
            }
        }
    }//criarCampos

    /** Cria um campo numérico para o tipo pId e põe-no na lista. */
    void adicionarCampo(String pId, String pNome) {
        TextInputLayout caixa = Campos.numero(this, getString(R.string.campo_valor, pNome), "valor_" + pId);
        mCampos.put(pId, caixa.getEditText());
        mLlCampos.addView(caixa);
    }//adicionarCampo

    /**
     * Abre o calendário do Android (DatePickerDialog) na data atual do formulário.
     * Como o DatePicker conta os meses de 0 a 11, tiramos 1 ao abrir e somamos 1 na resposta.
     */
    void escolherData() {
        LocalDate base = LocalDate.parse(mData);
        new DatePickerDialog(
            this,
            mDataHandler,
            base.getYear(),
            base.getMonthValue() - 1,
            base.getDayOfMonth()
        ).show();
    }//escolherData

    /** Escreve a data escolhida no botão da data ("Data: 31/12/2026"). */
    void mostrarData() {
        mBtnData.setText(getString(R.string.data_x, Tempo.dataCurta(mData)));
    }//mostrarData

    /**
     * Lê o formulário e cria (gerarRegisto) ou altera (editarRegisto) o registo, em segundo plano.
     * Se uma regra for violada (por exemplo, data repetida), aparece a mensagem e fica no ecrã;
     * se correr bem, fecha o ecrã (finish) e volta à Rentabilidade, que relê os dados no onResume.
     */
    void guardar() {
        Map<String, Double> valores = new LinkedHashMap<>();
        for (Map.Entry<String, EditText> e : mCampos.entrySet()) {
            Double valor = Fmt.lerNumero(e.getValue().getText().toString());
            valores.put(e.getKey(), valor == null ? 0.0 : valor);
        }
        String data = mData;
        String tipo = TIPOS.get(Math.max(0, mSpTipo.getSelectedItemPosition()));
        Double capital = Fmt.lerNumero(mEtCapital.getText().toString());
        Double aportes = Fmt.lerNumero(mEtAportes.getText().toString());
        Double levantamentos = Fmt.lerNumero(mEtLevantamentos.getText().toString());
        String original = mDataOriginal;

        mRepo.executar(
            d -> original == null
                ? Operacoes.gerarRegisto(d, data, tipo, capital, valores, aportes, levantamentos, PainelRepository.agora())
                : Operacoes.editarRegisto(d, original, data, tipo, capital, valores, aportes, levantamentos, PainelRepository.agora()),
            resposta(novos -> finish())
        );
    }//guardar
}//RegistoActivity
