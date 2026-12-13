package pt.painelfinanceiro.app.lembrete;

import android.Manifest;
import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Locale;

import pt.painelfinanceiro.app.Preferencias;
import pt.painelfinanceiro.app.R;
import pt.painelfinanceiro.app.domain.Dados;
import pt.painelfinanceiro.app.domain.Lembrete;
import pt.painelfinanceiro.app.domain.Tempo;
import pt.painelfinanceiro.app.ui.DefinicoesActivity;
import pt.painelfinanceiro.app.ui.Fmt;
import pt.painelfinanceiro.app.ui.MainActivity;

/*
 * Notificacoes.java
 * 2026-12-08
 *
 * >>> MATÉRIA QUE NÃO FOI DADA NAS AULAS (a "coisa nova" do projeto) <<<
 *
 * Biblioteca de métodos estáticos (como a AmUtil do professor) para o LEMBRETE MENSAL:
 * uma notificação, num dia do mês escolhido pelo utilizador, a lembrar de registar a receita
 * e de investir. Usa quatro peças do Android que não vimos nas aulas:
 *
 *  1) NotificationChannel (canal de notificações)
 *     Desde o Android 8 (API 26, o nosso minSdk), cada notificação tem de pertencer a um canal.
 *     O utilizador pode desligar ou silenciar cada canal nas definições do sistema.
 *
 *  2) NotificationCompat.Builder + NotificationManagerCompat
 *     Constroem e mostram a notificação (ícone, título, texto, o que acontece ao tocar, botões).
 *
 *  3) PendingIntent
 *     Um Intent "para mais tarde", que entregamos a OUTRO (ao sistema). Com ele o sistema pode,
 *     em nosso nome, abrir um ecrã da app quando se toca na notificação, ou enviar um broadcast
 *     ao nosso BroadcastReceiver quando o alarme toca. É o mesmo Intent das aulas, mas adiado.
 *
 *  4) AlarmManager
 *     O "despertador" do sistema: acorda a app numa data e hora, mesmo que esteja fechada.
 *     (Os slides de generalidades referem o "Alarm" do kernel: é este mecanismo.)
 *     Usamos setAndAllowWhileIdle: não é ao segundo, mas não precisa da permissão especial
 *     SCHEDULE_EXACT_ALARM e funciona mesmo com o telemóvel em poupança de energia.
 *
 * A permissão POST_NOTIFICATIONS (Android 13 ou superior) é pedida no ecrã das Definições,
 * da mesma forma que o professor pediu CALL_PHONE no projeto PermsTel.
 */
public final class Notificacoes {
    // identificador do canal (fica gravado no sistema; não se muda depois de publicado)
    public final static String CANAL_LEMBRETES = "lembretes";

    // número da notificação: com o mesmo número, uma notificação nova SUBSTITUI a anterior
    public final static int ID_NOTIFICACAO_LEMBRETE = 1;

    // ação do Intent que o alarme envia ao LembreteRecetor
    public final static String ACAO_LEMBRETE = "pt.painelfinanceiro.app.ACAO_LEMBRETE";

    // códigos dos PendingIntent (servem para os distinguir uns dos outros)
    public final static int REQ_ALARME = 100;
    public final static int REQ_ABRIR_MES = 101;
    public final static int REQ_ABRIR_DEFINICOES = 102;

    /** Classe só de métodos estáticos: não se cria. */
    private Notificacoes() {
    }//Notificacoes

    // ------------------------------------------------------------------ canal

    /**
     * Cria o canal "Lembretes de investimento". Pode chamar-se muitas vezes: se o canal já existir,
     * o sistema só atualiza o nome e a descrição (útil quando o utilizador muda o idioma).
     */
    public static void criarCanal(Context pContexto) {
        NotificationChannel canal = new NotificationChannel(
            CANAL_LEMBRETES,
            pContexto.getString(R.string.canal_lembretes_nome),
            NotificationManager.IMPORTANCE_DEFAULT // faz som, mas não aparece por cima do ecrã
        );
        canal.setDescription(pContexto.getString(R.string.canal_lembretes_descricao));

        NotificationManager nm = pContexto.getSystemService(NotificationManager.class);
        if (nm != null) nm.createNotificationChannel(canal);
    }//criarCanal

