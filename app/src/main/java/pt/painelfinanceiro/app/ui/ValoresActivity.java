package pt.painelfinanceiro.app.ui;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;

import com.google.android.material.textfield.TextInputLayout;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import pt.painelfinanceiro.app.R;
import pt.painelfinanceiro.app.data.PainelRepository;
import pt.painelfinanceiro.app.domain.Dados;
import pt.painelfinanceiro.app.domain.Operacoes;
import pt.painelfinanceiro.app.domain.Protocolo;

/*
 * ValoresActivity.java
 *
 * Ecrã "Os meus valores": quanto o utilizador tem HOJE em cada tipo de ativo (ETFs, ações, cripto, ...)
 * e as suas definições pessoais (fase de idade, zona de dívida, despesas fixas, fundo de emergência).
 * Estes valores servem ao PlanoService para saber que tipos estão abaixo da meta e merecem mais dinheiro.
 *
 * Particularidade: os campos dos tipos de ativo NÃO estão no layout XML. São criados no código
 * (classe Campos), um por cada tipo visível, porque o utilizador pode criar, mudar e esconder tipos
 * no ecrã "Tipos de ativo e definições" (ProtocoloActivity).
 *
 * Como os campos são criados no código depois de os dados chegarem, o Android não repõe sozinho o que
 * estava escrito ao rodar o ecrã: guardamos nós os textos no Bundle (onSaveInstanceState).
 */
public class ValoresActivity extends BaseActivity {
    // chaves do Bundle (estado ao rodar o ecrã)
    public final static String
        KEY_SUJO = "KEY_SUJO",
        KEY_TEXTOS = "KEY_TEXTOS",
        KEY_ZONA = "KEY_ZONA",
        KEY_FASE = "KEY_FASE";

    // ---- Views ----
    LinearLayout mLlCampos;     // onde se põem os campos criados no código
    EditText mEtDespesas, mEtFundo;
    Spinner mSpZona, mSpFase;
    TextView mTvTotal;

    // ---- campos criados no código: id do tipo de ativo -> campo (pela ordem em que aparecem) ----
    final Map<String, EditText> mCampos = new LinkedHashMap<>();
    // id do tipo -> caixa do campo (TextInputLayout), para a reaproveitar quando os tipos mudam
    final Map<String, TextInputLayout> mCaixas = new LinkedHashMap<>();

    // ---- dados das listas (Spinner): as chaves, pela mesma ordem dos nomes mostrados ----
    final List<String> mChavesZona = new ArrayList<>();
    final List<String> mChavesFase = new ArrayList<>();

    // ---- estado ----
    boolean mbSujo;             // o utilizador mexeu num campo e ainda não guardou (não se apaga o que escreveu)
    boolean mbAPreencher;       // somos nós a escrever (não conta como alteração do utilizador)
    int mZonaInicial, mFaseInicial; // posições guardadas, para saber se o utilizador mudou o Spinner
    Bundle mTextosPendentes;    // o que estava escrito antes de rodar, à espera de os campos serem criados
    String mZonaPendente, mFasePendente;

    @Override
    protected int separador() {
        return VALORES;
    }//separador

    // ---- listeners em membros ----

    /* Qualquer mudança num campo marca o formulário como "sujo" e atualiza o total. */
    TextWatcher mCampoHandler = new TextWatcher() {
        @Override
        public void beforeTextChanged(CharSequence pS, int pInicio, int pQuantos, int pDepois) {
        }//beforeTextChanged

        @Override
        public void onTextChanged(CharSequence pS, int pInicio, int pAntes, int pQuantos) {
        }//onTextChanged

        @Override
        public void afterTextChanged(Editable pS) {
            if (!mbAPreencher) mbSujo = true;
            atualizarTotal();
        }//afterTextChanged
    };//mCampoHandler

