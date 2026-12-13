package pt.painelfinanceiro.app.ui;

import android.annotation.SuppressLint;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;

import com.google.android.material.progressindicator.LinearProgressIndicator;

import pt.painelfinanceiro.app.R;

/*
 * NavegadorActivity.java
 * 2026-12-08
 *
 * O "navegador dentro da app", feito como o MyBrowser da aula de 30/11 (projeto A261130_async):
 *  - quem nos abre manda o endereço num extra do Intent, com a chave "URL" (putExtra);
 *  - initUrl() lê esse extra com getIntent().getStringExtra(KEY_URL) e mostra o endereço num TextView;
 *  - initWv() prepara a WebView: liga o JavaScript, põe um WebViewClient e faz loadUrl(mUrl).
 *
 * O que acrescentámos ao exemplo do professor (e o que se pode dizer na apresentação):
 *  1) No MyBrowser, shouldOverrideUrlLoading devolve sempre true, ou seja, a WebView IGNORA os cliques
 *     em ligações. Aqui deixamos navegar dentro da app nas páginas do GitHub (devolve false) e mandamos
 *     as outras para o navegador do telemóvel (devolve true e abre com um Intent implícito ACTION_VIEW).
 *  2) Barra de progresso (WebChromeClient.onProgressChanged) e mensagem "Sem ligação à internet".
 *  3) O botão "voltar" recua nas páginas visitadas antes de fechar o ecrã (OnBackPressedCallback).
 *  4) Ao rodar o ecrã, a página não volta ao início (saveState / restoreState da WebView).
 *  5) No browseByPackage do professor havia um TODO: "avoid app crash if Chrome not installed?".
 *     Aqui, ao abrir fora da app, apanhamos ActivityNotFoundException e mostramos uma mensagem.
 *
 * Usado em: Definições da app > Sobre o projeto > "Ver o README do projeto".
 * Precisa da permissão INTERNET no AndroidManifest.xml (permissão "normal": é dada na instalação,
 * não aparece nenhuma pergunta ao utilizador, ao contrário do CALL_PHONE do projeto PermsTel).
 */
public class NavegadorActivity extends BaseActivity {
    // chave do extra com o endereço a abrir (no professor era a string "URL" escrita à mão)
    public final static String KEY_URL = "URL";

    // a página do README do projeto, já formatada pelo GitHub
    public final static String URL_README =
        "https://github.com/RodrigoIPSantarem/painel_financeiro/blob/master/README.md";

    // só as páginas deste site ficam dentro da app; o resto vai para o navegador do telemóvel
    public final static String SITE_PERMITIDO = "github.com";

    // chave para guardar as páginas visitadas no Bundle quando o ecrã roda
    public final static String KEY_PAGINAS = "KEY_PAGINAS";

    // ---- membros (prefixo m, como o professor) ----
    TextView mTvUrl;                    // mostra o endereço da página atual (como o idTvUrl do MyBrowser)
    WebView mWv;                        // a "janela" que desenha a página web
    LinearProgressIndicator mPbCarregar; // barra de progresso enquanto a página carrega
    LinearLayout mLlErro;               // mensagem "Sem ligação à internet"
    Button mBtnTentarDeNovo;            // dentro da mensagem de erro

    String mUrl;                        // o endereço que recebemos no Intent
    boolean mbFalhou;                   // a última página falhou (prefixo b para booleanos)

    /**
     * Abre este ecrã com o endereço pPara, com um Intent EXPLÍCITO (diz a classe a abrir).
     * É o "browseInApp" do professor: new Intent(A1.this, MyBrowser.class) + putExtra("URL", pUrl).
     */
    public static void abrirNaApp(Context pContexto, String pUrl) {
        Intent irParaNavegador = new Intent(
            pContexto,
            NavegadorActivity.class
        );
        irParaNavegador.putExtra(KEY_URL, pUrl);
        pContexto.startActivity(irParaNavegador);
    }//abrirNaApp

    // ---- como este ecrã se comporta dentro da BaseActivity (barra de topo, menu, navegação) ----

    /** Nenhum separador da barra de navegação fica destacado (este ecrã não é um dos 5 principais). */
    @Override
    protected int separador() {
        return NENHUM;
    }//separador

    /** Não usa o menu geral da app; tem o seu (Recarregar, Abrir no navegador). */
    @Override
    protected boolean temMenu() {
        return false;
    }//temMenu

    /** Mostra a seta de voltar na barra de topo. */
    @Override
    protected boolean temSetaVoltar() {
        return true;
    }//temSetaVoltar

    // ---- listeners guardados em membros, como o professor faz com o mBtnClickHandler ----

