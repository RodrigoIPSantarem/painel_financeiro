package pt.painelfinanceiro.app.domain;

import java.util.ArrayList;
import java.util.List;

/*
 * Returns.java
 *
 * Cálculo da RENTABILIDADE pelo método Dietz Modificado, encadeado entre registos.
 *
 * Problema: se o valor da carteira passou de 1000 € para 1500 €, não quer dizer que rendeu 50%:
 * pode ter metido lá 400 € novos. O método Dietz desconta o dinheiro que entrou (aportes) e saiu
 * (levantamentos), assumindo que entrou a meio do período (por isso o "÷2" no denominador):
 *
 *     rentabilidade = (Vf − Vi − aportes + levantamentos) ÷ (Vi + aportes÷2 − levantamentos÷2)
 *
 * Encadear: a acumulada multiplica os períodos: (1 + acumulada) = (1 + r1) × (1 + r2) × ...
 * (os nomes em inglês vêm da versão web do projeto, de onde esta classe foi trazida).
 */
public final class Returns {
    /** Classe só de métodos estáticos: não se cria. */
    private Returns() {
    }//Returns

    /** Um instante: o valor da carteira e o dinheiro acrescentado e retirado desde o anterior. */
    public record Ponto(double valorTotal, double aportes, double levantamentos) {
    }//Ponto

    /** A rentabilidade de um período e a acumulada desde o primeiro ponto. */
    public record Retorno(double periodo, double acumulada) {
    }//Retorno

    /** (Vf − Vi − aportes + levantamentos) ÷ (Vi + aportes÷2 − levantamentos÷2) */
    public static double periodo(double vi, double vf, double aportes, double levantamentos) {
        double den = vi + aportes / 2 - levantamentos / 2;
        if (den == 0) {
            return 0;
        }
        return (vf - vi - aportes + levantamentos) / den;
    }//periodo

    /** Pontos ordenados por data; o primeiro é o ponto de partida (0%). */
    public static List<Retorno> encadear(List<Ponto> pontos) {
        List<Retorno> saida = new ArrayList<>();
        Ponto anterior = null;
        double acumulada = 0;
        for (Ponto p : pontos) {
            if (anterior == null) {
                saida.add(new Retorno(0, 0));
            } else {
                double per = periodo(anterior.valorTotal(), p.valorTotal(), p.aportes(), p.levantamentos());
                acumulada = (1 + acumulada) * (1 + per) - 1;
                saida.add(new Retorno(per, acumulada));
            }
            anterior = p;
        }
        return saida;
    }//encadear
}//Returns
