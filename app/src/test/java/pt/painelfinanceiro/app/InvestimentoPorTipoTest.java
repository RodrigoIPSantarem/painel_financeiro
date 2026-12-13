package pt.painelfinanceiro.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import pt.painelfinanceiro.app.domain.Dados;
import pt.painelfinanceiro.app.domain.DadosJson;
import pt.painelfinanceiro.app.domain.Desempenho;
import pt.painelfinanceiro.app.domain.Operacoes;
import pt.painelfinanceiro.app.domain.Plano;
import pt.painelfinanceiro.app.domain.PlanoService;
import pt.painelfinanceiro.app.domain.RegraException;
import pt.painelfinanceiro.app.domain.Tempo;

/**
 * Testes das melhorias às regras (Java puro): "Já investi" por tipo de ativo (um, vários ou todos),
 * registos de rentabilidade com mais tipos de ativo e edição completa, e nomes curtos dos meses.
 * No exemplo, o plano de outubro de 2026 com 1500 € de receita manda investir 375 €: 307,10 € em ETFs e 67,90 € em ações.
 */
public class InvestimentoPorTipoTest {
    private static final String CH = "2026-10";
    private static final String AGORA = "2026-10-25T12:00:00.000Z";
    private static final String DEPOIS = "2026-10-26T12:00:00.000Z";

    private static Dados exemplo() {
        return Operacoes.exemploFicticio(LocalDate.of(2026, 10, 25), AGORA);
    }

    private static Plano.DestinoPlano destino(Plano p, String id) {
        return p.destinos().stream().filter(d -> d.id().equals(id)).findFirst().orElseThrow();
    }

    // ---------- Já investi por tipo de ativo ----------

    @Test
    public void marcarSoUmTipoDeixaOMesEmParteESomaSoEsse() {
        Dados d0 = exemplo();
        Dados d1 = Operacoes.definirInvestidos(d0, CH, 1500, Set.of("etfs"), true, AGORA);
        Dados.Mes m = d1.meses.get(CH);

        assertTrue(m.parcial());
        assertFalse(m.jaInvestido());
        assertEquals(307.1, m.investido(), 0);
        assertEquals(java.util.List.of("acoes"), m.pendentes());
        assertEquals(d0.valores.get("etfs") + 307.1, d1.valores.get("etfs"), 0.001);
        assertEquals(d0.valores.get("acoes"), d1.valores.get("acoes"), 0);
        // A receita fica bloqueada a partir do primeiro tipo marcado (o plano ficou fixado).
        assertThrows(RegraException.class, () -> Operacoes.guardarReceita(d1, CH, 1600, AGORA));
    }

    @Test
    public void oPlanoFixadoNaoMudaDepoisDeSomarOPrimeiroTipo() {
        Dados d1 = Operacoes.definirInvestidos(exemplo(), CH, 1500, Set.of("etfs"), true, AGORA);
        Plano p = PlanoService.calcular(d1, d1.protocolo(), CH, null);

        assertTrue(p.mes().parcial());
        assertTrue(destino(p, "etfs").feito());
        assertFalse(destino(p, "acoes").feito());
        assertEquals(67.9, destino(p, "acoes").aporte(), 0); // continua o que era, apesar de os ETFs já terem subido
        assertEquals(375.0, p.investir(), 0);
    }

    @Test
    public void marcarOsQueFaltamDaOMesmoQueMarcarTudoDeUmaVez() {
        Dados tudo = Operacoes.marcarInvestido(exemplo(), CH, 1500, true, AGORA);
        Dados aos = Operacoes.definirInvestidos(exemplo(), CH, 1500, Set.of("acoes"), true, AGORA);
        aos = Operacoes.marcarInvestido(aos, CH, 1500, true, DEPOIS); // "Marcar todos": os que faltam

        assertTrue(aos.meses.get(CH).jaInvestido());
        assertEquals(375.0, aos.meses.get(CH).investido(), 0);
        assertEquals(tudo.valores, aos.valores);
        assertThrows(RegraException.class, () -> Operacoes.marcarInvestido(tudo, CH, 1500, true, DEPOIS));
    }

    @Test
    public void desmarcarUmTipoTiraOValorDosTotais() {
        Dados d0 = exemplo();
        Dados tudo = Operacoes.marcarInvestido(d0, CH, 1500, true, AGORA);
        Dados soAcoes = Operacoes.definirInvestidos(tudo, CH, 1500, Set.of("acoes"), true, DEPOIS);

        assertTrue(soAcoes.meses.get(CH).parcial());
        assertEquals(67.9, soAcoes.meses.get(CH).investido(), 0);
        assertEquals(d0.valores.get("etfs"), soAcoes.valores.get("etfs"), 0.001);
        assertEquals(d0.valores.get("acoes") + 67.9, soAcoes.valores.get("acoes"), 0.001);

        Dados nada = Operacoes.desfazerInvestido(soAcoes, CH, DEPOIS);
        assertFalse(nada.meses.get(CH).algumInvestido());
        assertNull(nada.meses.get(CH).previsto());
        assertEquals(d0.valores, nada.valores);
    }

