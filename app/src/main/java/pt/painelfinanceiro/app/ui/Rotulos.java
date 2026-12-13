package pt.painelfinanceiro.app.ui;

import android.content.Context;

import pt.painelfinanceiro.app.R;
import pt.painelfinanceiro.app.domain.Protocolo;

/*
 * Rotulos.java
 *
 * O domain trabalha com IDENTIFICADORES fixos ("etfs", "verde", "despesas"...), que não dependem do idioma.
 * Esta classe traduz cada identificador no NOME que o utilizador vê, a partir do strings.xml
 * (português em res/values, inglês em res/values-en). É uma parte do multilinguismo da app.
 */
final class Rotulos {
    /** Classe só de métodos estáticos: não se cria. */
    private Rotulos() {
    }//Rotulos

    /**
     * Nome de um tipo de ativo.
     * Os de fábrica aparecem traduzidos, a não ser que o utilizador lhes tenha mudado o nome;
     * os criados pelo utilizador aparecem com o nome que ele escolheu (pAlternativa).
     */
    static String pilar(Context pContexto, String pId, String pAlternativa) {
        String padrao = Protocolo.nomePadrao(pId);
        boolean bRenomeado = pAlternativa != null && padrao != null && !pAlternativa.equals(padrao);
        if (bRenomeado) return pAlternativa;
        switch (pId) {
            case "etfs": return pContexto.getString(R.string.pilar_etfs);
            case "acoes": return pContexto.getString(R.string.pilar_acoes);
            case "cripto": return pContexto.getString(R.string.pilar_cripto);
            case "terras": return pContexto.getString(R.string.pilar_terras);
            case "reserva": return pContexto.getString(R.string.pilar_reserva);
            case "renda_fixa": return pContexto.getString(R.string.pilar_renda_fixa);
            default: return pAlternativa;
        }
    }//pilar

    /** Nome de uma linha da divisão da receita (necessidades, desejos, ...). */
    static String linha(Context pContexto, String pId, String pAlternativa) {
        switch (pId) {
            case "despesas": return pContexto.getString(R.string.linha_despesas);
            case "desejos": return pContexto.getString(R.string.linha_desejos);
            case "fundo": return pContexto.getString(R.string.linha_fundo);
            case "investimento": return pContexto.getString(R.string.linha_investimento);
            case "amortizacao": return pContexto.getString(R.string.linha_amortizacao);
            default: return pAlternativa;
        }
    }//linha

    /** Zona de dívida já com a palavra "Zona" ("Zona verde"), ou "Não tenho dívidas". */
    static String zona(Context pContexto, String pId, String pAlternativa) {
        switch (pId) {
            case "nenhuma": return pContexto.getString(R.string.sem_dividas);
            case "verde": return pContexto.getString(R.string.zona_x, pContexto.getString(R.string.zona_verde));
            case "amarela": return pContexto.getString(R.string.zona_x, pContexto.getString(R.string.zona_amarela));
            case "laranja": return pContexto.getString(R.string.zona_x, pContexto.getString(R.string.zona_laranja));
            case "vermelha": return pContexto.getString(R.string.zona_x, pContexto.getString(R.string.zona_vermelha));
            case "emergencia": return pContexto.getString(R.string.zona_x, pContexto.getString(R.string.zona_emergencia));
            default: return pContexto.getString(R.string.zona_x, pAlternativa);
        }
    }//zona
}//Rotulos
