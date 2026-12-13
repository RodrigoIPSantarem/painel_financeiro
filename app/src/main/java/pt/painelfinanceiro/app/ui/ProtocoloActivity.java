package pt.painelfinanceiro.app.ui;

import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputLayout;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import pt.painelfinanceiro.app.R;
import pt.painelfinanceiro.app.data.PainelRepository;
import pt.painelfinanceiro.app.domain.Dados;
import pt.painelfinanceiro.app.domain.EditorProtocolo;
import pt.painelfinanceiro.app.domain.Protocolo;

/*
 * ProtocoloActivity.java
 *
 * Ecrã "Tipos de ativo e definições" (aberto a partir de "Os meus valores").
 * O "protocolo" são as regras de investimento: que tipos de ativo existem, que percentagem (meta)
 * cada um deve ter em cada fase de idade, e como se dividem os ETFs pelos fundos.
 * Aqui o utilizador muda tudo isso sem precisar de importar um ficheiro:
 *  - Tipos de ativo: mudar nome e meta, criar, esconder/mostrar (interruptor), apagar (também os de fábrica);
 *  - Fases de idade: criar, mudar o nome e as metas de cada tipo, apagar;
 *  - Divisão dos ETFs: acrescentar, alterar e retirar fundos e pesos;
 *  - Repor tudo como vinha de fábrica.
 *
 * As REGRAS (por exemplo, "as metas de uma fase têm de somar 100%") estão em domain.EditorProtocolo,
 * em Java puro e testadas com JUnit. Este ecrã só mostra os dados e recolhe o que o utilizador escreve.
 *
 * Os diálogos são construídos no código (Campos) porque o número de campos depende dos dados.
 * Um diálogo só fecha quando a alteração é aceite: se uma regra falhar, aparece a mensagem
 * e o que o utilizador escreveu fica lá para corrigir.
 */
public class ProtocoloActivity extends BaseActivity {
    // ---- estado ----
    Dados mDados; // os dados atuais (para preencher os diálogos)

    // ---- Views ----
    LinearLayout mLlTipos, mLlFases;
    TextView mTvPie;

