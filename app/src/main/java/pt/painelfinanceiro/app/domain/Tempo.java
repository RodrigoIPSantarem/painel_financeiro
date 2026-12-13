package pt.painelfinanceiro.app.domain;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.YearMonth;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.Locale;

/*
 * Tempo.java
 *
 * Tudo o que é data na app, com a API java.time (LocalDate, YearMonth, Instant).
 *  - Um MÊS identifica-se por uma chave de texto "AAAA-MM" ("2026-12"). Vantagem: ordenar as chaves
 *    como texto dá a ordem certa das datas, por isso podem ser chave primária no SQLite e num TreeMap.
 *  - Os CARIMBOS de atualização ("2026-12-08T17:16:00.000Z") são sempre em UTC e do mesmo comprimento,
 *    para se poderem comparar como texto (o mais recente ganha, ao juntar cópias de segurança).
 *  - Os nomes dos meses seguem o idioma pedido (Locale): "Dezembro 2026" ou "December 2026".
 */
public final class Tempo {
    // Largura fixa: os carimbos comparam-se como texto, por isso têm de ter sempre o mesmo comprimento.
    private static final DateTimeFormatter CARIMBO =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.ROOT).withZone(ZoneOffset.UTC);

    /** Classe só de métodos estáticos: não se cria. */
    private Tempo() {
    }//Tempo

    /** A data e hora atuais em UTC, no formato fixo usado nos carimbos de atualização. */
    public static String agora() {
        return CARIMBO.format(Instant.now());
    }//agora

    /** O mesmo formato dos carimbos, para um instante dado (usado nos testes). */
    public static String carimbo(Instant instante) {
        return CARIMBO.format(instante);
    }//carimbo

    /** A chave do mês de uma data: 2026-10-15 dá "2026-10". */
    public static String chaveMes(LocalDate data) {
        return YearMonth.from(data).toString();
    }//chaveMes

    /** "2026-10" → "Outubro 2026" (ou "October 2026"). */
    public static String rotuloMes(String chave) {
        return rotuloMes(chave, Locale.getDefault());
    }//rotuloMes

    /** Como {@link #rotuloMes(String)}, mas num idioma escolhido. */
    public static String rotuloMes(String chave, Locale idioma) {
        YearMonth ym = YearMonth.parse(chave);
        String mes = ym.getMonth().getDisplayName(TextStyle.FULL_STANDALONE, idioma);
        return mes.substring(0, 1).toUpperCase(idioma) + mes.substring(1) + " " + ym.getYear();
    }//rotuloMes

    /** O nome curto de um mês (1 a 12): "Jan", "Fev"... (ou "Jan", "Feb"...), sem o ponto das abreviaturas. */
    public static String mesCurto(int mes, Locale idioma) {
        String nome = java.time.Month.of(mes).getDisplayName(TextStyle.SHORT_STANDALONE, idioma).replace(".", "");
        return nome.substring(0, 1).toUpperCase(idioma) + nome.substring(1);
    }//mesCurto

    /** Soma n meses (negativo para recuar) a uma chave "AAAA-MM". */
    public static String somarMeses(String chave, int n) {
        return YearMonth.parse(chave).plusMonths(n).toString();
    }//somarMeses

    /** "2026-12-31" → "31 dez 2026" (ou "31 Dec 2026"). */
    public static String dataCurta(String iso) {
        return dataCurta(iso, Locale.getDefault());
    }//dataCurta

    /** Como {@link #dataCurta(String)}, mas num idioma escolhido. */
    public static String dataCurta(String iso, Locale idioma) {
        LocalDate d = LocalDate.parse(iso);
        String mes = d.getMonth().getDisplayName(TextStyle.SHORT, idioma).replace(".", "");
        return d.getDayOfMonth() + " " + mes + " " + d.getYear();
    }//dataCurta
}//Tempo
