package pt.painelfinanceiro.app;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;

import pt.painelfinanceiro.app.domain.Lembrete;
import pt.painelfinanceiro.app.domain.Ordenacao;

/*
 * Preferencias.java
 *
 * As PREFERÊNCIAS DO UTILIZADOR (matéria das aulas: SharedPreferences, CP5 da FUC).
 * São pares chave -> valor gravados num ficheiro XML privado da app. Servem para "gostos":
 *  - o tema (claro, escuro ou igual ao sistema);
 *  - a ordem escolhida nas listas do histórico e da rentabilidade;
 *  - o lembrete mensal (ligado ou não, e em que dia).
 * Os DADOS FINANCEIROS não ficam aqui: ficam na base de dados SQLite (PainelDbHelper).
 *
 * Como nas aulas: as chaves são constantes KEY_..., lê-se com getXxx(chave, valorPorOmissao)
 * e escreve-se com edit().putXxx(chave, valor).apply().
 * apply() grava em segundo plano; commit() grava logo mas bloqueia o thread da interface.
 *
 * O idioma é a exceção: quem o guarda é a AppCompat (setApplicationLocales), não este ficheiro.
 */
public final class Preferencias {
    // nome do ficheiro de preferências (fica em /data/data/<pacote>/shared_prefs/preferencias.xml)
    public final static String FICHEIRO = "preferencias";

    // ---- chaves ----
    public final static String KEY_TEMA = "KEY_TEMA";
    // 2026-11-30 - a ordem escolhida nas listas que crescem com os anos
    public final static String
        KEY_ORDEM_REGISTOS = "KEY_ORDEM_REGISTOS",
        KEY_ORDEM_HISTORICO = "KEY_ORDEM_HISTORICO";
    // 2026-12-08 - lembrete mensal com notificação
    public final static String
        KEY_LEMBRETE_ATIVO = "KEY_LEMBRETE_ATIVO",
        KEY_LEMBRETE_DIA = "KEY_LEMBRETE_DIA";

    // ---- valores possíveis do tema ----
    public final static String TEMA_SISTEMA = "sistema";
    public final static String TEMA_CLARO = "claro";
    public final static String TEMA_ESCURO = "escuro";

    // ---- valores possíveis do idioma ("" = seguir o idioma do telemóvel) ----
    public final static String IDIOMA_SISTEMA = "";
    public final static String IDIOMA_PT = "pt";
    public final static String IDIOMA_EN = "en";

    /** Classe só de métodos estáticos: não se cria (construtor privado). */
    private Preferencias() {
    }//Preferencias

    /**
     * O ficheiro de preferências. MODE_PRIVATE: só esta app o pode ler e escrever.
     * Usa-se o contexto da APLICAÇÃO (não o de um ecrã) para não segurar um ecrã já fechado na memória.
     */
    private static SharedPreferences sp(Context pContexto) {
        return pContexto.getApplicationContext().getSharedPreferences(FICHEIRO, Context.MODE_PRIVATE);
    }//sp

    // ------------------------------------------------------------------ tema

    /** O tema escolhido: "sistema" (por omissão), "claro" ou "escuro". */
    public static String tema(Context pContexto) {
        return sp(pContexto).getString(KEY_TEMA, TEMA_SISTEMA);
    }//tema

    /** Guarda o tema escolhido e põe-no logo em vigor. */
    public static void definirTema(Context pContexto, String pTema) {
        SharedPreferences.Editor ed = sp(pContexto).edit();
        ed.putString(KEY_TEMA, pTema);
        ed.apply();
        aplicarTema(pContexto);
    }//definirTema

    /**
     * Põe em vigor o tema guardado. A AppCompat recria os ecrãs abertos (onDestroy -> onCreate)
     * para os voltar a desenhar com as cores de res/values ou de res/values-night.
     */
    public static void aplicarTema(Context pContexto) {
        switch (tema(pContexto)) {
            case TEMA_CLARO:
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
                break;
            case TEMA_ESCURO:
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
                break;
            default:
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
                break;
        }
    }//aplicarTema

    // ------------------------------------------------------------------ ordenação das listas