    // ------------------------------------------------------------------ permissão

    /**
     * Verdadeiro se a app pode mostrar notificações.
     * Android 13+ (API 33): é preciso a permissão "perigosa" POST_NOTIFICATIONS, dada pelo utilizador.
     * Antes do Android 13 não há permissão a pedir, mas o utilizador pode ter desligado as notificações
     * da app nas definições do sistema; areNotificationsEnabled() cobre os dois casos.
     */
    public static boolean podeNotificar(Context pContexto) {
        boolean bPermissao = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
            || ContextCompat.checkSelfPermission(pContexto, Manifest.permission.POST_NOTIFICATIONS)
                == PackageManager.PERMISSION_GRANTED;
        boolean bLigadas = NotificationManagerCompat.from(pContexto).areNotificationsEnabled();
        return bPermissao && bLigadas;
    }//podeNotificar

    // ------------------------------------------------------------------ mostrar

    /**
     * Mostra a notificação do lembrete para o mês pChave, com um texto que depende da situação do mês.
     * Devolve false se não tiver autorização para notificar.
     */
    public static boolean mostrarLembrete(Context pContexto, Dados pDados, String pChave) {
        // a verificação tem de estar no mesmo método do notify() (o Android Studio avisa se não estiver)
        if (!podeNotificar(pContexto)) return false;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
            && ContextCompat.checkSelfPermission(pContexto, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) return false;

        criarCanal(pContexto);

        Lembrete.Situacao situacao = Lembrete.situacao(pDados, pChave);
        Locale idioma = pContexto.getResources().getConfiguration().getLocales().get(0);
        String mes = Tempo.rotuloMes(pChave, idioma);
        String titulo = pContexto.getString(R.string.lembrete_notificacao_titulo, mes);
        String texto = textoDaSituacao(pContexto, pDados, pChave, situacao);

        NotificationCompat.Builder construtor = new NotificationCompat.Builder(pContexto, CANAL_LEMBRETES)
            .setSmallIcon(R.drawable.ic_notificacao)        // ícone da barra de estado (só branco e transparente)
            .setContentTitle(titulo)
            .setContentText(texto)
            .setStyle(new NotificationCompat.BigTextStyle().bigText(texto)) // texto completo ao expandir
            .setContentIntent(intentAbrirMes(pContexto, pChave))             // tocar = abrir "Este mês"
            .addAction(0, pContexto.getString(R.string.lembrete_acao_definicoes),
                intentAbrirDefinicoes(pContexto))                            // botão "Mudar o lembrete"
            .setAutoCancel(true)                                             // desaparece ao tocar
            .setPriority(NotificationCompat.PRIORITY_DEFAULT);               // para Android 7 e anteriores

        NotificationManagerCompat.from(pContexto).notify(ID_NOTIFICACAO_LEMBRETE, construtor.build());
        return true;
    }//mostrarLembrete

    /** O texto da notificação para cada situação do mês (os textos estão no strings.xml, em pt e en). */
    static String textoDaSituacao(Context pContexto, Dados pDados, String pChave, Lembrete.Situacao pSituacao) {
        Dados.Mes mes = pDados.meses.get(pChave);
        switch (pSituacao) {
            case SEM_RECEITA:
                return pContexto.getString(R.string.lembrete_sem_receita);
            case POR_INVESTIR:
                return pContexto.getString(R.string.lembrete_por_investir, Fmt.eur(mes.receita()));
            case PARCIAL:
                int faltam = mes.pendentes().size();
                // plurals: "Falta 1 tipo" / "Faltam 2 tipos" (getQuantityString escolhe a forma certa)
                return pContexto.getResources().getQuantityString(R.plurals.lembrete_parcial, faltam, faltam);
            default:
                return pContexto.getString(R.string.lembrete_investido);
        }
    }//textoDaSituacao

