package pt.painelfinanceiro.app.ui;

import android.content.Context;

import androidx.core.content.ContextCompat;

import pt.painelfinanceiro.app.R;

/*
 * Cores.java
 *
 * A cor de cada tipo de ativo e de cada parte da divisão da receita, sempre a mesma em todos os ecrãs
 * (listas, barra da divisão, gráfico). As cores estão em res/values/colors.xml e têm uma versão para o
 * tema escuro em res/values-night/colors.xml: ContextCompat.getColor escolhe a certa sozinho.
 */
public final class Cores {
    // cores para os tipos de ativo criados pelo utilizador
    private final static int[] EXTRA = {
        R.color.pilar_extra_1, R.color.pilar_extra_2, R.color.pilar_extra_3, R.color.pilar_extra_4
    };

    /** Classe só de métodos estáticos: não se cria. */
    private Cores() {
    }//Cores

    /** A cor de um tipo de ativo. */
    public static int pilar(Context pContexto, String pId) {
        int cor;
        switch (pId) {
            case "etfs": cor = R.color.pilar_etfs; break;
            case "acoes": cor = R.color.pilar_acoes; break;
            case "cripto": cor = R.color.pilar_cripto; break;
            case "terras": cor = R.color.pilar_terras; break;
            case "renda_fixa": cor = R.color.pilar_renda_fixa; break;
            case "reserva": cor = R.color.pilar_reserva; break;
            default:
                // tipo criado pelo utilizador: o hashCode do id escolhe sempre a mesma das 4 cores extra
                // (floorMod em vez de %, porque o hashCode pode ser negativo)
                cor = EXTRA[Math.floorMod(pId.hashCode(), EXTRA.length)];
                break;
        }
        return ContextCompat.getColor(pContexto, cor);
    }//pilar

    /** A cor de uma parte da divisão da receita (necessidades, desejos, fundo, investimento, amortização). */
    public static int divisao(Context pContexto, String pId) {
        int cor;
        switch (pId) {
            case "desejos": cor = R.color.div_desejos; break;
            case "fundo": cor = R.color.div_fundo; break;
            case "investimento": cor = R.color.div_investimento; break;
            case "amortizacao": cor = R.color.div_amortizacao; break;
            default: cor = R.color.div_despesas; break;
        }
        return ContextCompat.getColor(pContexto, cor);
    }//divisao
}//Cores
