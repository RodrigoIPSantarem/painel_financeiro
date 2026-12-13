package pt.painelfinanceiro.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.google.gson.JsonObject;

import org.junit.Test;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

import pt.painelfinanceiro.app.domain.Aviso;
import pt.painelfinanceiro.app.domain.Dados;
import pt.painelfinanceiro.app.domain.DadosJson;
import pt.painelfinanceiro.app.domain.EditorProtocolo;
import pt.painelfinanceiro.app.domain.Operacoes;
import pt.painelfinanceiro.app.domain.Plano;
import pt.painelfinanceiro.app.domain.PlanoService;
import pt.painelfinanceiro.app.domain.Protocolo;
import pt.painelfinanceiro.app.domain.RegraException;

/**
 * Testes do editor do protocolo (Java puro): tipos de ativo (criar, mudar o nome e a meta, esconder, apagar),
 * fases de idade (criar, mudar o nome, apagar), divisão dos ETFs e repor os valores de exemplo.
 */
public class EditorProtocoloTest {
    private static final String CH = "2026-10";
    private static final String AGORA = "2026-10-25T12:00:00.000Z";

    private static Dados exemplo() {
        return Operacoes.exemploFicticio(LocalDate.of(2026, 10, 25), AGORA);
    }

    private static Plano plano(Dados d) {
        return PlanoService.calcular(d, d.protocolo(), CH, 1500.0);
    }

    // ---------- Tipos de ativo ----------

    @Test
    public void criarTipoNovoComMetaEntraNoPlanoENosValores() {
        Dados d = EditorProtocolo.guardarTipo(exemplo(), null, "Ouro físico", 0.10, true, AGORA);
        Protocolo p = d.protocolo();

        assertEquals("Ouro físico", p.pilares.get("ouro_fisico"));
        assertEquals(0.10, p.matrizIdade.get("23-30").get("ouro_fisico"), 0);
        assertEquals(0.0, p.matrizIdade.get("50+").get("ouro_fisico"), 0); // nas outras fases começa a 0
        assertTrue(p.visiveis().contains("ouro_fisico"));

        // Passa a aceitar-se em "Os meus valores" e recebe parte do aporte, por estar abaixo da meta.
        d = Operacoes.definirValores(d, Map.of("ouro_fisico", 0.0), AGORA);
        Plano plano = plano(d);
        assertTrue(plano.destinos().stream().anyMatch(x -> x.id().equals("ouro_fisico") && x.aporte() > 0));
        assertEquals(375.0, plano.destinos().stream().mapToDouble(Plano.DestinoPlano::aporte).sum(), 0.001);
        // A fase passou a somar 110%: o plano avisa.
        assertTrue(plano.avisos().stream().map(Aviso::recurso).anyMatch(r -> r == R.string.aviso_matriz_soma));
    }

    @Test
    public void mudarONomeEAMetaDeUmTipoDeFabrica() {
        Dados d = EditorProtocolo.guardarTipo(exemplo(), "terras", "REITs europeus", 0.12, true, AGORA);
        assertEquals("REITs europeus", d.protocolo().pilares.get("terras"));
        assertEquals(0.12, d.protocolo().matrizIdade.get("23-30").get("terras"), 0);
        assertEquals(0.15, d.protocolo().matrizIdade.get("30-40").get("terras"), 0); // as outras fases não mudam
    }

    @Test
    public void nomeVazioRepetidoOuMetaForaDosLimitesSaoRecusados() {
        Dados d = exemplo();
        assertEquals(R.string.erro_nome_vazio,
                assertThrows(RegraException.class, () -> EditorProtocolo.guardarTipo(d, null, "  ", 0.1, true, AGORA)).recurso());
        assertEquals(R.string.erro_nome_repetido,
                assertThrows(RegraException.class, () -> EditorProtocolo.guardarTipo(d, null, "cripto", 0.1, true, AGORA)).recurso());
        assertEquals(R.string.erro_meta_invalida,
                assertThrows(RegraException.class, () -> EditorProtocolo.guardarTipo(d, null, "Ouro", 1.5, true, AGORA)).recurso());
    }

