package pt.painelfinanceiro.app.domain;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import pt.painelfinanceiro.app.R;

/*
 * Allocation.java ("alocação": os nomes em inglês vêm da versão web do projeto)
 *
 * PRIMEIRO PASSO DO PLANO: dividir a receita do mês em partes ("quotas"):
 *   necessidades (despesas) | desejos | fundo de emergência | investimento | amortização de dívida
 *
 * As percentagens dependem da SITUAÇÃO FINANCEIRA do utilizador:
 *  - a zona de dívida (sem dívida, verde, amarela, laranja, vermelha, emergência), calculada pela TAEG;
 *  - quantos meses de despesas o fundo de emergência já cobre.
 * Exemplo: sem dívidas e com fundo de 6+ meses, 35% vai para investir; com dívida "vermelha",
 * 0% vai para investir e 35% para amortizar. Necessidades (50%) e desejos (15%) são sempre fixos.
 *
 * O segundo passo (quanto investir em cada tipo de ativo) é feito pela classe Contribution.
 */
public final class Allocation {
    /** Classe só de métodos estáticos: não se cria. */
    private Allocation() {
    }//Allocation

    /** As percentagens da receita que vão para cada destino (somam 100%). */
    public record Quotas(double despesas, double desejos, double fundo, double investimento, double amortizacao) {
    }//Quotas

    /** Uma parte da receita: a percentagem e o valor em euros. */
    public record Quota(double pct, double valor) {
    }//Quota

    /** A divisão pronta a mostrar: a zona de dívida, os meses de fundo, a fase de idade, as quotas e os avisos. */
    public record Resultado(String zona, double fundoMeses, String fase, Map<String, Quota> quotas, List<Aviso> avisos) {
    }//Resultado

    /**
     * As percentagens da receita conforme a zona de dívida e os meses de despesas que o fundo de emergência cobre.
     * Necessidades (50%) e desejos (15%) são fixos; o resto reparte-se entre fundo, investimento e amortização.
     */
    public static Quotas regras(String zona, double fundoMeses) {
        // a ordem dos "if" é a ordem de prioridade: dívida de emergência > fundo de emergência > resto
        if ("emergencia".equals(zona)) {
            return new Quotas(0.5, 0.15, 0.14, 0, 0.21); // domina sobre o fundo
        }
        if (fundoMeses < 3) {
            return new Quotas(0.5, 0.15, 0.35, 0, 0); // menos de 3 meses de fundo: o fundo primeiro
        }
        switch (zona) {
            case "nenhuma":
                return fundoMeses < 6 ? new Quotas(0.5, 0.15, 0.10, 0.25, 0) : new Quotas(0.5, 0.15, 0, 0.35, 0);
            case "verde":
                return new Quotas(0.5, 0.15, 0.10, 0.25, 0);
            case "amarela":
                return new Quotas(0.5, 0.15, 0.10, 0.175, 0.075);
            case "laranja":
                return new Quotas(0.5, 0.15, 0.10, 0, 0.25);
            case "vermelha":
                return fundoMeses >= 6 ? new Quotas(0.5, 0.15, 0, 0, 0.35) : new Quotas(0.5, 0.15, 0.10, 0, 0.25);
            default:
                throw new RegraException(R.string.erro_zona_desconhecida, zona);
        }
    }//regras

    /** Zona da dívida a partir da TAEG (taxa anual da dívida, em %): quanto mais cara, mais urgente pagá-la. */
    public static String zonaPorTaeg(Double taeg) {
        if (taeg == null || taeg <= 0) return "nenhuma";
        if (taeg < 3.5) return "verde";
        if (taeg < 6.0) return "amarela";
        if (taeg < 9.0) return "laranja";
        if (taeg < 15.0) return "vermelha";
        return "emergencia";
    }//zonaPorTaeg

    /**
     * Divide a receita do mês pelas quotas e avisa se as metas da fase de idade não somarem 100%.
     * @throws RegraException se a fase de idade não existir
     */
    public static Resultado calcular(double receita, String zona, double fundoMeses, String fase, Protocolo protocolo) {
        Map<String, Double> matriz = protocolo.matrizIdade.get(fase);
        if (matriz == null) {
            throw new RegraException(R.string.erro_fase_desconhecida, fase);
        }
        Quotas q = regras(zona, fundoMeses);
        Map<String, Quota> quotas = new LinkedHashMap<>();
        quotas.put("despesas", quota(receita, q.despesas()));
        quotas.put("desejos", quota(receita, q.desejos()));
        quotas.put("fundo", quota(receita, q.fundo()));
        quotas.put("investimento", quota(receita, q.investimento()));
        quotas.put("amortizacao", quota(receita, q.amortizacao()));

        List<Aviso> avisos = new ArrayList<>();
        double soma = 0;
        for (double v : matriz.values()) soma += v;
        if (Math.abs(soma - 1.0) > 1e-9) {
            avisos.add(new Aviso(R.string.aviso_matriz_soma, false, fase, percentagem(soma * 100)));
        }
        return new Resultado(zona, Math.round(fundoMeses * 10.0) / 10.0, fase, quotas, avisos);
    }//calcular

    /** 95.0 → "95"; 94.5 → "94,5" (conforme o idioma do aparelho). */
    private static String percentagem(double valor) {
        java.text.NumberFormat f = java.text.NumberFormat.getNumberInstance();
        f.setMaximumFractionDigits(1);
        return f.format(valor);
    }//percentagem

    /** Calcula o valor em euros de uma percentagem da receita, arredondado a cêntimos. */
    private static Quota quota(double receita, double pct) {
        return new Quota(pct, Money.arredondar(receita * pct));
    }//quota
}//Allocation
