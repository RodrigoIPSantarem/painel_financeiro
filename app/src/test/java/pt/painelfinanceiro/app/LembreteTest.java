package pt.painelfinanceiro.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.time.LocalDateTime;

import pt.painelfinanceiro.app.domain.Dados;
import pt.painelfinanceiro.app.domain.Lembrete;
import pt.painelfinanceiro.app.domain.Operacoes;

/*
 * LembreteTest.java
 * 2026-12-08
 *
 * Testes das REGRAS do lembrete mensal (classe domain.Lembrete), em JUnit simples, sem Android:
 * quando toca o próximo lembrete e o que dizer sobre o mês.
 */
public class LembreteTest {
    private static final String AGORA = "2026-12-08T09:00:00.000Z";

    /** Se o dia escolhido ainda não chegou (ou é hoje antes das 10:00), toca este mês. */
    @Test
    public void proximoDisparoEsteMes() {
        LocalDateTime agora = LocalDateTime.of(2026, 12, 8, 9, 0);
        assertEquals(LocalDateTime.of(2026, 12, 8, 10, 0), Lembrete.proximoDisparo(agora, 8));
        assertEquals(LocalDateTime.of(2026, 12, 20, 10, 0), Lembrete.proximoDisparo(agora, 20));
    }

    /** Se o momento já passou, toca no mesmo dia do mês seguinte (passando de ano em dezembro). */
    @Test
    public void proximoDisparoNoMesSeguinte() {
        LocalDateTime agora = LocalDateTime.of(2026, 12, 8, 11, 0);
        assertEquals(LocalDateTime.of(2027, 1, 8, 10, 0), Lembrete.proximoDisparo(agora, 8));
        assertEquals(LocalDateTime.of(2027, 1, 1, 10, 0), Lembrete.proximoDisparo(agora, 1));
    }

    /** O dia fica sempre entre 1 e 28, para existir em todos os meses (incluindo fevereiro). */
    @Test
    public void diaForaDosLimitesEAjustado() {
        assertEquals(28, Lembrete.diaValido(31));
        assertEquals(1, Lembrete.diaValido(0));
        LocalDateTime janeiro = LocalDateTime.of(2027, 1, 30, 12, 0);
        assertEquals(LocalDateTime.of(2027, 2, 28, 10, 0), Lembrete.proximoDisparo(janeiro, 31));
    }

    /** A situação do mês decide o texto da notificação e se ela aparece. */
    @Test
    public void situacaoDoMes() {
        Dados d = Dados.vazios(AGORA);
        assertEquals(Lembrete.Situacao.SEM_RECEITA, Lembrete.situacao(d, "2026-12"));

        d = Operacoes.guardarReceita(d, "2026-12", 1500, AGORA);
        assertEquals(Lembrete.Situacao.POR_INVESTIR, Lembrete.situacao(d, "2026-12"));
        assertTrue(Lembrete.precisaDeLembrete(Lembrete.situacao(d, "2026-12")));

        d = Operacoes.marcarInvestido(d, "2026-12", 1500, false, AGORA);
        assertEquals(Lembrete.Situacao.INVESTIDO, Lembrete.situacao(d, "2026-12"));
        assertFalse(Lembrete.precisaDeLembrete(Lembrete.situacao(d, "2026-12")));
    }
}