    @Test
    public void esconderUmTipoTiraODoPlanoEReparteOAportepelosOutros() {
        Dados d = EditorProtocolo.definirVisivel(exemplo(), "etfs", false, AGORA);
        Plano plano = plano(d);

        assertTrue(d.protocolo().ocultos.contains("etfs"));
        assertFalse(d.protocolo().visiveis().contains("etfs"));
        assertTrue(plano.destinos().stream().noneMatch(x -> x.id().equals("etfs")));
        assertEquals(375.0, plano.destinos().stream().mapToDouble(Plano.DestinoPlano::aporte).sum(), 0.001);
        assertEquals(1440.0, d.valores.get("etfs"), 0); // o valor guardado mantém-se

        Dados deNovo = EditorProtocolo.definirVisivel(d, "etfs", true, AGORA);
        assertEquals(307.1, plano(deNovo).destinos().stream().filter(x -> x.id().equals("etfs")).findFirst().orElseThrow().aporte(), 0);
    }

    @Test
    public void soSeApagamOsTiposCriadosEOValorVaiCom() {
        Dados d = EditorProtocolo.guardarTipo(exemplo(), null, "Ouro", 0.0, true, AGORA);
        d = Operacoes.definirValores(d, Map.of("ouro", 200.0), AGORA);
        Dados sem = EditorProtocolo.removerTipo(d, "ouro", AGORA);

        assertFalse(sem.protocolo().pilares.containsKey("ouro"));
        assertFalse(sem.valores.containsKey("ouro"));
        assertTrue(sem.protocolo().matrizIdade.values().stream().noneMatch(f -> f.containsKey("ouro")));
    }

    @Test
    public void tambemSeApagamOsTiposDeFabricaEVoltamPeloNome() {
        Dados semCripto = EditorProtocolo.removerTipo(exemplo(), "cripto", AGORA);
        assertFalse(semCripto.protocolo().pilares.containsKey("cripto"));
        assertFalse(semCripto.valores.containsKey("cripto"));
        assertTrue(semCripto.protocoloValores.getAsJsonObject("pilares").get("cripto").isJsonNull());
        assertTrue(plano(semCripto).destinos().stream().noneMatch(x -> x.id().equals("cripto")));

        // Criar um tipo com o nome de fábrica traz de volta o mesmo identificador.
        Dados deVolta = EditorProtocolo.guardarTipo(semCripto, null, "cripto", 0.05, true, AGORA);
        assertTrue(deVolta.protocolo().pilares.containsKey("cripto"));

        // Tem de ficar pelo menos um tipo.
        Dados d = exemplo();
        for (String id : java.util.List.of("etfs", "acoes", "cripto", "terras", "reserva")) d = EditorProtocolo.removerTipo(d, id, AGORA);
        Dados soUm = d;
        assertEquals(R.string.erro_sem_tipos,
                assertThrows(RegraException.class, () -> EditorProtocolo.removerTipo(soUm, "renda_fixa", AGORA)).recurso());
    }

    // ---------- Fases de idade ----------

