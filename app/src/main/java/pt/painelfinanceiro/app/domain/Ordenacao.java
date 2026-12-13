package pt.painelfinanceiro.app.domain;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/*
 * Ordenacao.java (2026-11-30)
 *
 * Ordenar e encurtar as listas que CRESCEM COM OS ANOS de utilização: os registos de rentabilidade
 * e os meses do histórico. Ao fim de 10 ou 20 anos há centenas de meses e dezenas de registos.
 *
 * O utilizador escolhe a ordem num Spinner (mais recentes, mais antigos, melhor rentabilidade...).
 * As ordens são números inteiros IGUAIS À POSIÇÃO no Spinner, para se guardarem tal e qual nas
 * SharedPreferences (Preferencias.ordemRegistos / ordemHistorico).
 *
 * Ordena-se com Comparator (como o SortingCriterion do professor no FavCaller):
 * Comparator.comparing(...) diz por que campo; .reversed() inverte a ordem.
 * Java puro, sem Android: testa-se na JVM (OrdenacaoTest).
 */
public final class Ordenacao {
    // 2026-11-30
    // ordens possíveis dos registos de rentabilidade (posição na Spinner)
    public final static int
        REGISTOS_RECENTES = 0,
        REGISTOS_ANTIGOS = 1,
        REGISTOS_MELHOR_RENTABILIDADE = 2,
        REGISTOS_PIOR_RENTABILIDADE = 3,
        REGISTOS_MAIOR_GANHO = 4;

    // ordens possíveis dos meses do histórico (posição na Spinner)
    public final static int
        MESES_RECENTES = 0,
        MESES_ANTIGOS = 1,
        MESES_MAIOR_RECEITA = 2,
        MESES_MAIOR_INVESTIMENTO = 3;

    // quantos registos se mostram de cada vez na lista e no gráfico
    public final static int LIMITE_REGISTOS = 10;

    /** Classe só de métodos estáticos: não se cria. */
    private Ordenacao() {
    }//Ordenacao

    /**
     * Devolve os registos (já com a rentabilidade calculada) pela ordem pedida, sem mexer na lista recebida.
     * Nas ordens por rentabilidade, o primeiro registo de todos fica no fim: é o ponto de partida e não tem período.
     * Na ordem por ganho, os registos sem capital investido (ganho desconhecido) ficam no fim.
     *
     * @param pLinhas os registos, por qualquer ordem
     * @param pOrdem  uma das constantes REGISTOS_...
     */
    public static List<Desempenho.Linha> ordenarRegistos
    (
        List<Desempenho.Linha> pLinhas,
        int pOrdem
    )
    {
        List<Desempenho.Linha> ret = new ArrayList<>(pLinhas);
        // a ordem de base é sempre a da data, do mais antigo para o mais recente
        ret.sort(Comparator.comparing((Desempenho.Linha l) -> l.registo().data()));
        Desempenho.Linha partida = ret.isEmpty() ? null : ret.get(0);

        switch (pOrdem) {
            case REGISTOS_ANTIGOS:
                break;
            case REGISTOS_MELHOR_RENTABILIDADE:
            case REGISTOS_PIOR_RENTABILIDADE:
                boolean bMelhor = pOrdem == REGISTOS_MELHOR_RENTABILIDADE;
                ret.remove(partida);
                ret.sort((a, b) -> bMelhor
                    ? Double.compare(b.periodo(), a.periodo())
                    : Double.compare(a.periodo(), b.periodo()));
                if (partida != null) ret.add(partida);
                break;
            case REGISTOS_MAIOR_GANHO:
                ret.sort((a, b) -> {
                    boolean bSemA = a.ganho() == null, bSemB = b.ganho() == null;
                    if (bSemA || bSemB) return Boolean.compare(bSemA, bSemB);
                    return Double.compare(b.ganho(), a.ganho());
                });
                break;
            case REGISTOS_RECENTES:
            default:
                java.util.Collections.reverse(ret);
                break;
        }//switch
        return ret;
    }//ordenarRegistos

    /**
     * Os meses de um ano pela ordem pedida. As ordens por receita e por investimento põem o maior valor primeiro;
     * em caso de empate fica primeiro o mês mais recente.
     *
     * @param pMeses os meses (chave "2026-10" → mês), por qualquer ordem
     * @param pOrdem uma das constantes MESES_...
     */
    public static List<Map.Entry<String, Dados.Mes>> ordenarMeses
    (
        List<Map.Entry<String, Dados.Mes>> pMeses,
        int pOrdem
    )
    {
        List<Map.Entry<String, Dados.Mes>> ret = new ArrayList<>(pMeses);
        Comparator<Map.Entry<String, Dados.Mes>> recentes =
            (a, b) -> b.getKey().compareTo(a.getKey());

        switch (pOrdem) {
            case MESES_ANTIGOS:
                ret.sort(recentes.reversed());
                break;
            case MESES_MAIOR_RECEITA:
                ret.sort(Comparator
                    .comparingDouble((Map.Entry<String, Dados.Mes> e) -> -e.getValue().receita())
                    .thenComparing(recentes));
                break;
            case MESES_MAIOR_INVESTIMENTO:
                ret.sort(Comparator
                    .comparingDouble((Map.Entry<String, Dados.Mes> e) -> -investido(e.getValue()))
                    .thenComparing(recentes));
                break;
            case MESES_RECENTES:
            default:
                ret.sort(recentes);
                break;
        }//switch
        return ret;
    }//ordenarMeses

    /** Os anos pela ordem do histórico: do mais antigo para o mais recente só na ordem MESES_ANTIGOS. */
    public static List<Desempenho.Ano> ordenarAnos
    (
        List<Desempenho.Ano> pAnos,
        int pOrdem
    )
    {
        List<Desempenho.Ano> ret = new ArrayList<>(pAnos);
        boolean bAntigos = pOrdem == MESES_ANTIGOS;
        ret.sort((a, b) -> bAntigos
            ? Integer.compare(a.ano(), b.ano())
            : Integer.compare(b.ano(), a.ano()));
        return ret;
    }//ordenarAnos

    /** Os primeiros {@code pMaximo} elementos (ou todos, se forem menos). */
    public static <T> List<T> primeiros
    (
        List<T> pLista,
        int pMaximo
    )
    {
        return new ArrayList<>(pLista.subList(0, Math.min(pMaximo, pLista.size())));
    }//primeiros

    /** Os últimos {@code pMaximo} elementos, pela mesma ordem (para o gráfico mostrar os anos mais recentes). */
    public static <T> List<T> ultimos
    (
        List<T> pLista,
        int pMaximo
    )
    {
        int inicio = Math.max(0, pLista.size() - pMaximo);
        return new ArrayList<>(pLista.subList(inicio, pLista.size()));
    }//ultimos

    /** Quanto foi investido num mês (0 se ainda nada). */
    private static double investido(Dados.Mes pMes) {
        return pMes.investido() == null ? 0 : pMes.investido();
    }//investido
}//Ordenacao
