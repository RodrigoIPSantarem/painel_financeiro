package pt.painelfinanceiro.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Looper;
import android.view.View;
import android.webkit.WebView;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Spinner;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.fakes.RoboMenuItem;
import org.robolectric.shadows.ShadowDialog;
import org.robolectric.shadows.ShadowToast;

import java.time.LocalDate;
import java.util.concurrent.atomic.AtomicReference;

import pt.painelfinanceiro.app.data.PainelRepository;
import pt.painelfinanceiro.app.domain.Dados;
import pt.painelfinanceiro.app.domain.Operacoes;
import pt.painelfinanceiro.app.domain.Ordenacao;
import pt.painelfinanceiro.app.domain.Tempo;
import pt.painelfinanceiro.app.ui.DadosActivity;
import pt.painelfinanceiro.app.ui.DefinicoesActivity;
import pt.painelfinanceiro.app.ui.NavegadorActivity;
import pt.painelfinanceiro.app.ui.GraficoBarrasView;
import pt.painelfinanceiro.app.ui.HistoricoActivity;
import pt.painelfinanceiro.app.ui.MainActivity;
import pt.painelfinanceiro.app.ui.Fmt;
import pt.painelfinanceiro.app.ui.ProtocoloActivity;
import pt.painelfinanceiro.app.ui.RegistoActivity;
import pt.painelfinanceiro.app.ui.RentabilidadeActivity;
import pt.painelfinanceiro.app.ui.ValoresActivity;