    /*
     * Os dois Spinner partilham este listener. Cuidado: o Spinner também avisa quando é o CÓDIGO
     * a escolher a posição (setSelection); por isso só conta se mudou para outra posição.
     */
    AdapterView.OnItemSelectedListener mSpHandler = new AdapterView.OnItemSelectedListener() {
        @Override
        public void onItemSelected(AdapterView<?> pPai, View pV, int pPosicao, long pId) {
            boolean bZona = pPai.getId() == R.id.idSpZona;
            int inicial = bZona ? mZonaInicial : mFaseInicial;
            if (!mbAPreencher && pPosicao != inicial) mbSujo = true;
        }//onItemSelected

        @Override
        public void onNothingSelected(AdapterView<?> pPai) {
        }//onNothingSelected
    };//mSpHandler

    /* Botões: Guardar, e os dois que abrem o ecrã dos tipos de ativo e definições. */
    View.OnClickListener mBtnHandler = new View.OnClickListener() {
        @Override
        public void onClick(View pV) {
            int id = pV.getId();
            if (id == R.id.idBtnGuardar) guardar();
            // Intent explícito para outro ecrã da app
            if (id == R.id.idBtnGerirTipos || id == R.id.idBtnGerirDefinicoes) {
                startActivity(new Intent(ValoresActivity.this, ProtocoloActivity.class));
            }
        }//onClick
    };//mBtnHandler

    // ---- ciclo de vida ----

    @Override
    protected void onCreate(Bundle pSavedInstanceState) {
        super.onCreate(pSavedInstanceState);
        iniciar(R.layout.activity_valores, pSavedInstanceState);
        init(pSavedInstanceState);
    }//onCreate

    void init(Bundle pSavedInstanceState) {
        // 1 - estado depois de rodar o ecrã
        if (pSavedInstanceState != null) {
            mbSujo = pSavedInstanceState.getBoolean(KEY_SUJO, false);
            mTextosPendentes = pSavedInstanceState.getBundle(KEY_TEXTOS);
            mZonaPendente = pSavedInstanceState.getString(KEY_ZONA);
            mFasePendente = pSavedInstanceState.getString(KEY_FASE);
        }

        // 2 - bindings
        mLlCampos = findViewById(R.id.idListaCamposValores);
        mEtDespesas = findViewById(R.id.idEtDespesas);
        mEtFundo = findViewById(R.id.idEtFundo);
        mSpZona = findViewById(R.id.idSpZona);
        mSpFase = findViewById(R.id.idSpFase);
        mTvTotal = findViewById(R.id.idTvTotal);

        // 3 - behaviors
        mEtDespesas.addTextChangedListener(mCampoHandler);
        mEtFundo.addTextChangedListener(mCampoHandler);
        mSpZona.setOnItemSelectedListener(mSpHandler);
        mSpFase.setOnItemSelectedListener(mSpHandler);
        findViewById(R.id.idBtnGuardar).setOnClickListener(mBtnHandler);
        findViewById(R.id.idBtnGerirTipos).setOnClickListener(mBtnHandler);
        findViewById(R.id.idBtnGerirDefinicoes).setOnClickListener(mBtnHandler);
    }//init

    /** Volta a ler os dados sempre que o ecrã reaparece (por exemplo, depois de criar um tipo de ativo). */
    @Override
    protected void onResume() {
        super.onResume();
        carregarDados();
    }//onResume

    /**
     * Ao rodar: guarda se o utilizador mexeu nos campos e, nesse caso, o que escreveu
     * (um Bundle dentro do Bundle: chave = id do tipo, valor = texto do campo).
     */
    @Override
    protected void onSaveInstanceState(Bundle pOutState) {
        super.onSaveInstanceState(pOutState);
        pOutState.putBoolean(KEY_SUJO, mbSujo);
        if (mbSujo) {
            Bundle textos = new Bundle();
            for (Map.Entry<String, EditText> e : mCampos.entrySet()) {
                textos.putString(e.getKey(), e.getValue().getText().toString());
            }
            pOutState.putBundle(KEY_TEXTOS, textos);
            if (!mChavesZona.isEmpty()) pOutState.putString(KEY_ZONA, zonaEscolhida());
            if (!mChavesFase.isEmpty()) pOutState.putString(KEY_FASE, faseEscolhida());
        }
    }//onSaveInstanceState

