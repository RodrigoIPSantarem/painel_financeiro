package pt.painelfinanceiro.app.ui;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.RadioGroup;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.annotation.NonNull;

import com.google.android.material.materialswitch.MaterialSwitch;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.ArrayList;
import java.util.Locale;

import pt.painelfinanceiro.app.Preferencias;
import pt.painelfinanceiro.app.R;
import pt.painelfinanceiro.app.domain.Lembrete;
import pt.painelfinanceiro.app.domain.Tempo;
import pt.painelfinanceiro.app.lembrete.Notificacoes;

/*
 * DefinicoesActivity.java
 *
 * Ecrã "Definições da app", aberto pelo menu dos três pontos com um Intent explícito.
 * Cada escolha grava-se logo nas SharedPreferences (classe Preferencias); não há botão "Guardar".
 *
 * Secções:
 *  1) Tema          - RadioGroup (claro, escuro, igual ao sistema)
 *  2) Idioma        - RadioGroup (português, inglês, igual ao sistema): multilinguismo
 *  3) Lembrete      - 2026-12-08: notificação mensal (MATÉRIA NÃO DADA: ver pacote lembrete)
 *                     + pedido da permissão POST_NOTIFICATIONS feito como no projeto PermsTel do professor
 *  4) Sobre         - abre o README do projeto DENTRO da app (NavegadorActivity, como o MyBrowser)
 */
public class DefinicoesActivity extends BaseActivity {
    // ---- permissões (como no A1 do PermsTel) ----
    // "do not forget to assume the permission in AndroidManifest.xml"
    // POST_NOTIFICATIONS só existe no Android 13+; em versões anteriores nunca chegamos a pedi-la
    // (permissaoDada() devolve logo true), por isso o aviso do Android Studio pode ignorar-se
    @SuppressLint("InlinedApi")
    String[] PERMS_NEEDED = {
        Manifest.permission.POST_NOTIFICATIONS
    };
    public final static int REQ_PERM_CODE = 1234;

    // o que o utilizador queria fazer quando pedimos a permissão (para o fazer depois de ele aceitar)
    // é a mesma ideia do mPendingTel do professor
    public final static int PENDENTE_NADA = 0;
    public final static int PENDENTE_LIGAR = 1;
    public final static int PENDENTE_TESTAR = 2;
    int mPendente = PENDENTE_NADA;

    // ---- membros (Views) ----
    RadioGroup mRgTema, mRgIdioma;
    MaterialSwitch mSwLembrete;
    Spinner mSpDiaLembrete;
    TextView mTvProximoLembrete, mTvSobre;
    Button mBtnTestarLembrete, mBtnAbrirProjeto;

    // ---- como este ecrã se comporta dentro da BaseActivity ----

    @Override
    protected int separador() {
        return NENHUM; // não é um dos 5 ecrãs da barra de navegação
    }//separador

    @Override
    protected boolean temMenu() {
        return false; // sem menu dos três pontos
    }//temMenu

    @Override
    protected boolean temSetaVoltar() {
        return true;
    }//temSetaVoltar

    // ---- listeners em membros (como o mBtnHandler do professor) ----

    /* Os dois RadioGroup partilham o mesmo listener; o id do grupo diz qual foi. */
    RadioGroup.OnCheckedChangeListener mRgHandler = new RadioGroup.OnCheckedChangeListener() {
        @Override
        public void onCheckedChanged(RadioGroup pGrupo, int pIdEscolhido) {
            boolean bTema = pGrupo.getId() == R.id.idRgTema;
            boolean bIdioma = pGrupo.getId() == R.id.idRgIdioma;
            if (bTema) escolherTema(pIdEscolhido);
            if (bIdioma) escolherIdioma(pIdEscolhido);
        }//onCheckedChanged
    };//mRgHandler

    /* Interruptor do lembrete. */
    CompoundButton.OnCheckedChangeListener mSwLembreteHandler = new CompoundButton.OnCheckedChangeListener() {
        @Override
        public void onCheckedChanged(CompoundButton pBotao, boolean pbLigado) {
            if (pbLigado) ligarLembrete();
            else desligarLembrete();
        }//onCheckedChanged
    };//mSwLembreteHandler