/**
 * Testes da interface na JVM (Robolectric): abrem cada Activity a sério, com SQLite real,
 * e verificam que os ecrãs mostram e gravam o que devem e que navegam com Intents.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class InterfaceTest {
    private PainelRepository repo;
    private ActivityScenario<?> cenario;
    private Activity ecra;

    @Before
    public void preparar() {
        repo = PainelApp.repositorio();
    }

    @After
    public void limpar() {
        if (cenario != null) cenario.close();
        Context ctx = ApplicationProvider.getApplicationContext();
        ctx.getSharedPreferences(Preferencias.FICHEIRO, Context.MODE_PRIVATE).edit().clear().commit();
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
        Preferencias.definirIdioma(Preferencias.IDIOMA_SISTEMA);
    }

    /** Deixa a base de dados (segundo plano) e o thread principal acabarem o que estão a fazer. */
    private void sincronizar() throws Exception {
        for (int i = 0; i < 3; i++) {
            repo.io().submit(() -> { }).get();
            Shadows.shadowOf(Looper.getMainLooper()).idle();
        }
    }

    private void carregarExemplo() throws Exception {
        repo.executar(d -> Operacoes.exemploFicticio(LocalDate.now(), Tempo.agora()), (d, e) -> { });
        sincronizar();
    }

    private void abrir(Class<? extends Activity> classe) throws Exception {
        abrir(new Intent(ApplicationProvider.getApplicationContext(), classe));
    }

    private void abrir(Intent intent) throws Exception {
        if (cenario != null) cenario.close();
        cenario = ActivityScenario.launch(intent);
        AtomicReference<Activity> ref = new AtomicReference<>();
        cenario.onActivity(ref::set);
        ecra = ref.get();
        sincronizar();
    }

    @SuppressWarnings("unchecked")
    private <T extends View> T vista(int id) {
        return (T) ecra.findViewById(id);
    }

    private String texto(int id) {
        return ((TextView) ecra.findViewById(id)).getText().toString();
    }

    /** Um campo criado no código (os campos dos tipos de ativo), encontrado pela etiqueta. */
    private EditText campo(String etiqueta) {
        return (EditText) ecra.getWindow().getDecorView().findViewWithTag(etiqueta);
    }

    private void clicarEmConfirmar() throws Exception {
        sincronizar();
        AlertDialog dialogo = (AlertDialog) ShadowDialog.getLatestDialog();
        assertNotNull("devia haver um diálogo de confirmação", dialogo);
        dialogo.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        sincronizar();
    }

    // ---------- Este mês ----------

    @Test
    public void barraDeNavegacaoTemOsCincoEcras() throws Exception {
        abrir(MainActivity.class);
        assertEquals("Este mês", texto(R.id.idNavEsteMes));
        assertEquals("Histórico", texto(R.id.idNavHistorico));
        assertEquals("Rentabilidade", texto(R.id.idNavRentabilidade));
        assertEquals("Os meus valores", texto(R.id.idNavValores));
        assertEquals("Dados", texto(R.id.idNavDados));
        assertTrue(vista(R.id.idNavEsteMes).isSelected());
        assertFalse(vista(R.id.idNavDados).isSelected());
    }

    @Test
    public void esteMesMostraOPlanoComOsDadosDeExemplo() throws Exception {
        carregarExemplo();
        abrir(MainActivity.class);

        assertEquals("Este mês", texto(R.id.idTvTitulo));
        assertTrue(texto(R.id.idTvOndeInvestir).contains("375,00"));
        assertEquals(View.VISIBLE, vista(R.id.idCardInvestir).getVisibility());
        assertEquals(View.GONE, vista(R.id.idCardInvestido).getVisibility());
        assertEquals(5, ((LinearLayout) vista(R.id.idListaDestinos)).getChildCount());
        assertEquals("1500", texto(R.id.idEtReceita));
    }

    @Test
    public void jaInvestiGravaORegistoESomaAosTotais() throws Exception {
        carregarExemplo();
        double etfsAntes = repo.lerAgora().valores.get("etfs");
        abrir(MainActivity.class);

        vista(R.id.idBtnInvestir).performClick();
        clicarEmConfirmar();

        Dados d = repo.lerAgora();
        String chave = Tempo.chaveMes(LocalDate.now());
        assertTrue(d.meses.get(chave).jaInvestido());
        assertEquals(375.0, d.meses.get(chave).investido(), 0);
        assertEquals(etfsAntes + 307.1, d.valores.get("etfs"), 0.001);

        // O ecrã passa a mostrar o mês como registado
        assertEquals(View.VISIBLE, vista(R.id.idCardInvestido).getVisibility());
        assertEquals(View.GONE, vista(R.id.idCardInvestir).getVisibility());
        assertTrue(texto(R.id.idTvInvestidoTitulo).contains("já está registado"));
        assertFalse(vista(R.id.idEtReceita).isEnabled());

        // O orçamento do mês continua visível depois de investir
        assertEquals(View.VISIBLE, vista(R.id.idCardDivisao).getVisibility());
        assertTrue(((LinearLayout) vista(R.id.idListaDivisao)).getChildCount() >= 3);
    }

    @Test
    public void mudarParaOMesAnteriorMostraOEcraDeCorrecao() throws Exception {
        carregarExemplo();
        abrir(MainActivity.class);

        vista(R.id.idBtnAnterior).performClick();

        String anterior = Tempo.rotuloMes(Tempo.somarMeses(Tempo.chaveMes(LocalDate.now()), -1));
        assertEquals(anterior, texto(R.id.idTvTitulo));
        assertEquals(View.VISIBLE, vista(R.id.idBtnHoje).getVisibility());
        assertTrue(texto(R.id.idTvSubtitulo).contains("pode registar ou corrigir"));
        assertEquals("", texto(R.id.idEtReceita));
    }

    @Test
    public void escreverAReceitaMostraBotaoGuardarEGuardaNaBaseDeDados() throws Exception {
        abrir(MainActivity.class);
        assertEquals(View.GONE, vista(R.id.idBtnGuardarReceita).getVisibility());

        ((EditText) vista(R.id.idEtReceita)).setText("2000");
        assertEquals(View.VISIBLE, vista(R.id.idBtnGuardarReceita).getVisibility());
        vista(R.id.idBtnGuardarReceita).performClick();
        sincronizar();

        assertEquals(2000.0, repo.lerAgora().meses.get(Tempo.chaveMes(LocalDate.now())).receita(), 0);
        assertEquals(View.GONE, vista(R.id.idBtnGuardarReceita).getVisibility());
    }

    @Test
    public void abrirOEcraComUmMesNoIntentMostraEsseMes() throws Exception {
        carregarExemplo();
        repo.executar(d -> Operacoes.guardarReceita(d, "2025-12", 1000, Tempo.agora()), (d, e) -> { });
        sincronizar();

        Intent intent = new Intent(ApplicationProvider.getApplicationContext(), MainActivity.class);
        intent.putExtra(MainActivity.EXTRA_MES, "2025-12");
        abrir(intent);

        assertEquals("Dezembro 2025", texto(R.id.idTvTitulo));
        assertEquals("1000", texto(R.id.idEtReceita));
    }

    @Test
    public void rodarOEcraNaoPerdeOQueOUtilizadorEscreveu() throws Exception {
        carregarExemplo();
        abrir(MainActivity.class);
        ((EditText) vista(R.id.idEtReceita)).setText("1800");

        cenario.recreate();
        cenario.onActivity(a -> ecra = a);
        sincronizar();

        assertEquals("1800", texto(R.id.idEtReceita)); // não foi substituído pelos 1500 guardados
        assertEquals(View.VISIBLE, vista(R.id.idBtnGuardarReceita).getVisibility());
    }

    // ---------- Navegação e menu ----------

    @Test
    public void barraDeNavegacaoAbreOutroEcraComUmIntent() throws Exception {
        abrir(MainActivity.class);

        vista(R.id.idNavHistorico).performClick();

        Intent aberto = Shadows.shadowOf(ecra).getNextStartedActivity();
        assertNotNull(aberto);
        assertEquals(HistoricoActivity.class.getName(), aberto.getComponent().getClassName());
    }

    @Test
    public void irDeUmEcraSecundarioParaOutroSubstituiOPrimeiro() throws Exception {
        abrir(HistoricoActivity.class);

        vista(R.id.idNavValores).performClick();

        Intent aberto = Shadows.shadowOf(ecra).getNextStartedActivity();
        assertEquals(ValoresActivity.class.getName(), aberto.getComponent().getClassName());
        assertTrue(ecra.isFinishing());
    }

    @Test
    public void voltarAEsteMesLimpaOsEcrasPorCima() throws Exception {
        abrir(DadosActivity.class);

        vista(R.id.idNavEsteMes).performClick();

        Intent aberto = Shadows.shadowOf(ecra).getNextStartedActivity();
        assertEquals(MainActivity.class.getName(), aberto.getComponent().getClassName());
        assertTrue((aberto.getFlags() & Intent.FLAG_ACTIVITY_CLEAR_TOP) != 0);
    }

    @Test
    public void menuAbreAsDefinicoesDaAppComUmIntent() throws Exception {
        abrir(MainActivity.class);

        assertTrue(ecra.onOptionsItemSelected(new RoboMenuItem(R.id.idMenuDefinicoesApp)));

        Intent aberto = Shadows.shadowOf(ecra).getNextStartedActivity();
        assertNotNull(aberto);
        assertEquals(DefinicoesActivity.class.getName(), aberto.getComponent().getClassName());
    }

    @Test
    public void escolherTemaEscuroGravaNasPreferenciasEAplica() throws Exception {
        abrir(DefinicoesActivity.class);
        assertTrue(((android.widget.RadioButton) vista(R.id.idRbTemaSistema)).isChecked());

        ((android.widget.RadioButton) vista(R.id.idRbTemaEscuro)).setChecked(true);

        assertEquals(Preferencias.TEMA_ESCURO, Preferencias.tema(ApplicationProvider.getApplicationContext()));
        assertEquals(AppCompatDelegate.MODE_NIGHT_YES, AppCompatDelegate.getDefaultNightMode());
    }

    @Test
    public void escolherIdiomaInglesMudaOIdiomaDaAppSemDependerDoSistema() throws Exception {
        abrir(DefinicoesActivity.class);
        assertTrue(((android.widget.RadioButton) vista(R.id.idRbIdiomaSistema)).isChecked());
        assertEquals(Preferencias.IDIOMA_SISTEMA, Preferencias.idioma());

        ((android.widget.RadioButton) vista(R.id.idRbIdiomaEn)).setChecked(true);
        assertEquals(Preferencias.IDIOMA_EN, Preferencias.idioma());

        ((android.widget.RadioButton) vista(R.id.idRbIdiomaSistema)).setChecked(true);
        assertEquals(Preferencias.IDIOMA_SISTEMA, Preferencias.idioma());
    }

    @Test
    public void partilharSemReceitaAvisaEComReceitaAbreOSeletor() throws Exception {
        abrir(MainActivity.class);
        ecra.onOptionsItemSelected(new RoboMenuItem(R.id.idMenuPartilhar));
        assertNull(Shadows.shadowOf(ecra).getNextStartedActivity()); // nada para partilhar
        assertTrue(ShadowToast.getTextOfLatestToast().startsWith("Ainda não há nada para partilhar"));

        carregarExemplo();
        abrir(MainActivity.class);
        ecra.onOptionsItemSelected(new RoboMenuItem(R.id.idMenuPartilhar));

        Intent seletor = Shadows.shadowOf(ecra).getNextStartedActivity();
        assertNotNull(seletor);
        assertEquals(Intent.ACTION_CHOOSER, seletor.getAction());
        Intent envio = seletor.getParcelableExtra(Intent.EXTRA_INTENT);
        assertEquals(Intent.ACTION_SEND, envio.getAction());
        String texto = envio.getStringExtra(Intent.EXTRA_TEXT);
        assertTrue(texto, texto.contains("Painel Financeiro"));
        assertTrue(texto, texto.replaceAll("\\s|\u00a0", "").contains("1500,00"));
        assertTrue(texto, texto.contains("375,00"));
    }

    // ---------- Histórico ----------

    @Test
    public void historicoAgrupaPorAnoEAbreUmMesPassado() throws Exception {
        carregarExemplo();
        repo.executar(d -> Operacoes.guardarReceita(d, "2025-12", 1000, Tempo.agora()), (d, e) -> { });
        sincronizar();
        abrir(HistoricoActivity.class);

        assertTrue(texto(R.id.idTvTotal).contains("500,00"));
        ListView lista = vista(R.id.idLvHistorico);
        // Só o ano mais recente vem aberto: 2026 (cabeçalho), o mês atual, 2025 (cabeçalho fechado)
        assertEquals(3, lista.getAdapter().getCount());
        lista.performItemClick(lista.getAdapter().getView(2, null, lista), 2, 2); // abre 2025
        // 2026 (cabeçalho), o mês atual, 2025 (cabeçalho), Dezembro 2025
        assertEquals(4, lista.getAdapter().getCount());
        assertEquals(2, lista.getAdapter().getViewTypeCount());
        View linha = lista.getAdapter().getView(3, null, lista);
        assertEquals("Dezembro 2025", ((TextView) linha.findViewById(R.id.idTvRotulo)).getText().toString());

        linha.findViewById(R.id.idBtnAbrir).performClick();

        Intent aberto = Shadows.shadowOf(ecra).getNextStartedActivity();
        assertEquals(MainActivity.class.getName(), aberto.getComponent().getClassName());
        assertEquals("2025-12", aberto.getStringExtra(MainActivity.EXTRA_MES));
    }

    @Test
    public void historicoVazioMostraOTextoDeAjuda() throws Exception {
        abrir(HistoricoActivity.class);
        assertEquals(View.VISIBLE, vista(R.id.idTvVazio).getVisibility());
    }

    // ---------- Rentabilidade e registos ----------

    @Test
    public void rentabilidadeMostraAAcumuladaDosRegistos() throws Exception {
        carregarExemplo();
        abrir(RentabilidadeActivity.class);

        assertEquals("+14,0%", texto(R.id.idTvAcumulada));
        assertEquals("+7,3%", texto(R.id.idTvUltimo));
        assertEquals(3, ((LinearLayout) vista(R.id.idListaRegistos)).getChildCount());
        // o separador de milhares pode variar (espaço ou nenhum), por isso compara-se sem espaços
        assertTrue(texto(R.id.idTvValor).replaceAll("\\s|\u00a0", "").contains("8350,00"));
        assertTrue(texto(R.id.idTvGanho).contains("950,00"));
        assertTrue(texto(R.id.idTvGanho).contains("+12,8%"));
        assertEquals(View.VISIBLE, vista(R.id.idCardGrafico).getVisibility());
        assertEquals(3, ((GraficoBarrasView) vista(R.id.idGrafico)).getBarras().size());
    }

    @Test
    public void novoRegistoAbreOEcraDoRegistoComUmIntent() throws Exception {
        abrir(RentabilidadeActivity.class);
        vista(R.id.idBtnNovo).performClick();

        Intent aberto = Shadows.shadowOf(ecra).getNextStartedActivity();
        assertEquals(RegistoActivity.class.getName(), aberto.getComponent().getClassName());
        assertNull(aberto.getStringExtra(RegistoActivity.EXTRA_DATA));
    }

    @Test
    public void tocarNumRegistoAbreOEcraEmModoEdicaoComADataNoIntent() throws Exception {
        carregarExemplo();
        abrir(RentabilidadeActivity.class);
        LinearLayout lista = vista(R.id.idListaRegistos);

        lista.getChildAt(0).performClick();

        Intent aberto = Shadows.shadowOf(ecra).getNextStartedActivity();
        assertEquals(RegistoActivity.class.getName(), aberto.getComponent().getClassName());
        assertNotNull(aberto.getStringExtra(RegistoActivity.EXTRA_DATA));
    }

    @Test
    public void novoRegistoComCapitalInvestidoGravaEFechaOEcra() throws Exception {
        carregarExemplo();
        abrir(RegistoActivity.class);
        ((EditText) vista(R.id.idEtCapital)).setText("8000");

        vista(R.id.idBtnGuardarRegisto).performClick();
        sincronizar();

        String dezembro = LocalDate.now().getYear() + "-12-31";
        Dados.Registo r = repo.lerAgora().registos.stream().filter(x -> x.data().equals(dezembro)).findFirst().orElseThrow();
        assertEquals(8000.0, r.investido(), 0);
        assertEquals(1440.0, r.etfs(), 0); // preenchido com "Os meus valores"
        assertEquals(600.0, r.aportes(), 0); // 8000 − 7400 do registo anterior
        assertTrue(ecra.isFinishing());
    }

    @Test
    public void editarRegistoMostraOsValoresGuardados() throws Exception {
        carregarExemplo();
        String data = repo.lerAgora().registos.get(0).data();
        Intent intent = new Intent(ApplicationProvider.getApplicationContext(), RegistoActivity.class);
        intent.putExtra(RegistoActivity.EXTRA_DATA, data);
        abrir(intent);

        assertEquals(Fmt(repo.lerAgora().registos.get(0).etfs()), campo("valor_etfs").getText().toString());
    }

    private static String Fmt(double v) {
        return pt.painelfinanceiro.app.ui.Fmt.paraCampo(v);
    }

    @Test
    public void registoComValorNegativoMostraAMensagemEFicaNoEcra() throws Exception {
        abrir(RegistoActivity.class);
        campo("valor_etfs").setText("-100");

        vista(R.id.idBtnGuardarRegisto).performClick();
        sincronizar();

        assertFalse(ecra.isFinishing());
        assertNotNull(ShadowToast.getTextOfLatestToast());
        assertTrue(repo.lerAgora().registos.isEmpty());
    }

    // ---------- Os meus valores ----------

    @Test
    public void valoresMostraOsCamposEGuardaAlteracoes() throws Exception {
        carregarExemplo();
        abrir(ValoresActivity.class);

        assertTrue(texto(R.id.idTvTotal).contains("750,00"));
        assertEquals("585", texto(R.id.idEtDespesas));

        ((EditText) vista(R.id.idEtFundo)).setText("4000");
        vista(R.id.idBtnGuardar).performClick();
        sincronizar();

        Dados d = repo.lerAgora();
        assertEquals(4000.0, d.definicoes.fundoEmergencia(), 0);
        assertEquals(1440.0, d.valores.get("etfs"), 0);
        assertEquals("Guardado.", ShadowToast.getTextOfLatestToast());
    }

    // ---------- Dados ----------

    @Test
    public void dadosMostraOResumoEApagarPedeConfirmacao() throws Exception {
        carregarExemplo();
        abrir(DadosActivity.class);
        assertTrue(texto(R.id.idTvResumoDados).contains("registos de rentabilidade: 3"));

        vista(R.id.idBtnApagar).performClick();
        assertTrue(repo.lerAgora().meses.size() > 0); // ainda não apagou: pediu confirmação
        clicarEmConfirmar();

        assertTrue(repo.lerAgora().meses.isEmpty());
        assertTrue(repo.lerAgora().registos.isEmpty());
        assertEquals("Dados apagados.", ShadowToast.getTextOfLatestToast());
    }

    // ---------- Melhorias: escolher mês por ano ----------

    /** O diálogo de escolher mês muda de ano com as setas e abre o mês tocado. */
    @Test
    public void escolherMesPorAnoAbreOMesTocado() throws Exception {
        carregarExemplo();
        abrir(MainActivity.class);
        int ano = LocalDate.now().getYear();

        vista(R.id.idBtnEscolherMes).performClick();
        sincronizar();
        AlertDialog dialogo = (AlertDialog) ShadowDialog.getLatestDialog();
        assertEquals(String.valueOf(ano), ((TextView) dialogo.findViewById(R.id.idTvAno)).getText().toString());
        String resumo = ((TextView) dialogo.findViewById(R.id.idTvResumoAno)).getText().toString();
        assertTrue(resumo, resumo.replaceAll("\\s|\u00a0", "").contains("1500,00"));

        dialogo.findViewById(R.id.idBtnAnoAnterior).performClick();
        dialogo.findViewById(R.id.idBtnAnoAnterior).performClick();
        assertEquals(String.valueOf(ano - 2), ((TextView) dialogo.findViewById(R.id.idTvAno)).getText().toString());
        dialogo.getWindow().getDecorView().findViewWithTag("mes_3").performClick();
        sincronizar();

        assertEquals("Março " + (ano - 2), texto(R.id.idTvTitulo));
        assertFalse(dialogo.isShowing());
    }

    /** 2026-12-09 - no cartão da receita escolhem-se o mês e o ano (dois Spinner) e o ecrã abre esse mês. */
    @Test
    public void escolherMesEAnoNoCartaoDaReceita() throws Exception {
        carregarExemplo();
        abrir(MainActivity.class);
        int ano = LocalDate.now().getYear();
        Spinner spMes = vista(R.id.idSpMesReceita);
        Spinner spAno = vista(R.id.idSpAnoReceita);

        // começa no mês de hoje
        assertEquals(LocalDate.now().getMonthValue() - 1, spMes.getSelectedItemPosition());
        assertEquals(String.valueOf(ano), spAno.getSelectedItem().toString());
        assertEquals("Março", spMes.getAdapter().getItem(2).toString());

        // escolhe março do ano passado
        spAno.setSelection(posicao(spAno, String.valueOf(ano - 1)));
        sincronizar();
        spMes.setSelection(2);
        sincronizar();

        assertEquals("Março " + (ano - 1), texto(R.id.idTvTitulo));
        String chave = (ano - 1) + "-03";
        Dados.Mes guardado = repo.lerAgora().meses.get(chave);
        String esperado = guardado == null || guardado.receita() <= 0 ? "" : Fmt.paraCampo(guardado.receita());
        assertEquals(esperado, texto(R.id.idEtReceita));

        // as setas também mudam os Spinner
        vista(R.id.idBtnSeguinte).performClick();
        sincronizar();
        assertEquals(3, spMes.getSelectedItemPosition());
        assertEquals("Abril " + (ano - 1), texto(R.id.idTvTitulo));
    }

    /** A posição de um texto num Spinner. */
    private static int posicao(Spinner pSp, String pTexto) {
        for (int i = 0; i < pSp.getAdapter().getCount(); i++) {
            if (pSp.getAdapter().getItem(i).toString().equals(pTexto)) return i;
        }
        return -1;
    }

    // ---------- Melhorias: Já investi por tipo de ativo ----------

    /**
     * No diálogo de "Já investi" desmarca-se um tipo: o mês fica em parte. "Já investi mais" mostra só o que
     * falta e acrescenta-o ao que já estava (não anula o que já tinha marcado).
     */
    @Test
    public void jaInvestiUmTipoDeCadaVezEDepoisOQueFalta() throws Exception {
        carregarExemplo();
        String chave = Tempo.chaveMes(LocalDate.now());
        abrir(MainActivity.class);

        vista(R.id.idBtnInvestir).performClick();
        sincronizar();
        AlertDialog dialogo = (AlertDialog) ShadowDialog.getLatestDialog();
        ListView lista = dialogo.getListView();
        assertEquals(2, lista.getAdapter().getCount()); // ETFs e ações (os outros não recebem nada este mês)
        assertTrue(lista.isItemChecked(0) && lista.isItemChecked(1)); // vêm todos escolhidos
        assertEquals(View.GONE, dialogo.getButton(AlertDialog.BUTTON_NEUTRAL).getVisibility()); // só Guardar e Cancelar
        lista.performItemClick(lista.getAdapter().getView(1, null, lista), 1, 1); // tira as ações
        dialogo.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        sincronizar();

        Dados d = repo.lerAgora();
        assertTrue(d.meses.get(chave).parcial());
        assertEquals(307.1, d.meses.get(chave).investido(), 0);
        assertEquals(View.VISIBLE, vista(R.id.idCardInvestir).getVisibility());
        assertEquals(View.VISIBLE, vista(R.id.idTvParcial).getVisibility());
        assertEquals(View.VISIBLE, vista(R.id.idBtnCorrigirParcial).getVisibility());
        assertEquals(View.GONE, vista(R.id.idCbSomar).getVisibility());
        assertFalse(vista(R.id.idEtReceita).isEnabled());

        // "Já investi mais": só aparece o que falta (as ações), já escolhido
        vista(R.id.idBtnInvestir).performClick();
        sincronizar();
        AlertDialog segundo = (AlertDialog) ShadowDialog.getLatestDialog();
        assertEquals(1, segundo.getListView().getAdapter().getCount());
        assertTrue(segundo.getListView().getAdapter().getItem(0).toString().startsWith(ecra.getString(R.string.pilar_acoes)));
        assertTrue(segundo.getListView().isItemChecked(0));
        segundo.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        sincronizar();

        assertTrue(repo.lerAgora().meses.get(chave).jaInvestido());
        assertEquals(View.VISIBLE, vista(R.id.idCardInvestido).getVisibility());
    }

    /** Num mês em parte, "Corrigir o que marquei" mostra todos com o estado atual e permite desmarcar. */
    @Test
    public void corrigirOQueMarqueiNumMesEmParte() throws Exception {
        carregarExemplo();
        String chave = Tempo.chaveMes(LocalDate.now());
        abrir(MainActivity.class);

        vista(R.id.idBtnInvestir).performClick();
        sincronizar();
        AlertDialog dialogo = (AlertDialog) ShadowDialog.getLatestDialog();
        ListView lista = dialogo.getListView();
        lista.performItemClick(lista.getAdapter().getView(1, null, lista), 1, 1); // só os ETFs
        dialogo.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        sincronizar();

        vista(R.id.idBtnCorrigirParcial).performClick();
        sincronizar();
        AlertDialog corrigir = (AlertDialog) ShadowDialog.getLatestDialog();
        ListView todos = corrigir.getListView();
        assertEquals(2, todos.getAdapter().getCount());
        assertTrue(todos.isItemChecked(0));
        assertFalse(todos.isItemChecked(1));
        todos.performItemClick(todos.getAdapter().getView(0, null, todos), 0, 0); // desmarca os ETFs
        corrigir.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        sincronizar();

        assertFalse(repo.lerAgora().meses.get(chave).algumInvestido());
        assertEquals(View.GONE, vista(R.id.idBtnCorrigirParcial).getVisibility());
    }

    // ---------- Melhorias: tipos de ativo e definições ----------

    @Test
    public void osMeusValoresAbreOEcraDeGerirTipos() throws Exception {
        abrir(ValoresActivity.class);
        vista(R.id.idBtnGerirTipos).performClick();

        Intent aberto = Shadows.shadowOf(ecra).getNextStartedActivity();
        assertEquals(ProtocoloActivity.class.getName(), aberto.getComponent().getClassName());
    }

    /** Criar um tipo no ecrã de gerir faz aparecer um campo novo em "Os meus valores". */
    @Test
    public void criarTipoDeAtivoAcrescentaUmCampoEmOsMeusValores() throws Exception {
        carregarExemplo();
        abrir(ProtocoloActivity.class);
        assertEquals(6, ((LinearLayout) vista(R.id.idListaTipos)).getChildCount());

        vista(R.id.idBtnNovoTipo).performClick();
        sincronizar();
        AlertDialog dialogo = (AlertDialog) ShadowDialog.getLatestDialog();
        View raiz = dialogo.getWindow().getDecorView();
        ((EditText) raiz.findViewWithTag("nome_tipo")).setText("Ouro");
        ((EditText) raiz.findViewWithTag("meta_tipo")).setText("5");
        dialogo.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        sincronizar();

        assertFalse(dialogo.isShowing());
        assertEquals(7, ((LinearLayout) vista(R.id.idListaTipos)).getChildCount());
        assertEquals(0.05, repo.lerAgora().protocolo().matrizIdade.get("23-30").get("ouro"), 0);
        // a fase passou a somar 105%: a mensagem avisa onde se corrige
        assertTrue(ShadowToast.getTextOfLatestToast().contains("105%"));

        abrir(ValoresActivity.class);
        campo("valor_ouro").setText("250");
        vista(R.id.idBtnGuardar).performClick();
        sincronizar();
        assertEquals(250.0, repo.lerAgora().valores.get("ouro"), 0);
    }

    /** Um nome vazio mostra o erro e o diálogo fica aberto, com o que já se escreveu. */
    @Test
    public void tipoSemNomeMostraOErroENaoFechaODialogo() throws Exception {
        abrir(ProtocoloActivity.class);
        vista(R.id.idBtnNovoTipo).performClick();
        sincronizar();
        AlertDialog dialogo = (AlertDialog) ShadowDialog.getLatestDialog();
        ((EditText) dialogo.getWindow().getDecorView().findViewWithTag("meta_tipo")).setText("5");

        dialogo.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        sincronizar();

        assertTrue(dialogo.isShowing());
        assertEquals("Indique um nome.", ShadowToast.getTextOfLatestToast());
    }

    /** O interruptor de cada tipo esconde-o: deixa de ter campo em "Os meus valores". */
    @Test
    public void esconderTipoTiraOCampoDeOsMeusValores() throws Exception {
        carregarExemplo();
        abrir(ProtocoloActivity.class);
        View linhaCripto = ((LinearLayout) vista(R.id.idListaTipos)).getChildAt(2); // etfs, acoes, cripto...
        ((android.widget.CompoundButton) linhaCripto.findViewById(R.id.idSwVisivel)).setChecked(false);
        sincronizar();

        assertTrue(repo.lerAgora().protocolo().ocultos.contains("cripto"));
        abrir(ValoresActivity.class);
        assertNull(campo("valor_cripto"));
        assertNotNull(campo("valor_etfs"));
    }

    // ---------- Melhorias: editar registos de rentabilidade ----------

    @Test
    public void botaoEditarDoRegistoAbreAEdicao() throws Exception {
        carregarExemplo();
        abrir(RentabilidadeActivity.class);
        View linha = ((LinearLayout) vista(R.id.idListaRegistos)).getChildAt(0);

        linha.findViewById(R.id.idBtnEditar).performClick();

        Intent aberto = Shadows.shadowOf(ecra).getNextStartedActivity();
        assertEquals(RegistoActivity.class.getName(), aberto.getComponent().getClassName());
        assertEquals("2025-12-31", aberto.getStringExtra(RegistoActivity.EXTRA_DATA));
    }

    /** Ao editar, os aportes guardados aparecem no campo e pode corrigir-se os levantamentos. */
    @Test
    public void editarRegistoMostraOsAportesECorrigeOsLevantamentos() throws Exception {
        carregarExemplo();
        Intent intent = new Intent(ApplicationProvider.getApplicationContext(), RegistoActivity.class);
        intent.putExtra(RegistoActivity.EXTRA_DATA, "2024-12-31");
        abrir(intent);
        assertEquals("800", texto(R.id.idEtAportes));

        ((EditText) vista(R.id.idEtLevantamentos)).setText("50");
        vista(R.id.idBtnGuardarRegisto).performClick();
        sincronizar();

        Dados.Registo r = repo.lerAgora().registos.stream().filter(x -> x.data().equals("2024-12-31")).findFirst().orElseThrow();
        assertEquals(50.0, r.levantamentos(), 0);
        assertEquals(800.0, r.aportes(), 0);
        assertTrue(ecra.isFinishing());
    }

    // ---------- Ordenação para muitos anos ----------

    /** A ordem escolhida muda a lista, fica nas SharedPreferences e volta a valer ao reabrir o ecrã. */
    @Test
    public void rentabilidadeOrdenaPelaEscolhaEGuardaNasPreferencias() throws Exception {
        carregarExemplo();
        abrir(RentabilidadeActivity.class);
        LinearLayout lista = vista(R.id.idListaRegistos);
        assertTrue(((TextView) lista.getChildAt(0).findViewById(R.id.idTvData)).getText().toString().startsWith("31 dez 2025"));

        ((android.widget.Spinner) vista(R.id.idSpOrdemRegistos)).setSelection(Ordenacao.REGISTOS_ANTIGOS);
        sincronizar();

        assertTrue(((TextView) lista.getChildAt(0).findViewById(R.id.idTvData)).getText().toString().startsWith("1 jan 2024"));
        assertEquals(Ordenacao.REGISTOS_ANTIGOS, Preferencias.ordemRegistos(ApplicationProvider.getApplicationContext()));

        abrir(RentabilidadeActivity.class);
        assertEquals(Ordenacao.REGISTOS_ANTIGOS, ((android.widget.Spinner) vista(R.id.idSpOrdemRegistos)).getSelectedItemPosition());
        LinearLayout outra = vista(R.id.idListaRegistos);
        assertTrue(((TextView) outra.getChildAt(0).findViewById(R.id.idTvData)).getText().toString().startsWith("1 jan 2024"));
    }

    /** Com 15 anos de registos a lista mostra 10 e o botão mostra os outros; o gráfico fica com os 10 mais recentes. */
    @Test
    public void muitosRegistosMostramDezEOBotaoMostraTodos() throws Exception {
        repo.executar(d -> {
            Dados n = d;
            for (int ano = 2010; ano <= 2024; ano++) {
                double investido = 1000.0 * (ano - 2009);
                n = Operacoes.gerarRegisto(n, ano + "-12-31", "31dez", investido,
                    java.util.Map.of("etfs", investido * 1.1), null, null, Tempo.agora());
            }
            return n;
        }, (d, e) -> { });
        sincronizar();
        abrir(RentabilidadeActivity.class);

        LinearLayout lista = vista(R.id.idListaRegistos);
        assertEquals(10, lista.getChildCount());
        assertEquals(View.VISIBLE, vista(R.id.idBtnMostrarTodos).getVisibility());
        assertTrue(texto(R.id.idBtnMostrarTodos).contains("15"));
        assertEquals(10, ((GraficoBarrasView) vista(R.id.idGrafico)).getBarras().size());
        assertEquals(View.VISIBLE, vista(R.id.idTvGraficoNota).getVisibility());

        vista(R.id.idBtnMostrarTodos).performClick();
        assertEquals(15, lista.getChildCount());
        assertTrue(texto(R.id.idBtnMostrarTodos).contains("10"));
    }

    /** No histórico, os anos antigos vêm fechados e a ordem "Maior receita" põe o mês com mais receita primeiro. */
    @Test
    public void historicoAbreOAnoTocadoEOrdenaPelaReceita() throws Exception {
        repo.executar(d -> {
            Dados n = Operacoes.guardarReceita(d, "2025-03", 1000, Tempo.agora());
            n = Operacoes.guardarReceita(n, "2025-07", 3000, Tempo.agora());
            return Operacoes.guardarReceita(n, "2026-01", 1500, Tempo.agora());
        }, (d, e) -> { });
        sincronizar();
        abrir(HistoricoActivity.class);
        ListView lista = vista(R.id.idLvHistorico);
        assertEquals(3, lista.getAdapter().getCount()); // 2026, janeiro 2026, 2025 fechado

        ((android.widget.Spinner) vista(R.id.idSpOrdemHistorico)).setSelection(Ordenacao.MESES_MAIOR_RECEITA);
        sincronizar();
        lista.performItemClick(lista.getAdapter().getView(2, null, lista), 2, 2);

        assertEquals(5, lista.getAdapter().getCount());
        View linha = lista.getAdapter().getView(3, null, lista);
        assertEquals("Julho 2025", ((TextView) linha.findViewById(R.id.idTvRotulo)).getText().toString());
        assertEquals(Ordenacao.MESES_MAIOR_RECEITA, Preferencias.ordemHistorico(ApplicationProvider.getApplicationContext()));
    }

    // ---------- Sobre o projeto e apagar tipos de fábrica ----------

    /** "Ver o README do projeto" abre o ecrã do README dentro da app, com um Intent explícito. */
    @Test
    public void sobreOProjetoAbreOReadmeDentroDaApp() throws Exception {
        abrir(DefinicoesActivity.class);
        assertTrue(texto(R.id.idTvSobre).contains("Rodrigo Silva"));

        vista(R.id.idBtnAbrirProjeto).performClick();

        Intent aberto = Shadows.shadowOf(ecra).getNextStartedActivity();
        assertNotNull(aberto);
        assertEquals(NavegadorActivity.class.getName(), aberto.getComponent().getClassName());
        // o endereço vai num extra, como no MyBrowser do professor
        assertEquals(NavegadorActivity.URL_README, aberto.getStringExtra(NavegadorActivity.KEY_URL));
    }

    /** O navegador lê o endereço do extra "URL", mostra-o no TextView e carrega-o na WebView. */
    @Test
    public void navegadorCarregaOEnderecoRecebidoNoIntent() throws Exception {
        Intent pedido = new Intent(ApplicationProvider.getApplicationContext(), NavegadorActivity.class);
        pedido.putExtra(NavegadorActivity.KEY_URL, NavegadorActivity.URL_README);
        abrir(pedido);

        WebView pagina = vista(R.id.idWv);
        assertEquals(NavegadorActivity.URL_README, Shadows.shadowOf(pagina).getLastLoadedUrl());
        assertEquals(NavegadorActivity.URL_README, texto(R.id.idTvUrl));
        assertTrue(pagina.getSettings().getJavaScriptEnabled());
        assertEquals("Sobre o projeto", ecra.getTitle().toString());
    }

    /** Só as páginas do GitHub ficam dentro da app; as outras ligações vão para o navegador. */
    @Test
    public void navegadorSoAbreOGitHubDentroDaApp() throws Exception {
        assertTrue(NavegadorActivity.dentroDaApp(Uri.parse(NavegadorActivity.URL_README)));
        assertTrue(NavegadorActivity.dentroDaApp(Uri.parse("https://gist.github.com/x")));
        assertFalse(NavegadorActivity.dentroDaApp(Uri.parse("http://github.com/x")));
        assertFalse(NavegadorActivity.dentroDaApp(Uri.parse("https://exemplo.pt")));
        assertFalse(NavegadorActivity.dentroDaApp(Uri.parse("https://github.com.exemplo.pt")));
    }

    /**
     * Com a app em inglês, os títulos que vêm do manifesto também ficam em inglês. Corre em Android 12 (API 32),
     * onde o idioma da app é aplicado pela AppCompat e o erro aparecia ("Definições da app" com a app em inglês).
     */
    @Test
    @Config(sdk = 32)
    public void tituloDasDefinicoesSegueOIdiomaDaApp() throws Exception {
        Preferencias.definirIdioma(Preferencias.IDIOMA_EN);
        abrir(DefinicoesActivity.class);
        assertEquals("App settings", ecra.getTitle().toString());

        abrir(NavegadorActivity.class);
        assertEquals("About the project", ecra.getTitle().toString());
    }

    /** "Apagar" também existe nos tipos de fábrica (por exemplo ETFs Core) e tira o campo de "Os meus valores". */
    @Test
    public void apagarUmTipoDeFabricaPeloDialogo() throws Exception {
        carregarExemplo();
        abrir(ProtocoloActivity.class);
        ((LinearLayout) vista(R.id.idListaTipos)).getChildAt(0).findViewById(R.id.idBtnEditar).performClick(); // ETFs Core
        sincronizar();
        AlertDialog dialogo = (AlertDialog) ShadowDialog.getLatestDialog();

        dialogo.getButton(AlertDialog.BUTTON_NEUTRAL).performClick(); // Apagar
        clicarEmConfirmar();

        assertFalse(repo.lerAgora().protocolo().pilares.containsKey("etfs"));
        assertEquals(5, ((LinearLayout) vista(R.id.idListaTipos)).getChildCount());
        abrir(ValoresActivity.class);
        assertNull(campo("valor_etfs"));
    }
}