    /*
     * WebViewClient: a WebView pergunta-lhe o que fazer em cada página.
     * O professor usou-o para "avoid the kick to the outside behavior": sem WebViewClient,
     * um clique numa ligação abria o navegador do telemóvel e saía da app.
     */
    WebViewClient mWvClienteHandler = new WebViewClient() {
        // chamado antes de abrir uma ligação em que o utilizador tocou
        @Override
        public boolean shouldOverrideUrlLoading
        (
            WebView pView,
            WebResourceRequest pRequest
        )
        {
            Uri endereco = pRequest.getUrl();
            boolean bFicaNaApp = dentroDaApp(endereco);
            if (!bFicaNaApp) abrirComEscolha(endereco);
            // false = "não me intrometo, WebView abre tu"; true = "eu tratei disto, não abras"
            return !bFicaNaApp;
        }//shouldOverrideUrlLoading

        // a página começou a carregar: mostra a barra e o novo endereço
        @Override
        public void onPageStarted
        (
            WebView pView,
            String pUrl,
            Bitmap pFavicon
        )
        {
            mbFalhou = false;
            mPbCarregar.setVisibility(View.VISIBLE);
            mTvUrl.setText(pUrl);
        }//onPageStarted

        // a página acabou de carregar (bem ou mal): esconde a barra
        @Override
        public void onPageFinished
        (
            WebView pView,
            String pUrl
        )
        {
            mPbCarregar.setVisibility(View.GONE);
            mostrarErro(mbFalhou);
        }//onPageFinished

        // falhou o carregamento (por exemplo, sem internet)
        @Override
        public void onReceivedError
        (
            WebView pView,
            WebResourceRequest pRequest,
            WebResourceError pError
        )
        {
            // só interessa o erro da página principal, não de uma imagem ou de um script dentro dela
            if (pRequest.isForMainFrame()) {
                mbFalhou = true;
                mostrarErro(true);
            }
        }//onReceivedError
    };//mWvClienteHandler

    /* WebChromeClient: avisa do progresso (0 a 100) para atualizarmos a barra. */
    WebChromeClient mWvProgressoHandler = new WebChromeClient() {
        @Override
        public void onProgressChanged
        (
            WebView pView,
            int pProgresso
        )
        {
            mPbCarregar.setProgressCompat(pProgresso, true);
        }//onProgressChanged
    };//mWvProgressoHandler

    /* Botão "voltar" do telemóvel: recua uma página na WebView; se não houver página anterior, fecha. */
    OnBackPressedCallback mVoltarHandler = new OnBackPressedCallback(true) {
        @Override
        public void handleOnBackPressed() {
            if (mWv.canGoBack()) mWv.goBack();
            else finish();
        }//handleOnBackPressed
    };//mVoltarHandler

    /* Botão "Tentar de novo" da mensagem de erro. */
    View.OnClickListener mBtnHandler = new View.OnClickListener() {
        @Override
        public void onClick(View pV) {
            boolean bTentarDeNovo = pV.getId() == R.id.idBtnTentarDeNovo;
            if (bTentarDeNovo) recarregar();
        }//onClick
    };//mBtnHandler

    // ---- ciclo de vida ----

    @Override
    protected void onCreate(Bundle pSavedInstanceState) {
        super.onCreate(pSavedInstanceState);
        // iniciar() é da BaseActivity: faz o setContentView, põe a barra de topo e o título
        iniciar(R.layout.activity_navegador, pSavedInstanceState);
        init(pSavedInstanceState);
    }//onCreate

    void init(Bundle pSavedInstanceState) {
        // 1 - bindings (ligar cada membro à sua View do layout, pelo id)
        mTvUrl = findViewById(R.id.idTvUrl);
        mWv = findViewById(R.id.idWv);
        mPbCarregar = findViewById(R.id.idPbCarregar);
        mLlErro = findViewById(R.id.idLlErro);
        mBtnTentarDeNovo = findViewById(R.id.idBtnTentarDeNovo);

        // 2 - behaviors (dar comportamento às Views)
        mBtnTentarDeNovo.setOnClickListener(mBtnHandler);
        getOnBackPressedDispatcher().addCallback(this, mVoltarHandler);

        // 3 - o endereço e a WebView, como no MyBrowser
        initUrl();
        initWv(pSavedInstanceState);
    }//init

    /** Lê o endereço que veio no Intent (extra KEY_URL) e mostra-o; sem extra, abre o README. */
    void initUrl() {
        Intent quemMeChamou = this.getIntent();
        mUrl = quemMeChamou.getStringExtra(KEY_URL);
        if (mUrl == null) mUrl = URL_README;

        mTvUrl.setText(mUrl);
    }//initUrl