    @Test
    public void criarMudarONomeEApagarFases() {
        Map<String, Double> metas = new LinkedHashMap<>();
        metas.put("etfs", 0.25);
        metas.put("reserva", 0.15);
        metas.put("renda_fixa", 0.60);
        Dados d = EditorProtocolo.guardarFase(exemplo(), null, "60+", metas, AGORA);
        assertEquals(0.60, d.protocolo().matrizIdade.get("60+").get("renda_fixa"), 0);
        assertEquals(1.0, d.protocolo().soma("60+"), 1e-9);

        // Mudar o nome da fase em uso: as definições acompanham.
        Dados renomeada = EditorProtocolo.guardarFase(d, "23-30", "Até 30", d.protocolo().matrizIdade.get("23-30"), AGORA);
        assertEquals("Até 30", renomeada.definicoes.faseIdade());
        assertFalse(renomeada.protocolo().matrizIdade.containsKey("23-30"));
        assertEquals(0.5, plano(renomeada).destinos().get(0).meta(), 0.001);

        // Apagar: uma fase de exemplo desaparece mesmo (fica marcada como apagada); a fase em uso não se apaga.
        Dados semFase = EditorProtocolo.removerFase(d, "50+", AGORA);
        assertFalse(semFase.protocolo().matrizIdade.containsKey("50+"));
        assertTrue(semFase.protocoloValores.getAsJsonObject("matriz_idade").get("50+").isJsonNull());
        assertEquals(R.string.erro_fase_em_uso,
                assertThrows(RegraException.class, () -> EditorProtocolo.removerFase(d, "23-30", AGORA)).recurso());
        assertEquals(R.string.erro_nome_repetido,
                assertThrows(RegraException.class, () -> EditorProtocolo.guardarFase(d, null, "30-40", metas, AGORA)).recurso());
    }

    // ---------- Divisão dos ETFs ----------

    @Test
    public void divisaoDosEtfsTemDeSomar100() {
        Map<String, Double> tres = new LinkedHashMap<>();
        tres.put("VWCE", 0.7);
        tres.put("EIMI", 0.2);
        tres.put("ZPRV", 0.1);
        Dados d = EditorProtocolo.guardarPie(exemplo(), tres, AGORA);
        assertEquals(3, d.protocolo().pieCore.size());
        assertEquals(3, plano(d).destinos().get(0).pieCore().size());

        Map<String, Double> errada = Map.of("A", 0.5, "B", 0.3);
        assertEquals(R.string.erro_pesos_pie,
                assertThrows(RegraException.class, () -> EditorProtocolo.guardarPie(exemplo(), errada, AGORA)).recurso());

        // Sem fundos, o aporte dos ETFs não se divide.
        Dados semFundos = EditorProtocolo.guardarPie(exemplo(), Map.of(), AGORA);
        assertNull(plano(semFundos).destinos().get(0).pieCore());
    }

    // ---------- Guardar, ler e repor ----------

    @Test
    public void protocoloEditadoSobreviveACopiaDeSegurancaEReporVoltaAoExemplo() {
        Dados d = EditorProtocolo.guardarTipo(exemplo(), null, "Ouro", 0.05, true, AGORA);
        d = Operacoes.definirValores(d, Map.of("ouro", 100.0), AGORA);
        d = EditorProtocolo.definirVisivel(d, "cripto", false, AGORA);
        d = EditorProtocolo.guardarFase(d, "23-30", "Jovem", d.protocolo().matrizIdade.get("23-30"), AGORA);

        Dados volta = DadosJson.deJson(DadosJson.paraJson(d));
        assertEquals(d.protocolo().pilares, volta.protocolo().pilares);
        assertEquals(d.protocolo().ocultos, volta.protocolo().ocultos);
        assertEquals(d.protocolo().matrizIdade, volta.protocolo().matrizIdade);

        Dados reposto = EditorProtocolo.repor(d, AGORA);
        assertEquals(Protocolo.padrao().pilares, reposto.protocolo().pilares);
        assertEquals("23-30", reposto.definicoes.faseIdade()); // a fase "Jovem" deixou de existir
        assertFalse(reposto.valores.containsKey("ouro"));
        assertEquals(0, reposto.protocoloValores.size());
    }

    @Test
    public void fundirOsParametrosEscritosDevolveOMesmoProtocolo() {
        Dados d = EditorProtocolo.guardarTipo(exemplo(), null, "Ouro", 0.05, false, AGORA);
        Protocolo p = d.protocolo();
        JsonObject escrito = p.comoParametros(new JsonObject());
        Protocolo lido = Protocolo.padrao().fundir(escrito);
        assertEquals(p.pilares, lido.pilares);
        assertEquals(p.ocultos, lido.ocultos);
        assertEquals(p.matrizIdade, lido.matrizIdade);
        assertEquals(p.pieCore, lido.pieCore);
    }
}
