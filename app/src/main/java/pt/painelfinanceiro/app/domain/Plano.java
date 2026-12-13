package pt.painelfinanceiro.app.domain;

import java.util.List;
import java.util.Map;

/*
 * Plano.java
 *
 * O RESULTADO do cálculo de um mês (feito pelo PlanoService), pronto a mostrar no ecrã "Este mês":
 *  - mes       : que mês é e em que estado está (investido, parcial...);
 *  - divisao   : as linhas da divisão da receita (necessidades, desejos, fundo, investir...);
 *  - investir  : quanto vai para investimento;
 *  - destinos  : quanto vai para cada tipo de ativo;
 *  - historico : os meses anteriores;
 *  - avisos    : o que o ecrã deve avisar.
 * Todos são "records" (classes só de dados, imutáveis): o ecrã lê, não altera.
 */
public record Plano(
        MesInfo mes,
        double receita,
        List<Linha> divisao,
        double investir,
        List<DestinoPlano> destinos,
        double totalAtual,
        List<Historico> historico,
        List<Aviso> avisos) {

    /**
     * O estado do mês: se está investido por inteiro ({@code jaInvestido}), só em parte ({@code parcial}),
     * quanto já investiu, em que tipos e se esses valores foram somados aos totais.
     */
    public record MesInfo(String chave, boolean jaInvestido, boolean parcial, Double investido,
                          Map<String, Double> aportes, boolean somado) {
        /** "Outubro 2026" ou "October 2026", conforme o idioma do aparelho. */
        public String rotulo() {
            return Tempo.rotuloMes(chave);
        }//rotulo
    }

    /** Uma linha da divisão da receita (necessidades, desejos, fundo, investir...). */
    public record Linha(String id, String nome, double pct, double valor) {
    }//Linha

    /** A parte de um fundo dentro dos ETFs (por exemplo, 60% no fundo A). */
    public record PieItem(String ticker, double pct, double valor) {
    }//PieItem

    /**
     * O que fazer com um tipo de ativo neste mês: meta, valor atual, peso real, aporte sugerido
     * e se já o marcou como investido ({@code feito}).
     */
    public record DestinoPlano(String id, String nome, double meta, double atual, double real,
                               double aporte, String estado, List<PieItem> pieCore, boolean feito) {
    }

    /** Uma linha do histórico: um mês com a receita e quanto foi investido. */
    public record Historico(String chave, double receita, Double investido) {
        /** O nome do mês, calculado ao mostrar para seguir o idioma atual. */
        public String rotulo() {
            return Tempo.rotuloMes(chave);
        }//rotulo
    }//Historico
}