    /** Os dados chegaram: cria os campos e preenche o formulário, sem apagar o que o utilizador já escreveu. */
    @Override
    protected void aoReceberDados(Dados pDados) {
        mbAPreencher = true;
        criarCampos(pDados.protocolo());
        if (mTextosPendentes != null) {
            // depois de rodar o ecrã: repõe o que estava escrito
            for (Map.Entry<String, EditText> e : mCampos.entrySet()) {
                String texto = mTextosPendentes.getString(e.getKey());
                if (texto != null) e.getValue().setText(texto);
            }
            mTextosPendentes = null;
        }
        else if (!mbSujo) {
            preencherValores(pDados);
        }
        preencherListas(pDados);
        mbAPreencher = false;
        atualizarTotal();
    }//aoReceberDados

    // ---- formulário ----

    /**
     * Um campo por tipo de ativo visível, pela ordem do protocolo.
     * Os campos que já existiam são reaproveitados, para não se perder o que o utilizador escreveu
     * quando volta de criar ou esconder um tipo.
     */
    void criarCampos(Protocolo pProtocolo) {
        Map<String, TextInputLayout> antigas = new LinkedHashMap<>(mCaixas);
        mCaixas.clear();
        mCampos.clear();
        mLlCampos.removeAllViews();

        for (String id : pProtocolo.visiveis()) {
            String dica = getString(R.string.campo_valor, Rotulos.pilar(this, id, pProtocolo.pilares.get(id)));
            TextInputLayout caixa = antigas.get(id);
            if (caixa == null) {
                // a etiqueta "valor_<id>" permite encontrar o campo com findViewWithTag (também nos testes)
                caixa = Campos.numero(this, dica, "valor_" + id);
                caixa.getEditText().addTextChangedListener(mCampoHandler);
            }
            else {
                caixa.setHint(dica); // o nome pode ter mudado
            }
            mCaixas.put(id, caixa);
            mCampos.put(id, caixa.getEditText());
            mLlCampos.addView(caixa);
        }
    }//criarCampos

    /** Escreve nos campos os valores guardados e as definições (despesas fixas e fundo de emergência). */
    void preencherValores(Dados pDados) {
        for (Map.Entry<String, EditText> e : mCampos.entrySet()) {
            String id = e.getKey();
            String texto = pDados.valores.containsKey(id) ? Fmt.paraCampo(pDados.valores.get(id)) : "";
            if (!e.getValue().getText().toString().equals(texto)) e.getValue().setText(texto);
        }
        mEtDespesas.setText(Fmt.paraCampo(pDados.definicoes.despesasFixas()));
        mEtFundo.setText(Fmt.paraCampo(pDados.definicoes.fundoEmergencia()));
    }//preencherValores

