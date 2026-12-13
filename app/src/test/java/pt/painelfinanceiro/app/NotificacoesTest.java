package pt.painelfinanceiro.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.Manifest;
import android.app.Activity;
import android.app.AlarmManager;
import android.app.Application;
import android.app.Notification;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.os.Looper;
import android.provider.Settings;
import android.widget.TextView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;

import com.google.android.material.materialswitch.MaterialSwitch;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowActivity;
import org.robolectric.shadows.ShadowAlarmManager;
import org.robolectric.shadows.ShadowNotificationManager;

import java.time.LocalDate;
import java.util.concurrent.atomic.AtomicReference;

import pt.painelfinanceiro.app.data.PainelRepository;
import pt.painelfinanceiro.app.domain.Operacoes;
import pt.painelfinanceiro.app.domain.Tempo;
import pt.painelfinanceiro.app.lembrete.ArranqueRecetor;
import pt.painelfinanceiro.app.lembrete.LembreteRecetor;
import pt.painelfinanceiro.app.lembrete.Notificacoes;
import pt.painelfinanceiro.app.ui.DefinicoesActivity;

/*
 * NotificacoesTest.java
 * 2026-12-08
 *
 * Testes do lembrete mensal com o Robolectric (sem emulador): o Robolectric imita o AlarmManager
 * e o NotificationManager (ShadowAlarmManager, ShadowNotificationManager), por isso conseguimos ver
 * que alarme ficou marcado e que notificação apareceu.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class NotificacoesTest {
    private PainelRepository repo;
    private Application app;
    private ActivityScenario<?> cenario;
    private Activity ecra;
    private final String esteMes = Tempo.chaveMes(LocalDate.now());

    @Before
    public void preparar() {
        repo = PainelApp.repositorio();
        app = ApplicationProvider.getApplicationContext();
    }

    @After
    public void limpar() {
        if (cenario != null) cenario.close();
        app.getSharedPreferences(Preferencias.FICHEIRO, Context.MODE_PRIVATE).edit().clear().commit();
    }

    /** Deixa a base de dados (segundo plano) e o thread principal acabarem o que estão a fazer. */
    private void sincronizar() throws Exception {
        for (int i = 0; i < 3; i++) {
            repo.io().submit(() -> { }).get();
            Shadows.shadowOf(Looper.getMainLooper()).idle();
        }
    }

    private void darPermissao() {
        Shadows.shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS);
    }

    private ShadowNotificationManager notificacoes() {
        return Shadows.shadowOf(app.getSystemService(NotificationManager.class));
    }

    private ShadowAlarmManager alarmes() {
        return Shadows.shadowOf(app.getSystemService(AlarmManager.class));
    }

    private void abrirDefinicoes() throws Exception {
        cenario = ActivityScenario.launch(new Intent(app, DefinicoesActivity.class));
        AtomicReference<Activity> ref = new AtomicReference<>();
        cenario.onActivity(ref::set);
        ecra = ref.get();
        sincronizar();
    }

    /** O canal "Lembretes de investimento" é criado logo no arranque da app (PainelApp). */
    @Test
    public void canalCriadoNoArranque() {
        assertNotNull(app.getSystemService(NotificationManager.class).getNotificationChannel(Notificacoes.CANAL_LEMBRETES));
    }

    /** Ligar o interruptor com a permissão dada grava a preferência e marca o alarme do dia escolhido. */
    @Test
    public void ligarOLembreteMarcaOAlarme() throws Exception {
        darPermissao();
        abrirDefinicoes();
        assertEquals("O lembrete está desligado.",
            ((TextView) ecra.findViewById(R.id.idTvProximoLembrete)).getText().toString());

        ((MaterialSwitch) ecra.findViewById(R.id.idSwLembrete)).setChecked(true);
        sincronizar();

        assertTrue(Preferencias.lembreteAtivo(app));
        assertNotNull(alarmes().getNextScheduledAlarm());
        assertTrue(((TextView) ecra.findViewById(R.id.idTvProximoLembrete)).getText().toString()
            .startsWith("Próximo lembrete:"));

        // desligar desmarca o alarme
        ((MaterialSwitch) ecra.findViewById(R.id.idSwLembrete)).setChecked(false);
        assertFalse(Preferencias.lembreteAtivo(app));
        assertNull(alarmes().getNextScheduledAlarm());
    }

    /** Sem a permissão, ligar o interruptor pede POST_NOTIFICATIONS (como o PermsTel pede CALL_PHONE). */
    @Test
    public void semPermissaoPedeAPermissao() throws Exception {
        abrirDefinicoes();
        ((MaterialSwitch) ecra.findViewById(R.id.idSwLembrete)).setChecked(true);

        ShadowActivity.PermissionsRequest pedido = Shadows.shadowOf(ecra).getLastRequestedPermission();
        assertNotNull(pedido);
        assertEquals(Manifest.permission.POST_NOTIFICATIONS, pedido.requestedPermissions[0]);
        assertEquals(DefinicoesActivity.REQ_PERM_CODE, pedido.requestCode);
        assertFalse(Preferencias.lembreteAtivo(app));
    }

    /** Se o utilizador aceitar na janela do sistema, o lembrete fica ligado. */
    @Test
    public void aceitarAPermissaoLigaOLembrete() throws Exception {
        abrirDefinicoes();
        ((MaterialSwitch) ecra.findViewById(R.id.idSwLembrete)).setChecked(true);

        darPermissao();
        ecra.onRequestPermissionsResult(DefinicoesActivity.REQ_PERM_CODE,
            new String[]{Manifest.permission.POST_NOTIFICATIONS}, new int[]{0});
        sincronizar();

        assertTrue(Preferencias.lembreteAtivo(app));
        assertNotNull(alarmes().getNextScheduledAlarm());
    }

    /** Se recusar "de vez", o interruptor volta a desligado e a app abre as definições da app no sistema. */
    @Test
    public void recusarAPermissaoLevaAsDefinicoesDoSistema() throws Exception {
        abrirDefinicoes();
        ((MaterialSwitch) ecra.findViewById(R.id.idSwLembrete)).setChecked(true);

        ecra.onRequestPermissionsResult(DefinicoesActivity.REQ_PERM_CODE,
            new String[]{Manifest.permission.POST_NOTIFICATIONS}, new int[]{-1});
        sincronizar();

        assertFalse(((MaterialSwitch) ecra.findViewById(R.id.idSwLembrete)).isChecked());
        Intent aberto = Shadows.shadowOf(ecra).getNextStartedActivity();
        assertNotNull(aberto);
        assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, aberto.getAction());
    }

    /** "Enviar um lembrete agora" mostra logo a notificação do mês atual. */
    @Test
    public void botaoDeTesteMostraANotificacao() throws Exception {
        darPermissao();
        abrirDefinicoes();
        ecra.findViewById(R.id.idBtnTestarLembrete).performClick();
        sincronizar();

        assertEquals(1, notificacoes().size());
        Notification n = notificacoes().getAllNotifications().get(0);
        assertEquals("Ainda não registou a receita deste mês. Toque para planear o investimento.",
            n.extras.getString(Notification.EXTRA_TEXT));
        assertNotNull(n.contentIntent);   // tocar abre o ecrã "Este mês"
        assertEquals(1, n.actions.length); // botão "Mudar o lembrete"
    }

    /** Quando o alarme toca com o mês por investir, aparece a notificação e fica marcado o mês seguinte. */
    @Test
    public void alarmeComMesPorInvestirMostraNotificacao() throws Exception {
        darPermissao();
        Preferencias.definirLembreteAtivo(app, true);
        repo.executar(d -> Operacoes.guardarReceita(d, esteMes, 1500, Tempo.agora()), (d, e) -> { });
        sincronizar();

        app.sendBroadcast(new Intent(Notificacoes.ACAO_LEMBRETE).setClass(app, LembreteRecetor.class));
        sincronizar();

        assertEquals(1, notificacoes().size());
        String texto = notificacoes().getAllNotifications().get(0).extras.getString(Notification.EXTRA_TEXT);
        // o separador dos milhares é um espaço especial (não quebrável): tiram-se os espaços para comparar
        assertTrue(texto, texto.replaceAll("[\\s\u00a0\u202f]", "").startsWith("Recebeu1500,00"));
        assertNotNull(alarmes().getNextScheduledAlarm());
    }

    /** Com o mês todo investido, o alarme não incomoda o utilizador (mas marca o mês seguinte). */
    @Test
    public void alarmeComMesInvestidoNaoNotifica() throws Exception {
        darPermissao();
        Preferencias.definirLembreteAtivo(app, true);
        repo.executar(d -> Operacoes.marcarInvestido(
            Operacoes.guardarReceita(d, esteMes, 1500, Tempo.agora()), esteMes, 1500, false, Tempo.agora()),
            (d, e) -> { });
        sincronizar();

        app.sendBroadcast(new Intent(Notificacoes.ACAO_LEMBRETE).setClass(app, LembreteRecetor.class));
        sincronizar();

        assertEquals(0, notificacoes().size());
        assertNotNull(alarmes().getNextScheduledAlarm());
    }

    /** Depois de o telemóvel reiniciar (BOOT_COMPLETED), o alarme volta a ser marcado se o lembrete estiver ligado. */
    @Test
    public void arranqueDoTelemovelVoltaAMarcarOAlarme() {
        Preferencias.definirLembreteAtivo(app, true);
        Notificacoes.cancelar(app);
        assertNull(alarmes().getNextScheduledAlarm());

        new ArranqueRecetor().onReceive(app, new Intent(Intent.ACTION_BOOT_COMPLETED));
        assertNotNull(alarmes().getNextScheduledAlarm());
    }
}