    /** A ordem escolhida para os registos de rentabilidade (Ordenacao.REGISTOS_...; por omissão, os mais recentes primeiro). */
    public static int ordemRegistos(Context pContexto) {
        return sp(pContexto).getInt(KEY_ORDEM_REGISTOS, Ordenacao.REGISTOS_RECENTES);
    }//ordemRegistos

    /** Guarda a ordem dos registos de rentabilidade, para o ecrã a respeitar da próxima vez que abrir. */
    public static void definirOrdemRegistos(Context pContexto, int pOrdem) {
        SharedPreferences.Editor ed = sp(pContexto).edit();
        ed.putInt(KEY_ORDEM_REGISTOS, pOrdem);
        ed.apply();
    }//definirOrdemRegistos

    /** A ordem escolhida para os meses do histórico (Ordenacao.MESES_...; por omissão, os mais recentes primeiro). */
    public static int ordemHistorico(Context pContexto) {
        return sp(pContexto).getInt(KEY_ORDEM_HISTORICO, Ordenacao.MESES_RECENTES);
    }//ordemHistorico

    /** Guarda a ordem dos meses do histórico. */
    public static void definirOrdemHistorico(Context pContexto, int pOrdem) {
        SharedPreferences.Editor ed = sp(pContexto).edit();
        ed.putInt(KEY_ORDEM_HISTORICO, pOrdem);
        ed.apply();
    }//definirOrdemHistorico

    // ------------------------------------------------------------------ lembrete mensal (2026-12-08)

    /** Verdadeiro se o utilizador ligou o lembrete mensal (por omissão, desligado). */
    public static boolean lembreteAtivo(Context pContexto) {
        return sp(pContexto).getBoolean(KEY_LEMBRETE_ATIVO, false);
    }//lembreteAtivo

    /** Liga ou desliga o lembrete (quem marca ou desmarca o alarme é a classe Notificacoes). */
    public static void definirLembreteAtivo(Context pContexto, boolean pbAtivo) {
        SharedPreferences.Editor ed = sp(pContexto).edit();
        ed.putBoolean(KEY_LEMBRETE_ATIVO, pbAtivo);
        ed.apply();
    }//definirLembreteAtivo

    /** O dia do mês do lembrete, de 1 a 28 (por omissão, dia 1). */
    public static int diaLembrete(Context pContexto) {
        int dia = sp(pContexto).getInt(KEY_LEMBRETE_DIA, Lembrete.DIA_POR_OMISSAO);
        return Lembrete.diaValido(dia);
    }//diaLembrete

    /** Guarda o dia do mês do lembrete. */
    public static void definirDiaLembrete(Context pContexto, int pDia) {
        SharedPreferences.Editor ed = sp(pContexto).edit();
        ed.putInt(KEY_LEMBRETE_DIA, Lembrete.diaValido(pDia));
        ed.apply();
    }//definirDiaLembrete

    // ------------------------------------------------------------------ idioma

    /**
     * Idioma escolhido dentro da app: "" (igual ao sistema), "pt" ou "en".
     * Quem guarda a escolha é a AppCompat: no Android 13 ou superior, o próprio sistema;
     * antes, o serviço AppLocalesMetadataHolderService declarado no manifesto.
     */
    public static String idioma() {
        LocaleListCompat escolhido = AppCompatDelegate.getApplicationLocales();
        if (escolhido.isEmpty() || escolhido.get(0) == null) return IDIOMA_SISTEMA;
        return escolhido.get(0).getLanguage();
    }//idioma

    /**
     * Muda o idioma da app e recria os ecrãs abertos. Os textos passam a vir de res/values (português)
     * ou de res/values-en (inglês): é a matéria do multilinguismo (objetivo O5 da FUC).
     */
    public static void definirIdioma(String pIdioma) {
        LocaleListCompat lista = pIdioma.isEmpty()
            ? LocaleListCompat.getEmptyLocaleList()
            : LocaleListCompat.forLanguageTags(pIdioma);
        AppCompatDelegate.setApplicationLocales(lista);
    }//definirIdioma
}//Preferencias