    /**
     * Enche os dois Spinner (zona de dívida e fase de idade). As fases podem ter sido criadas ou apagadas
     * no ProtocoloActivity, por isso a lista é refeita sempre que os dados chegam.
     * Trio do Spinner: {visualização = Spinner, intermediário = ArrayAdapter, dados = lista de nomes}.
     */
    void preencherListas(Dados pDados) {
        Protocolo p = pDados.protocolo();
        String zonaAtual = mbSujo && !mChavesZona.isEmpty() ? zonaEscolhida() : pDados.definicoes.zonaDivida();
        String faseAtual = mbSujo && !mChavesFase.isEmpty() ? faseEscolhida() : pDados.definicoes.faseIdade();
        if (mZonaPendente != null) zonaAtual = mZonaPendente;
        if (mFasePendente != null) faseAtual = mFasePendente;
        mZonaPendente = null;
        mFasePendente = null;

        // zonas de dívida: guardamos as chaves e mostramos os nomes traduzidos
        mChavesZona.clear();
        List<String> nomesZona = new ArrayList<>();
        for (Map.Entry<String, String> z : p.zonasDivida.entrySet()) {
            mChavesZona.add(z.getKey());
            nomesZona.add(Rotulos.zona(this, z.getKey(), z.getValue()));
        }
        mSpZona.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, nomesZona));
        mZonaInicial = Math.max(0, mChavesZona.indexOf(pDados.definicoes.zonaDivida()));
        mSpZona.setSelection(Math.max(0, mChavesZona.indexOf(zonaAtual)));

        // fases de idade: a chave é o próprio nome ("23-30", "31-40", ...)
        mChavesFase.clear();
        mChavesFase.addAll(p.matrizIdade.keySet());
        mSpFase.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, mChavesFase));
        mFaseInicial = Math.max(0, mChavesFase.indexOf(pDados.definicoes.faseIdade()));
        mSpFase.setSelection(Math.max(0, mChavesFase.indexOf(faseAtual)));
    }//preencherListas

    /** A chave da zona de dívida escolhida no Spinner. */
    String zonaEscolhida() {
        return mChavesZona.get(Math.max(0, mSpZona.getSelectedItemPosition()));
    }//zonaEscolhida

    /** A chave da fase de idade escolhida no Spinner. */
    String faseEscolhida() {
        return mChavesFase.get(Math.max(0, mSpFase.getSelectedItemPosition()));
    }//faseEscolhida

    /** Soma os valores escritos nos campos dos tipos de ativo e mostra o total. */
    void atualizarTotal() {
        double total = 0;
        for (EditText campo : mCampos.values()) {
            Double valor = Fmt.lerNumero(campo.getText().toString());
            if (valor != null) total += valor;
        }
        mTvTotal.setText(getString(R.string.total_valor, Fmt.eur(total)));
    }//atualizarTotal

    /**
     * Guarda os valores e as definições numa só operação (em segundo plano) e volta a preencher o ecrã.
     * Um campo vazio vale 0 se o tipo já tinha valor guardado; se nunca teve, fica sem valor.
     * As regras (valores negativos, etc.) são verificadas no domain; se falharem, aparece a mensagem de erro.
     */
    void guardar() {
        // ler tudo do ecrã AGORA, no thread principal (as Views só se mexem neste thread)
        Map<String, Double> escritos = new LinkedHashMap<>();
        for (Map.Entry<String, EditText> e : mCampos.entrySet()) {
            escritos.put(e.getKey(), Fmt.lerNumero(e.getValue().getText().toString()));
        }
        String zona = mChavesZona.isEmpty() ? "nenhuma" : zonaEscolhida();
        String fase = mChavesFase.isEmpty() ? "23-30" : faseEscolhida();
        Double despesas = Fmt.lerNumero(mEtDespesas.getText().toString());
        Double fundo = Fmt.lerNumero(mEtFundo.getText().toString());

        mRepo.executar(d -> {
            Map<String, Double> valores = new LinkedHashMap<>();
            for (Map.Entry<String, Double> e : escritos.entrySet()) {
                if (e.getValue() != null) valores.put(e.getKey(), e.getValue());
                else if (d.valores.containsKey(e.getKey())) valores.put(e.getKey(), 0.0);
            }
            String agora = PainelRepository.agora();
            Dados comValores = Operacoes.definirValores(d, valores, agora);
            return Operacoes.definirDefinicoes(comValores, fase, zona, despesas, fundo, agora);
        }, resposta(novos -> {
            mbSujo = false;
            mensagem(R.string.guardado);
            aoReceberDados(novos);
        }));
    }//guardar
}//ValoresActivity