    /**
     * PendingIntent para abrir o ecrã "Este mês" no mês da notificação.
     * Por dentro é um Intent explícito normal (MainActivity + extra EXTRA_MES), como os das aulas;
     * o PendingIntent só deixa o sistema usá-lo mais tarde, quando o utilizador tocar.
     * FLAG_IMMUTABLE: quem recebe o PendingIntent não o pode alterar (obrigatório desde o Android 12).
     */
    static PendingIntent intentAbrirMes(Context pContexto, String pChave) {
        Intent abrir = new Intent(pContexto, MainActivity.class);
        abrir.putExtra(MainActivity.EXTRA_MES, pChave);
        // NEW_TASK porque não abrimos a partir de um ecrã; CLEAR_TOP para não empilhar ecrãs repetidos
        abrir.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        return PendingIntent.getActivity(pContexto, REQ_ABRIR_MES, abrir,
            PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }//intentAbrirMes

    /** PendingIntent do botão "Mudar o lembrete": abre as Definições da app. */
    static PendingIntent intentAbrirDefinicoes(Context pContexto) {
        Intent abrir = new Intent(pContexto, DefinicoesActivity.class);
        abrir.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        return PendingIntent.getActivity(pContexto, REQ_ABRIR_DEFINICOES, abrir,
            PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }//intentAbrirDefinicoes

    // ------------------------------------------------------------------ alarme

    /**
     * O PendingIntent que o AlarmManager vai "disparar": um broadcast (Intent com a ação ACAO_LEMBRETE)
     * para o nosso LembreteRecetor. É sempre o mesmo (mesmo código e mesmo Intent), por isso
     * agendar de novo SUBSTITUI o alarme anterior e cancelar apanha-o.
     */
    static PendingIntent intentAlarme(Context pContexto) {
        Intent tocar = new Intent(pContexto, LembreteRecetor.class);
        tocar.setAction(ACAO_LEMBRETE);
        return PendingIntent.getBroadcast(pContexto, REQ_ALARME, tocar,
            PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }//intentAlarme

    /** O próximo toque do lembrete, segundo o dia guardado nas preferências. */
    public static LocalDateTime proximoDisparo(Context pContexto) {
        return Lembrete.proximoDisparo(LocalDateTime.now(), Preferencias.diaLembrete(pContexto));
    }//proximoDisparo

    /** Marca no AlarmManager o próximo toque do lembrete (substitui o que existir). */
    public static void agendar(Context pContexto) {
        AlarmManager am = pContexto.getSystemService(AlarmManager.class);
        if (am == null) return;

        LocalDateTime quando = proximoDisparo(pContexto);
        // o AlarmManager quer milissegundos desde 1970 (UTC); convertemos com o fuso do telemóvel
        long millis = quando.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();

        // RTC_WAKEUP: hora "de relógio" e acorda o telemóvel se estiver a dormir
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, intentAlarme(pContexto));
    }//agendar

    /** Desmarca o alarme (quando o utilizador desliga o lembrete). */
    public static void cancelar(Context pContexto) {
        AlarmManager am = pContexto.getSystemService(AlarmManager.class);
        if (am != null) am.cancel(intentAlarme(pContexto));
    }//cancelar

    /**
     * Volta a marcar o alarme se o lembrete estiver ligado.
     * Chamado ao abrir a app, depois de cada toque e depois de o telemóvel reiniciar,
     * porque os alarmes do AlarmManager perdem-se quando o telemóvel desliga.
     */
    public static void agendarSeAtivo(Context pContexto) {
        if (Preferencias.lembreteAtivo(pContexto)) agendar(pContexto);
    }//agendarSeAtivo
}//Notificacoes