    /* Spinner do dia: a posição 0 é o dia 1, a posição 27 é o dia 28. */
    AdapterView.OnItemSelectedListener mSpDiaHandler = new AdapterView.OnItemSelectedListener() {
        @Override
        public void onItemSelected(AdapterView<?> pPai, View pV, int pPosicao, long pId) {
            int dia = pPosicao + Lembrete.DIA_MINIMO;
            // o Spinner chama isto também ao ser desenhado pela primeira vez: só gravamos se mudou
            boolean bMudou = dia != Preferencias.diaLembrete(DefinicoesActivity.this);
            if (bMudou) mudarDiaLembrete(dia);
        }//onItemSelected

        @Override
        public void onNothingSelected(AdapterView<?> pPai) {
        }//onNothingSelected
    };//mSpDiaHandler

    /* Os botões do ecrã: um listener para todos, decide pelo id (como o professor faz). */
    View.OnClickListener mBtnHandler = new View.OnClickListener() {
        @Override
        public void onClick(View pV) {
            boolean bTestar = pV.getId() == R.id.idBtnTestarLembrete;
            boolean bProjeto = pV.getId() == R.id.idBtnAbrirProjeto;
            if (bTestar) testarLembrete();
            if (bProjeto) abrirProjeto();
        }//onClick
    };//mBtnHandler

    // ---- ciclo de vida ----

    @Override
    protected void onCreate(Bundle pSavedInstanceState) {
        super.onCreate(pSavedInstanceState);
        iniciar(R.layout.activity_definicoes, pSavedInstanceState);
        init();
    }//onCreate

    void init() {
        // 1 - bindings
        mRgTema = findViewById(R.id.idRgTema);
        mRgIdioma = findViewById(R.id.idRgIdioma);
        mSwLembrete = findViewById(R.id.idSwLembrete);
        mSpDiaLembrete = findViewById(R.id.idSpDiaLembrete);
        mTvProximoLembrete = findViewById(R.id.idTvProximoLembrete);
        mBtnTestarLembrete = findViewById(R.id.idBtnTestarLembrete);
        mTvSobre = findViewById(R.id.idTvSobre);
        mBtnAbrirProjeto = findViewById(R.id.idBtnAbrirProjeto);

        // 2 - estado inicial (ANTES dos listeners, para marcar as opções não disparar gravações)
        mRgTema.check(idDoTema(Preferencias.tema(this)));
        mRgIdioma.check(idDoIdioma(Preferencias.idioma()));
        // o lembrete só conta como ligado se a app ainda puder notificar
        // (o utilizador pode ter retirado a permissão nas definições do sistema)
        mSwLembrete.setChecked(Preferencias.lembreteAtivo(this) && Notificacoes.podeNotificar(this));
        popularSpinnerDias();
        mSpDiaLembrete.setSelection(Preferencias.diaLembrete(this) - Lembrete.DIA_MINIMO);
        mTvSobre.setText(getString(R.string.sobre_texto, versao()));
        mostrarProximoLembrete();

        // 3 - behaviors
        mRgTema.setOnCheckedChangeListener(mRgHandler);
        mRgIdioma.setOnCheckedChangeListener(mRgHandler);
        mSwLembrete.setOnCheckedChangeListener(mSwLembreteHandler);
        mSpDiaLembrete.setOnItemSelectedListener(mSpDiaHandler);
        mBtnTestarLembrete.setOnClickListener(mBtnHandler);
        mBtnAbrirProjeto.setOnClickListener(mBtnHandler);
    }//init

    // ================================================================== 1) tema e 2) idioma

    /** O RadioButton que corresponde ao tema guardado. */
    int idDoTema(String pTema) {
        switch (pTema) {
            case Preferencias.TEMA_CLARO: return R.id.idRbTemaClaro;
            case Preferencias.TEMA_ESCURO: return R.id.idRbTemaEscuro;
            default: return R.id.idRbTemaSistema;
        }
    }//idDoTema

    /** O RadioButton que corresponde ao idioma guardado. */
    int idDoIdioma(String pIdioma) {
        switch (pIdioma) {
            case Preferencias.IDIOMA_PT: return R.id.idRbIdiomaPt;
            case Preferencias.IDIOMA_EN: return R.id.idRbIdiomaEn;
            default: return R.id.idRbIdiomaSistema;
        }
    }//idDoIdioma

