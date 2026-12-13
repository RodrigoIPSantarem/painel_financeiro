package pt.painelfinanceiro.app.domain;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/*
 * Lembrete.java
 * 2026-12-08
 *
 * As REGRAS do lembrete mensal, em Java puro (sem nada do Android), para se poderem testar na máquina
 * com JUnit, como o resto do pacote domain.
 *
 * Responde a duas perguntas:
 *  1) quando deve tocar o próximo lembrete? -> proximoDisparo(agora, dia)
 *  2) o que dizer ao utilizador sobre o mês? -> situacao(dados, chaveDoMes)
 *
 * Quem mostra a notificação e agenda o alarme é a parte Android (pacote lembrete).
 */
public final class Lembrete {
    // o lembrete toca sempre às 10:00 (hora local do telemóvel)
    public final static int HORA = 10;

    // dias do mês que se podem escolher: 1 a 28, porque fevereiro só tem 28 dias (29 nos bissextos)
    // assim o dia escolhido existe sempre, em qualquer mês
    public final static int DIA_MINIMO = 1;
    public final static int DIA_MAXIMO = 28;
    public final static int DIA_POR_OMISSAO = 1;

    /** Em que ponto está o mês, do ponto de vista do lembrete. */
    public enum Situacao {
        SEM_RECEITA,   // ainda não escreveu a receita do mês
        POR_INVESTIR,  // tem receita, mas ainda não carregou em "Já investi"
        PARCIAL,       // marcou só alguns tipos de ativo
        INVESTIDO      // está tudo marcado: não é preciso lembrar nada
    }//Situacao

    /** Classe só de métodos estáticos: não se cria (construtor privado). */
    private Lembrete() {
    }//Lembrete

    /** Garante que o dia fica entre 1 e 28 (por exemplo, se vier um valor estranho das preferências). */
    public static int diaValido(int pDia) {
        return Math.max(DIA_MINIMO, Math.min(DIA_MAXIMO, pDia));
    }//diaValido

    /**
     * O próximo momento em que o lembrete deve tocar: o dia pDia, às 10:00, deste mês;
     * se esse momento já passou, o mesmo dia do mês seguinte.
     * Exemplo: a 8 de dezembro às 9:00, com dia 8 -> hoje às 10:00; às 11:00 -> 8 de janeiro às 10:00.
     */
    public static LocalDateTime proximoDisparo(LocalDateTime pAgora, int pDia) {
        int dia = diaValido(pDia);
        LocalDate esteMes = pAgora.toLocalDate().withDayOfMonth(dia);
        LocalDateTime candidato = LocalDateTime.of(esteMes, LocalTime.of(HORA, 0));

        boolean bJaPassou = !candidato.isAfter(pAgora);
        if (bJaPassou) candidato = candidato.plusMonths(1);
        return candidato;
    }//proximoDisparo

    /** Em que ponto está o mês pChave ("2026-12"), lido dos dados guardados. */
    public static Situacao situacao(Dados pDados, String pChave) {
        Dados.Mes mes = pDados.meses.get(pChave);

        boolean bSemReceita = mes == null || mes.receita() <= 0;
        if (bSemReceita) return Situacao.SEM_RECEITA;

        if (mes.jaInvestido()) return Situacao.INVESTIDO;
        if (mes.parcial()) return Situacao.PARCIAL;
        return Situacao.POR_INVESTIR;
    }//situacao

    /** Só vale a pena notificar se ainda houver alguma coisa por fazer no mês. */
    public static boolean precisaDeLembrete(Situacao pSituacao) {
        return pSituacao != Situacao.INVESTIDO;
    }//precisaDeLembrete
}//Lembrete
