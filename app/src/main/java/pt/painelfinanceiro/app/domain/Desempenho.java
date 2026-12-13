package pt.painelfinanceiro.app.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/*
 * Desempenho.java
 *
 * Tudo o que se mostra sobre o PASSADO (ecrãs Rentabilidade e Histórico):
 *  - cada registo com valor, ganho e rentabilidade do período e acumulada (usa a classe Returns);
 *  - o resumo de cada ano: quanto recebeu, quanto investiu, em quantos meses.
 *
 * De onde vêm os aportes de cada período? Se o utilizador indicou o capital investido nos dois registos,
 * o aporte é a diferença entre eles (se diminuiu, foi um levantamento). Senão, usam-se os aportes e
 * levantamentos escritos no próprio registo.
 */
public final class Desempenho {
    /** Classe só de métodos estáticos: não se cria. */
    private Desempenho() {
    }//Desempenho

    /**
     * Um registo com tudo o que se mostra: valor, capital investido, ganho (em euros e em %),
     * aportes e levantamentos do período e rentabilidade do período e acumulada.
     */
    public record Linha(Dados.Registo registo, double valor, Double investido, Double ganho, Double ganhoPct,
                        double aportes, double levantamentos, double periodo, double acumulada) {
    }//Linha

    /** Resumo de um ano: receita e investido, e em quantos meses houve receita e investimento. */
    public record Ano(int ano, double receita, double investido, int mesesComReceita, int mesesInvestidos) {
    }//Ano

    /** Tudo o que o ecrã "Rentabilidade" e o resumo anual precisam. */
    public record Resumo(List<Linha> linhas, List<Ano> anos, double receitaTotal, double investidoNosMeses) {
        /** O registo mais recente, ou null se não houver registos. */
        public Linha ultima() {
            return linhas.isEmpty() ? null : linhas.get(linhas.size() - 1);
        }//ultima

        /** O registo mais antigo, ou null se não houver registos. */
        public Linha primeira() {
            return linhas.isEmpty() ? null : linhas.get(0);
        }//primeira
    }//Resumo

    /**
     * Calcula o desempenho a partir dos dados: ordena os registos por data, determina os aportes e
     * levantamentos de cada período, encadeia a rentabilidade (Dietz Modificado) e soma a receita e o
     * investido por ano.
     */
    public static Resumo calcular(Dados d) {
        // 1 - registos por ordem de data (as datas "2025-12-31" ordenam-se bem como texto)
        List<Dados.Registo> regs = new ArrayList<>(d.registos);
        regs.sort((a, b) -> a.data().compareTo(b.data()));

        // 2 - aportes (ap) e levantamentos (lev) de cada período

        List<Returns.Ponto> pontos = new ArrayList<>();
        double[] ap = new double[regs.size()];
        double[] lev = new double[regs.size()];
        for (int i = 0; i < regs.size(); i++) {
            Dados.Registo r = regs.get(i);
            if (i == 0) {
                ap[i] = 0;
                lev[i] = 0;
            } else if (r.investido() != null && regs.get(i - 1).investido() != null) {
                double delta = Money.arredondar(r.investido() - regs.get(i - 1).investido());
                ap[i] = Math.max(0, delta);
                lev[i] = Math.max(0, -delta);
            } else {
                ap[i] = r.aportes();
                lev[i] = r.levantamentos();
            }
            pontos.add(new Returns.Ponto(r.valorTotal(), ap[i], lev[i]));
        }
        // 3 - rentabilidade de cada período e acumulada (Dietz Modificado, ver Returns)
        List<Returns.Retorno> ret = Returns.encadear(pontos);

        List<Linha> linhas = new ArrayList<>();
        for (int i = 0; i < regs.size(); i++) {
            Dados.Registo r = regs.get(i);
            Double ganho = r.ganho();
            Double pct = ganho == null || r.investido() == null || r.investido() == 0 ? null : ganho / r.investido();
            linhas.add(new Linha(r, Money.arredondar(r.valorTotal()), r.investido(), ganho, pct, ap[i], lev[i],
                    ret.get(i).periodo(), ret.get(i).acumulada()));
        }

        // 4 - resumo por ano. Para cada ano, um array de 4 posições:
        //     [0] receita, [1] investido, [2] meses com receita, [3] meses investidos
        TreeMap<Integer, double[]> porAno = new TreeMap<>();
        double receitaTotal = 0;
        double investidoTotal = 0;
        for (Map.Entry<String, Dados.Mes> e : d.meses.entrySet()) {
            int ano = Integer.parseInt(e.getKey().substring(0, 4));
            double[] a = porAno.computeIfAbsent(ano, k -> new double[4]);
            Dados.Mes m = e.getValue();
            if (m.receita() > 0) {
                a[0] += m.receita();
                a[2]++;
                receitaTotal += m.receita();
            }
            if (m.algumInvestido()) {
                a[1] += m.investido();
                a[3]++;
                investidoTotal += m.investido();
            }
        }
        List<Ano> anos = new ArrayList<>();
        for (Map.Entry<Integer, double[]> e : porAno.descendingMap().entrySet()) { // do mais recente para o mais antigo
            double[] a = e.getValue();
            anos.add(new Ano(e.getKey(), Money.arredondar(a[0]), Money.arredondar(a[1]), (int) a[2], (int) a[3]));
        }
        return new Resumo(linhas, anos, Money.arredondar(receitaTotal), Money.arredondar(investidoTotal));
    }//calcular
}//Desempenho