    /** Grava o tema escolhido; a AppCompat recria o ecrã com as novas cores. */
    void escolherTema(int pIdRadio) {
        String tema = pIdRadio == R.id.idRbTemaClaro ? Preferencias.TEMA_CLARO
            : pIdRadio == R.id.idRbTemaEscuro ? Preferencias.TEMA_ESCURO
            : Preferencias.TEMA_SISTEMA;
        boolean bMudou = !tema.equals(Preferencias.tema(this));
        if (bMudou) Preferencias.definirTema(this, tema);
    }//escolherTema

    /** Muda o idioma da app; o ecrã é recriado e volta a marcar a opção certa em init(). */
    void escolherIdioma(int pIdRadio) {
        String idioma = pIdRadio == R.id.idRbIdiomaPt ? Preferencias.IDIOMA_PT
            : pIdRadio == R.id.idRbIdiomaEn ? Preferencias.IDIOMA_EN
            : Preferencias.IDIOMA_SISTEMA;
        boolean bMudou = !idioma.equals(Preferencias.idioma());
        if (bMudou) Preferencias.definirIdioma(idioma);
    }//escolherIdioma

    // ================================================================== 3) lembrete mensal

    /**
     * Enche o Spinner com os dias 1 a 28.
     * Como o populateSpinner da AmUtil do professor: o trio da ListView/Spinner é
     * {visualização = Spinner, intermediário = ArrayAdapter, dados = ArrayList}.
     * simple_spinner_item = aspeto fechado; simple_spinner_dropdown_item = aspeto da lista aberta.
     */
    void popularSpinnerDias() {
        ArrayList<String> dias = new ArrayList<>();
        for (int d = Lembrete.DIA_MINIMO; d <= Lembrete.DIA_MAXIMO; d++) dias.add(String.valueOf(d));

        ArrayAdapter<String> ad = new ArrayAdapter<>(
            this,
            android.R.layout.simple_spinner_item,
            dias
        );
        ad.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        mSpDiaLembrete.setAdapter(ad);
    }//popularSpinnerDias

    /** Liga o lembrete; se faltar a permissão, pede-a primeiro (e liga depois, se o utilizador aceitar). */
    void ligarLembrete() {
        if (!permissaoDada()) {
            mPendente = PENDENTE_LIGAR;
            pedirPermissoes();
            return;
        }
        if (!Notificacoes.podeNotificar(this)) {
            // há permissão, mas o utilizador desligou as notificações da app no sistema
            mSwLembrete.setChecked(false);
            mensagem(R.string.lembrete_permissao_manual);
            guiarParaPermissoesDaApp();
            return;
        }
        Preferencias.definirLembreteAtivo(this, true);
        Notificacoes.agendar(this);
        mostrarProximoLembrete();
    }//ligarLembrete

    /** Desliga o lembrete e desmarca o alarme. */
    void desligarLembrete() {
        Preferencias.definirLembreteAtivo(this, false);
        Notificacoes.cancelar(this);
        mostrarProximoLembrete();
    }//desligarLembrete

    /** Grava o novo dia e, se o lembrete estiver ligado, volta a marcar o alarme para esse dia. */
    void mudarDiaLembrete(int pDia) {
        Preferencias.definirDiaLembrete(this, pDia);
        Notificacoes.agendarSeAtivo(this);
        mostrarProximoLembrete();
    }//mudarDiaLembrete