    @Override
    protected int separador() {
        return NENHUM; // abre-se a partir de "Os meus valores", não da barra de navegação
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

    /* Os quatro botões do ecrã. */
    View.OnClickListener mBtnHandler = new View.OnClickListener() {
        @Override
        public void onClick(View pV) {
            int id = pV.getId();
            if (id == R.id.idBtnNovoTipo) editarTipo(null);   // null = criar novo
            else if (id == R.id.idBtnNovaFase) editarFase(null);
            else if (id == R.id.idBtnEditarPie) editarPie();
            else if (id == R.id.idBtnReporTudo) confirmarRepor();
        }//onClick
    };//mBtnHandler

    // ---- ciclo de vida ----

    @Override
    protected void onCreate(Bundle pSavedInstanceState) {
        super.onCreate(pSavedInstanceState);
        iniciar(R.layout.activity_protocolo, pSavedInstanceState);
        init();
    }//onCreate

    void init() {
        setTitle(R.string.protocolo_ecra_titulo);

        // 1 - bindings
        mLlTipos = findViewById(R.id.idListaTipos);
        mLlFases = findViewById(R.id.idListaFases);
        mTvPie = findViewById(R.id.idTvPie);

        // 2 - behaviors
        int[] botoes = {R.id.idBtnNovoTipo, R.id.idBtnNovaFase, R.id.idBtnEditarPie, R.id.idBtnReporTudo};
        for (int id : botoes) findViewById(id).setOnClickListener(mBtnHandler);
    }//init

    /** Lê os dados sempre que o ecrã aparece. */
    @Override
    protected void onResume() {
        super.onResume();
        carregarDados();
    }//onResume

    /**
     * Mostra os tipos de ativo, as fases de idade e a divisão dos ETFs do protocolo em vigor.
     * Os tipos e as fases usam o trio da ListView: {LinearLayout, adapter, lista de itens}.
     */
    @Override
    protected void aoReceberDados(Dados pDados) {
        mDados = pDados;
        Protocolo p = pDados.protocolo();
        String faseEmUso = pDados.definicoes.faseIdade();
        Map<String, Double> metasEmUso = p.matrizIdade.getOrDefault(faseEmUso, new LinkedHashMap<>());

        // tipos de ativo: o adapter recebe duas ações (lambdas): mudar a visibilidade e abrir o editor
        TiposAdapter adTipos = new TiposAdapter(this, faseEmUso, this::mudarVisivel, this::editarTipo);
        for (Map.Entry<String, String> tipo : p.pilares.entrySet()) {
            String id = tipo.getKey();
            adTipos.add(new TiposAdapter.Tipo(
                id,
                tipo.getValue(),
                metasEmUso.getOrDefault(id, 0.0),
                !p.ocultos.contains(id),
                !Protocolo.predefinido(id)
            ));
        }
        Listas.preencher(mLlTipos, adTipos);

        // fases de idade: um resumo "ETFs 50% · Ações 20% ..." e a soma de cada fase
        FasesAdapter adFases = new FasesAdapter(this, this::editarFase, this::confirmarApagarFase);
        for (Map.Entry<String, Map<String, Double>> fase : p.matrizIdade.entrySet()) {
            List<String> partes = new ArrayList<>();
            for (Map.Entry<String, String> tipo : p.pilares.entrySet()) {
                double meta = fase.getValue().getOrDefault(tipo.getKey(), 0.0);
                if (meta > 0) partes.add(Rotulos.pilar(this, tipo.getKey(), tipo.getValue()) + " " + Fmt.pctAuto(meta));
            }
            adFases.add(new FasesAdapter.Fase(
                fase.getKey(),
                String.join(" · ", partes),
                p.soma(fase.getKey()),
                fase.getKey().equals(faseEmUso)
            ));
        }
        Listas.preencher(mLlFases, adFases);

        // divisão dos ETFs: uma linha por fundo
        if (p.pieCore.isEmpty()) {
            mTvPie.setText(R.string.pie_vazio);
        }
        else {
            List<String> linhas = new ArrayList<>();
            for (Map.Entry<String, Double> e : p.pieCore.entrySet()) {
                linhas.add(e.getKey() + "  " + Fmt.pctAuto(e.getValue()));
            }
            mTvPie.setText(String.join("\n", linhas));
        }
    }//aoReceberDados

    // ================================================================== tipos de ativo

    /** O interruptor de uma linha: mostra ou esconde o tipo de ativo. */
    void mudarVisivel(String pId, boolean pbVisivel) {
        gravar(null, d -> EditorProtocolo.definirVisivel(d, pId, pbVisivel, PainelRepository.agora()), 0);
    }//mudarVisivel

    /**
     * Diálogo para criar (pId null) ou editar um tipo de ativo: nome e meta na fase em uso.
     * Ao editar há também "Apagar" (qualquer tipo, também os de fábrica, que voltam com "Repor").
     */
    void editarTipo(String pId) {
        if (mDados == null) return;
        Protocolo p = mDados.protocolo();
        String fase = mDados.definicoes.faseIdade();
        boolean bExiste = pId != null;
        String nomeMostrado = bExiste ? Rotulos.pilar(this, pId, p.pilares.get(pId)) : "";
        double meta = bExiste ? p.matrizIdade.getOrDefault(fase, new LinkedHashMap<>()).getOrDefault(pId, 0.0) : 0;

        // conteúdo do diálogo, construído no código
        LinearLayout conteudo = Campos.coluna(this);
        TextInputLayout campoNome = Campos.texto(this, getString(R.string.campo_nome), "nome_tipo");
        campoNome.getEditText().setText(nomeMostrado);
        TextInputLayout campoMeta = Campos.numero(this, getString(R.string.campo_meta_fase, fase), "meta_tipo");
        if (bExiste) campoMeta.getEditText().setText(Fmt.paraCampo(arredondarPct(meta)));
        conteudo.addView(campoNome);
        conteudo.addView(campoMeta);
        conteudo.addView(nota(R.string.tipo_meta_nota));

        MaterialAlertDialogBuilder construtor = new MaterialAlertDialogBuilder(this)
            .setTitle(bExiste ? R.string.editar_tipo : R.string.novo_tipo)
            .setView(conteudo)
            .setPositiveButton(R.string.guardar, null) // null: o listener a sério vai depois do show()
            .setNegativeButton(R.string.cancelar, null);
        if (bExiste) construtor.setNeutralButton(R.string.apagar, null);
        AlertDialog dialogo = construtor.show();

        // "Guardar": o listener é posto depois do show() para o diálogo NÃO fechar sozinho
        dialogo.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String escrito = Campos.ler(campoNome.getEditText());
            // nome por mexer: fica o guardado (assim um tipo de fábrica continua a aparecer traduzido)
            String nomeFinal = bExiste && escrito.equals(nomeMostrado) ? p.pilares.get(pId) : escrito;
            Double pct = Fmt.lerNumero(campoMeta.getEditText().getText().toString());
            double novaMeta = pct == null ? 0 : pct / 100; // no ecrã em %, guardado como fração (15 -> 0.15)
            boolean bVisivel = !bExiste || !p.ocultos.contains(pId);
            // (2026-12-13) a meta nova soma-se às outras: a mensagem avisa se a fase deixou de dar 100%
            gravar(dialogo,
                d -> EditorProtocolo.guardarTipo(d, pId, nomeFinal, novaMeta, bVisivel, PainelRepository.agora()),
                novos -> mensagemTipoGuardado(novos, fase));
        });

