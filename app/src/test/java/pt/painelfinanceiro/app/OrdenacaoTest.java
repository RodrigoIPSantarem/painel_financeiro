package pt.painelfinanceiro.app;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import pt.painelfinanceiro.app.domain.Dados;
import pt.painelfinanceiro.app.domain.Desempenho;
import pt.painelfinanceiro.app.domain.Operacoes;
import pt.painelfinanceiro.app.domain.Ordenacao;

/**
 * Testes da ordenação das listas que crescem com os anos (Java puro).
 * No exemplo há três registos: o início (1 jan 2024), 31 dez 2024 e 31 dez 2025.
 */
public class OrdenacaoTest {
    private static final String AGORA = "2026-10-25T12:00:00.000Z";

    private static List<Desempenho.Linha> linhas() {
        return Desempenho.calcular(Operacoes.exemploFicticio(LocalDate.of(2026, 10, 25), AGORA)).linhas();
    }

    private static List<String> datas(List<Desempenho.Linha> pLinhas) {
        return pLinhas.stream().map(l -> l.registo().data()).collect(Collectors.toList());
    }

    @Test
    public void registosPorDataNosDoisSentidos() {
        assertEquals(List.of("2025-12-31", "2024-12-31", "2024-01-01"),
            datas(Ordenacao.ordenarRegistos(linhas(), Ordenacao.REGISTOS_RECENTES)));
        assertEquals(List.of("2024-01-01", "2024-12-31", "2025-12-31"),
            datas(Ordenacao.ordenarRegistos(linhas(), Ordenacao.REGISTOS_ANTIGOS)));
    }

    @Test
    public void porRentabilidadeOPontoDePartidaFicaSempreNoFim() {
        List<Desempenho.Linha> l = linhas();
        Desempenho.Linha p2024 = l.get(1), p2025 = l.get(2);
        boolean b2025Melhor = p2025.periodo() > p2024.periodo();
        String melhor = b2025Melhor ? "2025-12-31" : "2024-12-31";
        String pior = b2025Melhor ? "2024-12-31" : "2025-12-31";

        assertEquals(List.of(melhor, pior, "2024-01-01"),
            datas(Ordenacao.ordenarRegistos(l, Ordenacao.REGISTOS_MELHOR_RENTABILIDADE)));
        assertEquals(List.of(pior, melhor, "2024-01-01"),
            datas(Ordenacao.ordenarRegistos(l, Ordenacao.REGISTOS_PIOR_RENTABILIDADE)));
    }

    @Test
    public void porGanhoOsSemCapitalInvestidoFicamNoFim() {
        Dados d = Operacoes.exemploFicticio(LocalDate.of(2026, 10, 25), AGORA);
        d.registos.add(new Dados.Registo("2026-06-30", "aniversario", 9000, 0, 0, 0, 0, 0, AGORA, null));
        List<Desempenho.Linha> l = Desempenho.calcular(d).linhas();
        // ganhos: 950 € (2025), 400 € (2024), 0 € (início) e desconhecido (2026)
        assertEquals(List.of("2025-12-31", "2024-12-31", "2024-01-01", "2026-06-30"),
            datas(Ordenacao.ordenarRegistos(l, Ordenacao.REGISTOS_MAIOR_GANHO)));
    }

    @Test
    public void mesesPorDataReceitaEInvestimento() {
        Dados d = Dados.vazios(AGORA);
        d = Operacoes.guardarReceita(d, "2025-03", 1000, AGORA);
        d = Operacoes.guardarReceita(d, "2025-07", 3000, AGORA);
        d = Operacoes.guardarReceita(d, "2025-11", 2000, AGORA);
        List<Map.Entry<String, Dados.Mes>> meses = new ArrayList<>(d.meses.entrySet());

        assertEquals(List.of("2025-11", "2025-07", "2025-03"), chaves(Ordenacao.ordenarMeses(meses, Ordenacao.MESES_RECENTES)));
        assertEquals(List.of("2025-03", "2025-07", "2025-11"), chaves(Ordenacao.ordenarMeses(meses, Ordenacao.MESES_ANTIGOS)));
        assertEquals(List.of("2025-07", "2025-11", "2025-03"), chaves(Ordenacao.ordenarMeses(meses, Ordenacao.MESES_MAIOR_RECEITA)));
        // sem nada investido há empate: fica primeiro o mais recente
        assertEquals(List.of("2025-11", "2025-07", "2025-03"), chaves(Ordenacao.ordenarMeses(meses, Ordenacao.MESES_MAIOR_INVESTIMENTO)));
    }

    @Test
    public void anosSoFicamDoMaisAntigoParaOMaisRecenteNaOrdemMaisAntigos() {
        Dados d = Dados.vazios(AGORA);
        for (int ano = 2018; ano <= 2026; ano++) d = Operacoes.guardarReceita(d, ano + "-01", 1000, AGORA);
        List<Desempenho.Ano> anos = Desempenho.calcular(d).anos();
        assertEquals(2026, Ordenacao.ordenarAnos(anos, Ordenacao.MESES_RECENTES).get(0).ano());
        assertEquals(2026, Ordenacao.ordenarAnos(anos, Ordenacao.MESES_MAIOR_RECEITA).get(0).ano());
        assertEquals(2018, Ordenacao.ordenarAnos(anos, Ordenacao.MESES_ANTIGOS).get(0).ano());
    }

    @Test
    public void primeirosEUltimosParaListasLongas() {
        List<Integer> vinte = new ArrayList<>();
        for (int i = 1; i <= 20; i++) vinte.add(i);
        assertEquals(List.of(1, 2, 3), Ordenacao.primeiros(vinte, 3));
        assertEquals(List.of(18, 19, 20), Ordenacao.ultimos(vinte, 3));
        assertEquals(20, Ordenacao.primeiros(vinte, 50).size());
        assertEquals(List.of(), Ordenacao.ultimos(List.of(), 10));
    }

    private static List<String> chaves(List<Map.Entry<String, Dados.Mes>> pMeses) {
        return pMeses.stream().map(Map.Entry::getKey).collect(Collectors.toList());
    }
}