    /** Escreve quando vai tocar o próximo lembrete, na data por extenso do idioma da app. */
    void mostrarProximoLembrete() {
        if (!Preferencias.lembreteAtivo(this)) {
            mTvProximoLembrete.setText(R.string.lembrete_desligado);
            return;
        }
        LocalDateTime quando = Notificacoes.proximoDisparo(this);
        Locale idioma = getResources().getConfiguration().getLocales().get(0);
        String data = quando.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(idioma));
        String hora = quando.format(DateTimeFormatter.ofPattern("HH:mm"));
        mTvProximoLembrete.setText(getString(R.string.lembrete_proximo, data, hora));
    }//mostrarProximoLembrete

    /**
     * "Enviar um lembrete agora": lê os dados em segundo plano (repositório) e mostra logo a notificação
     * do mês atual. Serve para a demonstração, sem esperar pelo dia do mês.
     */
    void testarLembrete() {
        if (!permissaoDada()) {
            mPendente = PENDENTE_TESTAR;
            pedirPermissoes();
            return;
        }
        mRepo.carregar(resposta(dados -> {
            String chaveDesteMes = Tempo.chaveMes(java.time.LocalDate.now());
            boolean bMostrou = Notificacoes.mostrarLembrete(this, dados, chaveDesteMes);
            if (bMostrou) {
                mensagem(R.string.lembrete_enviado);
            }
            else {
                mensagem(R.string.lembrete_permissao_manual);
                guiarParaPermissoesDaApp();
            }
        }));
    }//testarLembrete

    // ---- permissões, como no PermsTel ----

    /**
     * Verdadeiro se a permissão POST_NOTIFICATIONS já foi dada.
     * Antes do Android 13 (API 33) esta permissão não existe em tempo de execução: conta como dada.
     * (é o isPermissionGranted do professor, com checkSelfPermission)
     */
    boolean permissaoDada() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true;
        return this.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
            == PackageManager.PERMISSION_GRANTED;
    }//permissaoDada

    /** Mostra a janela do sistema "Permitir que o Painel Financeiro envie notificações?". */
    void pedirPermissoes() {
        this.requestPermissions(
            PERMS_NEEDED,
            REQ_PERM_CODE
        );
    }//pedirPermissoes

    /**
     * Resposta do utilizador à janela de permissões (o sistema chama este método).
     * Como no PermsTel:
     *  - se aceitou, fazemos o que estava pendente;
     *  - se recusou e ainda se pode explicar (shouldShowRequestPermissionRationale), explicamos com um Toast;
     *  - se recusou "de vez", só nas definições do sistema se pode mudar: levamos o utilizador até lá.
     */
    @SuppressLint("InlinedApi") // só chega aqui no Android 13+ (ver PERMS_NEEDED)
    @Override
    public void onRequestPermissionsResult(
        int pRequestCode,
        @NonNull String[] pPermissions,
        @NonNull int[] pGrantResults
    )
    {
        super.onRequestPermissionsResult(pRequestCode, pPermissions, pGrantResults);
        if (pRequestCode != REQ_PERM_CODE) return;

        int pendente = mPendente;
        mPendente = PENDENTE_NADA;

        if (permissaoDada()) {
            if (pendente == PENDENTE_LIGAR) ligarLembrete();
            if (pendente == PENDENTE_TESTAR) testarLembrete();
            return;
        }

        // recusou: o interruptor volta a desligado (sem disparar o listener, para não gravar nada)
        mSwLembrete.setOnCheckedChangeListener(null);
        mSwLembrete.setChecked(false);
        mSwLembrete.setOnCheckedChangeListener(mSwLembreteHandler);

        boolean bPodeExplicar = this.shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS);
        if (bPodeExplicar) {
            mensagem(R.string.lembrete_permissao_explicacao);
        }
        else {
            mensagem(R.string.lembrete_permissao_manual);
            guiarParaPermissoesDaApp();
        }
    }//onRequestPermissionsResult

    /**
     * Abre as definições do sistema desta app (onde se ligam as permissões e as notificações).
     * É o guideUserToAppPermissions do professor: Intent com Settings.ACTION_APPLICATION_DETAILS_SETTINGS
     * e um Uri "package:<nome do pacote>".
     */
    void guiarParaPermissoesDaApp() {
        Intent intentIrParaDetalhes = new Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS
        );
        Uri uriDetalhesDaApp = Uri.fromParts(
            "package",
            this.getPackageName(),
            null
        );
        intentIrParaDetalhes.setData(uriDetalhesDaApp);
        try {
            startActivity(intentIrParaDetalhes);
        }
        catch (android.content.ActivityNotFoundException e) {
            // em alguns telemóveis muito alterados pelo fabricante este ecrã pode não existir
            mensagem(R.string.lembrete_permissao_manual);
        }
    }//guiarParaPermissoesDaApp

    // ================================================================== 4) sobre o projeto

    /** Abre o README do projeto dentro da app, no nosso navegador (NavegadorActivity). */
    void abrirProjeto() {
        NavegadorActivity.abrirNaApp(this, NavegadorActivity.URL_README);
    }//abrirProjeto

    /** A versão da app (versionName do app/build.gradle), lida do PackageManager. */
    String versao() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        }
        catch (PackageManager.NameNotFoundException e) {
            return "?";
        }
    }//versao
}//DefinicoesActivity