        // "Apagar": pede confirmação num segundo diálogo
        if (bExiste) {
            dialogo.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> new MaterialAlertDialogBuilder(this)
                .setMessage(getString(R.string.confirmar_apagar_tipo, nomeMostrado))
                .setPositiveButton(R.string.apagar, (d, i) -> gravar(dialogo,
                    x -> EditorProtocolo.removerTipo(x, pId, PainelRepository.agora()),
                    R.string.msg_apagado_tipo))
                .setNegativeButton(R.string.cancelar, null)
                .show());
        }
    }//editarTipo

    // ================================================================== fases de idade

    /**
     * Diálogo para criar (pOriginal null) ou editar uma fase: nome e a meta de cada tipo de ativo,
     * com a soma sempre à vista (verde se der 100%, vermelho se não). Uma fase nova começa com as metas da fase em uso.
     */
    void editarFase(String pOriginal) {
        if (mDados == null) return;
        Protocolo p = mDados.protocolo();
        String faseBase = pOriginal != null ? pOriginal : mDados.definicoes.faseIdade();
        Map<String, Double> base = p.matrizIdade.getOrDefault(faseBase, new LinkedHashMap<>());

        LinearLayout conteudo = Campos.coluna(this);
        TextInputLayout campoNome = Campos.texto(this, getString(R.string.campo_nome_fase), "nome_fase");
        if (pOriginal != null) campoNome.getEditText().setText(pOriginal);
        conteudo.addView(campoNome);

        TextView tvSoma = nota(0);
        tvSoma.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        Map<String, EditText> metas = new LinkedHashMap<>();
        Runnable atualizarSoma = () -> mostrarSoma(tvSoma, metas.values());

        for (Map.Entry<String, String> tipo : p.pilares.entrySet()) {
            String id = tipo.getKey();
            String dica = getString(R.string.campo_meta_tipo, Rotulos.pilar(this, id, tipo.getValue()));
            if (p.ocultos.contains(id)) dica += " · " + getString(R.string.tipo_oculto);
            TextInputLayout caixa = Campos.numero(this, dica, "meta_" + id);
            caixa.getEditText().setText(Fmt.paraCampo(arredondarPct(base.getOrDefault(id, 0.0))));
            Campos.aoMudar(caixa.getEditText(), atualizarSoma); // a soma atualiza-se ao escrever
            metas.put(id, caixa.getEditText());
            conteudo.addView(caixa);
        }
        conteudo.addView(tvSoma);
        atualizarSoma.run();

        AlertDialog dialogo = new MaterialAlertDialogBuilder(this)
            .setTitle(pOriginal == null ? R.string.nova_fase : R.string.editar_fase)
            .setView(rolar(conteudo)) // muitos campos: dentro de uma ScrollView
            .setPositiveButton(R.string.guardar, null)
            .setNegativeButton(R.string.cancelar, null)
            .show();

        dialogo.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String nome = Campos.ler(campoNome.getEditText());
            Map<String, Double> fracoes = new LinkedHashMap<>();
            for (Map.Entry<String, EditText> e : metas.entrySet()) {
                Double pct = Fmt.lerNumero(e.getValue().getText().toString());
                fracoes.put(e.getKey(), pct == null ? 0.0 : pct / 100);
            }
            gravar(dialogo,
                d -> EditorProtocolo.guardarFase(d, pOriginal, nome, fracoes, PainelRepository.agora()),
                R.string.guardado);
        });
    }//editarFase

    /** Pede confirmação e apaga uma fase de idade. */
    void confirmarApagarFase(String pNome) {
        new MaterialAlertDialogBuilder(this)
            .setMessage(getString(R.string.confirmar_apagar_fase, pNome))
            .setPositiveButton(R.string.apagar, (d, i) -> gravar(null,
                x -> EditorProtocolo.removerFase(x, pNome, PainelRepository.agora()),
                R.string.guardado))
            .setNegativeButton(R.string.cancelar, null)
            .show();
    }//confirmarApagarFase

    // ================================================================== divisão dos ETFs (pie)

    /** Diálogo com uma linha por fundo (nome e peso), para acrescentar, alterar e retirar fundos. */
    void editarPie() {
        if (mDados == null) return;
        Protocolo p = mDados.protocolo();
        LinearLayout conteudo = Campos.coluna(this);
        LinearLayout linhas = new LinearLayout(this);
        linhas.setOrientation(LinearLayout.VERTICAL);
        TextView tvSoma = nota(0);
        tvSoma.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        // campo do nome -> campo do peso, para cada fundo
        Map<EditText, EditText> fundos = new LinkedHashMap<>();
        Runnable atualizarSoma = () -> mostrarSoma(tvSoma, fundos.values());

        for (Map.Entry<String, Double> e : p.pieCore.entrySet()) {
            linhaFundo(linhas, fundos, e.getKey(), Fmt.paraCampo(arredondarPct(e.getValue())), atualizarSoma);
        }
        MaterialButton btnAcrescentar = new MaterialButton(this, null, androidx.appcompat.R.attr.borderlessButtonStyle);
        btnAcrescentar.setText(R.string.adicionar_fundo);
        btnAcrescentar.setTag("adicionar_fundo");
        btnAcrescentar.setOnClickListener(v -> linhaFundo(linhas, fundos, "", "", atualizarSoma));

        conteudo.addView(linhas);
        conteudo.addView(btnAcrescentar);
        conteudo.addView(tvSoma);
        atualizarSoma.run();

        AlertDialog dialogo = new MaterialAlertDialogBuilder(this)
            .setTitle(R.string.pie_titulo)
            .setView(rolar(conteudo))
            .setPositiveButton(R.string.guardar, null)
            .setNegativeButton(R.string.cancelar, null)
            .show();

        dialogo.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            Map<String, Double> pesos = new LinkedHashMap<>();
            for (Map.Entry<EditText, EditText> f : fundos.entrySet()) {
                String fundo = Campos.ler(f.getKey());
                Double pct = Fmt.lerNumero(f.getValue().getText().toString());
                if (fundo.isEmpty() && pct == null) continue; // linha deixada em branco
                pesos.put(fundo, pct == null ? Double.NaN : pct / 100);
            }
            gravar(dialogo, d -> EditorProtocolo.guardarPie(d, pesos, PainelRepository.agora()), R.string.guardado);
        });
    }//editarPie

    /**
     * Acrescenta um fundo ao diálogo da divisão dos ETFs: nome e peso lado a lado (pesos 1.5 e 1
     * do layout_weight) e, por baixo, o botão "Remover".
     */
    void linhaFundo(LinearLayout pLinhas, Map<EditText, EditText> pFundos, String pFundo, String pPeso, Runnable pAoMudar) {
        int n = pLinhas.getChildCount();
        LinearLayout bloco = new LinearLayout(this);
        bloco.setOrientation(LinearLayout.VERTICAL);
        LinearLayout linha = new LinearLayout(this);
        linha.setOrientation(LinearLayout.HORIZONTAL);
        // sem alinhar pela linha de base do texto: as duas caixas ficam com a mesma altura e não se cortam
        linha.setBaselineAligned(false);

        TextInputLayout campoNome = Campos.texto(this, getString(R.string.campo_fundo), "fundo_" + n);
        campoNome.getEditText().setText(pFundo);
        TextInputLayout campoPeso = Campos.numero(this, getString(R.string.campo_peso), "peso_" + n);
        campoPeso.getEditText().setText(pPeso);
        Campos.aoMudar(campoPeso.getEditText(), pAoMudar);

        LinearLayout.LayoutParams lpNome = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.5f);
        lpNome.topMargin = Campos.dp(this, 8);
        LinearLayout.LayoutParams lpPeso = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lpPeso.topMargin = lpNome.topMargin;
        lpPeso.setMarginStart(Campos.dp(this, 8));
        linha.addView(campoNome, lpNome);
        linha.addView(campoPeso, lpPeso);

        MaterialButton btnRetirar = new MaterialButton(this, null, androidx.appcompat.R.attr.borderlessButtonStyle);
        btnRetirar.setText(R.string.remover);
        btnRetirar.setTextColor(ContextCompat.getColor(this, R.color.negativo));
        btnRetirar.setContentDescription(getString(R.string.desc_apagar,
            pFundo.isEmpty() ? getString(R.string.campo_fundo) : pFundo));
        LinearLayout.LayoutParams lpRetirar = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lpRetirar.gravity = Gravity.END;
        btnRetirar.setOnClickListener(v -> {
            pLinhas.removeView(bloco);
            pFundos.remove(campoNome.getEditText());
            pAoMudar.run();
        });

        bloco.addView(linha);
        bloco.addView(btnRetirar, lpRetirar);
        pFundos.put(campoNome.getEditText(), campoPeso.getEditText());
        pLinhas.addView(bloco);
        pAoMudar.run();
    }//linhaFundo

    // ================================================================== repor

    /** Pede confirmação e repõe os tipos, as fases e a divisão dos ETFs como vinham de fábrica. */
    void confirmarRepor() {
        new MaterialAlertDialogBuilder(this)
            .setMessage(R.string.confirmar_repor)
            .setPositiveButton(R.string.confirmar, (d, i) -> gravar(null,
                x -> EditorProtocolo.repor(x, PainelRepository.agora()),
                R.string.msg_protocolo_reposto))
            .setNegativeButton(R.string.cancelar, null)
            .show();
    }//confirmarRepor

    // ================================================================== comum

    /**
     * Aplica uma alteração em segundo plano (repositório). Se uma regra falhar, mostra a mensagem e deixa
     * o diálogo aberto (o utilizador corrige sem reescrever tudo); se correr bem, fecha-o e atualiza o ecrã.
     * pMensagem: texto a mostrar no fim (0 para nenhum).
     */
    void gravar(AlertDialog pDialogo, PainelRepository.Operacao pOperacao, int pMensagem) {
        gravar(pDialogo, pOperacao, novos -> pMensagem == 0 ? null : getString(pMensagem));
    }//gravar

    /** Igual ao anterior, mas a mensagem final depende dos dados já gravados (null: sem mensagem). */
    void gravar(AlertDialog pDialogo, PainelRepository.Operacao pOperacao,
                Function<Dados, String> pMensagem) {
        mRepo.executar(pOperacao, (novos, erro) -> {
            if (!vivo()) return;
            if (erro != null) {
                mensagem(erro);
                if (pDialogo == null) carregarDados(); // repõe, por exemplo, um interruptor que não pôde mudar
                return;
            }
            if (pDialogo != null) pDialogo.dismiss();
            String texto = pMensagem.apply(novos);
            if (texto != null) mensagem(texto);
            aoReceberDados(novos);
        });
    }//gravar

    /**
     * A mensagem depois de guardar um tipo de ativo: "Guardado." ou, se as metas da fase em uso deixaram
     * de somar 100%, quanto somam e onde se corrigem.
     */
    String mensagemTipoGuardado(Dados pNovos, String pFase) {
        double soma = 0;
        for (double v : pNovos.protocolo().matrizIdade.getOrDefault(pFase, new LinkedHashMap<>()).values()) soma += v;
        if (Math.abs(soma - 1) < 1e-6) return getString(R.string.guardado);
        return getString(R.string.tipo_guardado_soma, pFase, Fmt.pctAuto(soma));
    }//mensagemTipoGuardado

    /** Escreve "Soma: 95%", a verde se der 100% e a vermelho se não der. */
    void mostrarSoma(TextView pAlvo, Iterable<EditText> pCampos) {
        double soma = 0;
        for (EditText campo : pCampos) {
            Double valor = Fmt.lerNumero(campo.getText().toString());
            if (valor != null) soma += valor;
        }
        boolean bCerta = Math.abs(soma - 100) < 1e-6;
        pAlvo.setText(getString(R.string.fase_soma, Fmt.pctAuto(soma / 100)));
        pAlvo.setTextColor(ContextCompat.getColor(this, bCerta ? R.color.positivo : R.color.negativo));
    }//mostrarSoma

    /** Um texto de ajuda pequeno para os diálogos (pTexto 0 deixa-o vazio). */
    TextView nota(int pTexto) {
        TextView tv = new TextView(this);
        tv.setTextAppearance(R.style.Painel_Corpo);
        if (pTexto != 0) tv.setText(pTexto);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Campos.dp(this, 8);
        tv.setLayoutParams(lp);
        return tv;
    }//nota

    /** Põe o conteúdo de um diálogo dentro de uma ScrollView (pode ter muitos campos). */
    ScrollView rolar(LinearLayout pConteudo) {
        ScrollView sv = new ScrollView(this);
        sv.addView(pConteudo);
        return sv;
    }//rolar

    /** Uma fração como percentagem para um campo, sem "ruído" dos números decimais (0.15 -> 15, e não 15.000000000000002). */
    static double arredondarPct(double pFracao) {
        return Math.round(pFracao * 100 * 10000) / 10000.0;
    }//arredondarPct
}//ProtocoloActivity