    /** Prepara a WebView e carrega a página (ou a que estava aberta antes de rodar o ecrã). */
    @SuppressLint("SetJavaScriptEnabled")
    void initWv(Bundle pSavedInstanceState) {
        mWv.setWebViewClient(mWvClienteHandler);
        mWv.setWebChromeClient(mWvProgressoHandler);

        WebSettings definicoes = mWv.getSettings();
        // o GitHub precisa de JavaScript para mostrar o README (o professor também o ligou)
        // é seguro aqui porque só deixamos abrir páginas https de github.com (ver dentroDaApp)
        definicoes.setJavaScriptEnabled(true);
        definicoes.setDomStorageEnabled(true);

        // depois de rodar o ecrã, recupera as páginas visitadas em vez de voltar ao início
        Bundle paginas = pSavedInstanceState != null ? pSavedInstanceState.getBundle(KEY_PAGINAS) : null;
        boolean bRecuperou = paginas != null && mWv.restoreState(paginas) != null;
        if (!bRecuperou) mWv.loadUrl(mUrl);
    }//initWv

    /** Antes de o ecrã ser destruído (por exemplo, ao rodar), guarda as páginas visitadas. */
    @Override
    protected void onSaveInstanceState(Bundle pOutState) {
        super.onSaveInstanceState(pOutState);
        Bundle paginas = new Bundle();
        mWv.saveState(paginas);
        pOutState.putBundle(KEY_PAGINAS, paginas);
    }//onSaveInstanceState

    /** Ao fechar o ecrã, liberta a WebView (gasta bastante memória). */
    @Override
    protected void onDestroy() {
        if (mWv != null) mWv.destroy();
        super.onDestroy();
    }//onDestroy

    // ---- menu deste ecrã (res/menu/menu_navegador.xml) ----

    @Override
    public boolean onCreateOptionsMenu(Menu pMenu) {
        getMenuInflater().inflate(R.menu.menu_navegador, pMenu);
        return true;
    }//onCreateOptionsMenu

    @Override
    public boolean onOptionsItemSelected(MenuItem pItem) {
        int id = pItem.getItemId();
        if (id == R.id.idMenuRecarregar) {
            recarregar();
            return true;
        }
        if (id == R.id.idMenuAbrirNavegador) {
            String atual = mWv.getUrl();
            abrirComEscolha(Uri.parse(atual != null ? atual : mUrl));
            return true;
        }
        return super.onOptionsItemSelected(pItem);
    }//onOptionsItemSelected

    // ---- auxiliares ----

    /** Verdadeiro para páginas https de github.com (ou de um subdomínio, como gist.github.com). */
    public static boolean dentroDaApp(Uri pEndereco) {
        String site = pEndereco.getHost();
        boolean bHttps = "https".equals(pEndereco.getScheme());
        boolean bGitHub = site != null
            && (site.equals(SITE_PERMITIDO) || site.endsWith("." + SITE_PERMITIDO));
        return bHttps && bGitHub;
    }//dentroDaApp

    /** Volta a pedir a página atual; se nenhuma chegou a carregar, pede outra vez a inicial. */
    void recarregar() {
        mostrarErro(false);
        String atual = mWv.getUrl();
        boolean bSemPagina = atual == null || atual.startsWith("about:");
        if (bSemPagina) mWv.loadUrl(mUrl);
        else mWv.reload();
    }//recarregar

    /** Mostra a mensagem de erro no lugar da página, ou o contrário. */
    void mostrarErro(boolean pbMostrar) {
        mLlErro.setVisibility(pbMostrar ? View.VISIBLE : View.GONE);
        mWv.setVisibility(pbMostrar ? View.INVISIBLE : View.VISIBLE);
    }//mostrarErro

    /**
     * Abre o endereço FORA da app, com um Intent IMPLÍCITO ACTION_VIEW: o sistema escolhe (ou pergunta)
     * qual a app que sabe abrir endereços web. É o "browseByChooser" do professor.
     * Se o telemóvel não tiver nenhum navegador, startActivity lança ActivityNotFoundException;
     * apanhamos a exceção para a app não ir abaixo.
     */
    void abrirComEscolha(Uri pEndereco) {
        Intent intentVer = new Intent(Intent.ACTION_VIEW);
        intentVer.setData(pEndereco);
        try {
            startActivity(intentVer);
        }
        catch (ActivityNotFoundException e) {
            mensagem(R.string.sobre_sem_navegador);
        }
    }//abrirComEscolha
}//NavegadorActivity