    @Test
    public void semSomarOsTotaisNaoMudamEOTipoTemDeEstarNoPlano() {
        Dados d0 = exemplo();
        Dados d1 = Operacoes.definirInvestidos(d0, "2026-09", 1400, Set.of("etfs"), false, AGORA);
        assertEquals(d0.valores, d1.valores);
        assertFalse(d1.meses.get("2026-09").somado());
        assertThrows(RegraException.class, () -> Operacoes.definirInvestidos(d0, CH, 1500, Set.of("ouro"), true, AGORA));
    }

    @Test
    public void mesEmParteContaNoResumoAnualEVaiNaCopiaDeSeguranca() {
        Dados d = Operacoes.definirInvestidos(exemplo(), CH, 1500, Set.of("etfs"), true, AGORA);
        Desempenho.Resumo r = Desempenho.calcular(d);
        assertEquals(307.1, r.investidoNosMeses(), 0);

        String json = DadosJson.paraJson(d);
        Dados volta = DadosJson.deJson(json);
        assertTrue(volta.meses.get(CH).parcial());
        assertEquals(d.meses.get(CH).previsto(), volta.meses.get(CH).previsto());
        assertEquals(json, DadosJson.paraJson(volta));
    }

    // ---------- Registos de rentabilidade ----------

    @Test
    public void registoGuardaOsTiposAlemDosQuatroMenosAReserva() {
        Map<String, Double> v = new LinkedHashMap<>();
        v.put("etfs", 1000.0);
        v.put("acoes", 500.0);
        v.put("renda_fixa", 300.0);
        v.put("reserva", 999.0);
        Dados d = Operacoes.gerarRegisto(exemplo(), "2026-12-31", "31dez", 9000.0, v, null, null, AGORA);
        Dados.Registo r = d.registos.get(d.registos.size() - 1);

        assertEquals(300.0, r.outros().get("renda_fixa"), 0);
        assertFalse(r.outros().containsKey("reserva"));
        assertEquals(1800.0, r.valorTotal(), 0);
        assertEquals(300.0, r.valor("renda_fixa"), 0);

        Dados volta = DadosJson.deJson(DadosJson.paraJson(d));
        assertEquals(r.outros(), volta.registos.get(volta.registos.size() - 1).outros());
    }

    @Test
    public void editarRegistoCorrigeAportesELevantamentos() {
        Dados d = Operacoes.editarRegisto(exemplo(), "2024-12-31", "2024-12-31", "31dez", null,
                null, 900.0, 50.0, AGORA);
        Dados.Registo r = d.registos.stream().filter(x -> x.data().equals("2024-12-31")).findFirst().orElseThrow();
        assertEquals(900.0, r.aportes(), 0);
        assertEquals(50.0, r.levantamentos(), 0);
        assertThrows(RegraException.class, () -> Operacoes.editarRegisto(exemplo(), "2024-12-31", "2024-12-31", "31dez",
                null, null, null, -1.0, AGORA));
    }

    // ---------- Meses ----------

    @Test
    public void nomesCurtosDosMeses() {
        assertEquals("Jan", Tempo.mesCurto(1, Locale.forLanguageTag("pt-PT")));
        assertEquals("Fev", Tempo.mesCurto(2, Locale.forLanguageTag("pt-PT")));
        assertEquals("Feb", Tempo.mesCurto(2, Locale.ENGLISH));
        assertEquals("Dez", Tempo.mesCurto(12, Locale.forLanguageTag("pt-PT")));
    }

    // ---------- Um mês investido não muda depois ----------

    @Test
    public void mudarMetasOuDefinicoesNaoMudaUmMesJaInvestido() {
        Dados d = Operacoes.marcarInvestido(exemplo(), CH, 1500, true, AGORA);
        Plano antes = PlanoService.calcular(d, d.protocolo(), CH, null);

        // Muda as metas da fase em uso, apaga um tipo investido e passa a ter dívida na zona laranja.
        Map<String, Double> metas = new LinkedHashMap<>(d.protocolo().matrizIdade.get("23-30"));
        metas.put("etfs", 0.20);
        metas.put("cripto", 0.35);
        Dados depois = pt.painelfinanceiro.app.domain.EditorProtocolo.guardarFase(d, "23-30", "23-30", metas, DEPOIS);
        depois = pt.painelfinanceiro.app.domain.EditorProtocolo.removerTipo(depois, "acoes", DEPOIS);
        depois = Operacoes.definirDefinicoes(depois, "23-30", "laranja", 585.0, 3000.0, DEPOIS);
        Plano p = PlanoService.calcular(depois, depois.protocolo(), CH, null);

        assertEquals(d.meses.get(CH), depois.meses.get(CH));
        assertEquals(antes.divisao(), p.divisao());
        assertEquals(375.0, p.investir(), 0);
        assertEquals(67.9, destino(p, "acoes").aporte(), 0);
        assertEquals("Ações Individuais", destino(p, "acoes").nome());

        // Um mês ainda por investir segue as definições novas: na zona laranja não se investe.
        assertEquals(0.0, PlanoService.calcular(depois, depois.protocolo(), "2026-11", 1500.0).investir(), 0);
    }
}
