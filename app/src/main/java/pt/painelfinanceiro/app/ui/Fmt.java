package pt.painelfinanceiro.app.ui;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.Currency;
import java.util.Locale;

/*
 * Fmt.java (abreviatura de "formatar")
 *
 * Como os números aparecem no ecrã e como se leem os que o utilizador escreve.
 * Em português usa as regras de Portugal: "1 500,00 €" e "5,7%"; noutro idioma segue o do telemóvel
 * ("€1,500.00"). Quem sabe estas regras é o NumberFormat do Java, a partir do Locale (idioma + país).
 */
public final class Fmt {
    private final static Locale PT = Locale.forLanguageTag("pt-PT");

    /** Classe só de métodos estáticos: não se cria. */
    private Fmt() {
    }//Fmt

    /** O Locale a usar: em português, o de Portugal (e não o do Brasil); nos outros idiomas, o do telemóvel. */
    private static Locale idioma() {
        Locale atual = Locale.getDefault();
        return "pt".equals(atual.getLanguage()) ? PT : atual;
    }//idioma

    /** Um valor em euros: 1500 -> "1 500,00 €". */
    public static String eur(double pValor) {
        NumberFormat f = NumberFormat.getCurrencyInstance(idioma());
        f.setCurrency(Currency.getInstance("EUR"));
        return f.format(pValor);
    }//eur

    /** Uma fração em percentagem, com pCasas casas decimais: 0.057 -> "5,7%". */
    public static String pct(double pFracao, int pCasas) {
        NumberFormat f = NumberFormat.getNumberInstance(idioma());
        f.setMinimumFractionDigits(pCasas);
        f.setMaximumFractionDigits(pCasas);
        return f.format(pFracao * 100) + "%";
    }//pct

    /** Sem casas decimais quando é redonda, com uma quando não é: 0.5 -> "50%", 0.125 -> "12,5%". */
    public static String pctAuto(double pFracao) {
        double v = pFracao * 100;
        boolean bRedonda = Math.abs(v - Math.round(v)) <= 1e-6;
        return pct(pFracao, bRedonda ? 0 : 1);
    }//pctAuto

    /** Percentagem com sinal: 0.057 -> "+5,7%"; -0.006 -> "−0,6%" (sinal de menos tipográfico). */
    public static String spct(double pFracao, int pCasas) {
        String t = pct(Math.abs(pFracao), pCasas);
        return (pFracao < 0 ? "−" : "+") + t;
    }//spct

    /**
     * Lê o que o utilizador escreveu: aceita "1500,5", "1500.5", "1.500,50" e "1,500.50".
     * Texto vazio ou que não seja um número dá null (o chamador decide o que fazer).
     */
    public static Double lerNumero(String pTexto) {
        if (pTexto == null) return null;
        String t = pTexto.trim().replace(" ", "");
        if (t.isEmpty()) return null;

        int virgula = t.lastIndexOf(',');
        int ponto = t.lastIndexOf('.');
        if (virgula >= 0 && ponto >= 0) {
            // tem os dois: o ÚLTIMO símbolo é o decimal, o outro separa os milhares
            t = virgula > ponto ? t.replace(".", "").replace(',', '.') : t.replace(",", "");
        }
        else {
            t = t.replace(',', '.'); // só vírgula: é o decimal português
        }

        try {
            double v = Double.parseDouble(t);
            return Double.isFinite(v) ? v : null; // recusa "Infinity" e "NaN"
        }
        catch (NumberFormatException e) {
            return null;
        }
    }//lerNumero

    /** Número para pôr num campo de edição, sem zeros inúteis: 1500.0 -> "1500", 12.50 -> "12.5". */
    public static String paraCampo(Double pValor) {
        if (pValor == null) return "";
        return BigDecimal.valueOf(pValor).stripTrailingZeros().toPlainString();
    }//paraCampo
}//Fmt
