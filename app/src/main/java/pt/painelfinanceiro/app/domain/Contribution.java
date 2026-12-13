package pt.painelfinanceiro.app.domain;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/*
 * Contribution.java ("aporte": os nomes em inglês vêm da versão web do projeto)
 *
 * SEGUNDO PASSO DO PLANO: repartir o dinheiro a investir pelos tipos de ativo, para aproximar o
 * portefólio das METAS da fase de idade, SEM NUNCA VENDER (rebalancear só com dinheiro novo).
 *
 * Algoritmo:
 *  1) quanto cada tipo deveria valer depois do aporte: meta × (total atual + aporte);
 *  2) "falta" = esse valor − o que já tem (se já tem a mais, falta 0: não recebe nada);
 *  3) se o aporte chega para tapar todas as faltas, tapa-as e o resto reparte-se pelas metas;
 *     se não chega, reparte-se proporcionalmente ao que falta a cada um.
 *
 * Exemplo: metas ETFs 50% / Ações 50%, tem 900 € em ETFs e 100 € em ações, aporte de 200 €.
 *   Depois do aporte o total é 1200 €; cada um devia ter 600 €. Faltam 0 € aos ETFs e 500 € às ações.
 *   O aporte (200 €) não chega para tudo: vai todo para as ações.
 *
 * No fim arredonda a cêntimos garantindo que a soma dá EXATAMENTE o aporte (método dos maiores restos).
 */
public final class Contribution {
    /** Classe só de métodos estáticos: não se cria. */
    private Contribution() {
    }//Contribution

    /**
     * Quanto investir num tipo de ativo: a meta, o valor atual, o peso real, o aporte sugerido
     * e se está "abaixo", "perto" ou "acima" da meta.
     */
    public record Destino(String id, double meta, double atual, double real, double aporte, String estado) {
    }//Destino

    /**
     * Reparte o aporte pelos tipos de ativo (ver a descrição da classe).
     * @param atual valor atual de cada tipo de ativo
     * @param aporte dinheiro novo a investir
     * @param metas peso-alvo de cada tipo de ativo (os que têm meta 0 são ignorados)
     */
    public static List<Destino> distribuir(Map<String, Double> atual, double aporte, Map<String, Double> metas) {
        Map<String, Double> ativas = new LinkedHashMap<>();
        double somaMetas = 0;
        for (Map.Entry<String, Double> e : metas.entrySet()) {
            if (e.getValue() > 0) {
                ativas.put(e.getKey(), e.getValue());
                somaMetas += e.getValue();
            }
        }
        if (somaMetas <= 0) {
            return new ArrayList<>();
        }
        Map<String, Double> pesos = new LinkedHashMap<>();
        for (Map.Entry<String, Double> e : ativas.entrySet()) {
            pesos.put(e.getKey(), e.getValue() / somaMetas);
        }

        double totalAntes = 0;
        for (String id : pesos.keySet()) {
            totalAntes += valor(atual, id);
        }
        double totalDepois = totalAntes + aporte;

        Map<String, Double> falta = new LinkedHashMap<>();
        double somaFalta = 0;
        for (Map.Entry<String, Double> e : pesos.entrySet()) {
            double f = Math.max(0, e.getValue() * totalDepois - valor(atual, e.getKey()));
            falta.put(e.getKey(), f);
            somaFalta += f;
        }

        Map<String, Double> bruto = new LinkedHashMap<>();
        for (Map.Entry<String, Double> e : pesos.entrySet()) {
            String id = e.getKey();
            double b;
            if (aporte <= 0) {
                b = 0;
            } else if (somaFalta <= aporte + 1e-9) {
                b = falta.get(id) + (aporte - somaFalta) * e.getValue();
            } else {
                b = aporte * falta.get(id) / somaFalta;
            }
            bruto.put(id, b);
        }
        Map<String, Double> arredondado = arredondarSomaExata(bruto, aporte);

        List<Destino> saida = new ArrayList<>();
        for (Map.Entry<String, Double> e : pesos.entrySet()) {
            String id = e.getKey();
            double v = valor(atual, id);
            double real = totalAntes > 0 ? v / totalAntes : 0;
            double diff = real - e.getValue();
            // "perto" = a menos de 3 pontos percentuais da meta
            String estado = totalAntes <= 0 ? "abaixo" : diff < -0.03 ? "abaixo" : diff > 0.03 ? "acima" : "perto";
            saida.add(new Destino(id, arred6(e.getValue()), Math.round(v * 100.0) / 100.0, arred6(real), arredondado.get(id), estado));
        }
        return saida;
    }//distribuir

    /** O valor de um tipo de ativo; zero se não existir ou for negativo. */
    private static double valor(Map<String, Double> m, String id) {
        Double v = m.get(id);
        return v == null ? 0 : Math.max(0, v);
    }//valor

    /** Arredonda a 6 casas decimais (usado nos pesos). */
    private static double arred6(double v) {
        return Math.round(v * 1e6) / 1e6;
    }//arred6

    /**
     * Arredonda a cêntimos garantindo que a soma é exatamente o aporte.
     * Método dos maiores restos: arredonda tudo para baixo, e os cêntimos que faltam vão, um a um,
     * para quem perdeu mais no arredondamento. (Arredondar cada um normalmente podia dar 199,99 € ou 200,01 €.)
     */
    private static Map<String, Double> arredondarSomaExata(Map<String, Double> valores, double total) {
        long alvo = Math.round(total * 100);
        Map<String, Long> cent = new LinkedHashMap<>();
        List<Map.Entry<String, Double>> restos = new ArrayList<>();
        long soma = 0;
        for (Map.Entry<String, Double> e : valores.entrySet()) {
            long c = (long) Math.floor(e.getValue() * 100 + 1e-9);
            cent.put(e.getKey(), c);
            soma += c;
            restos.add(Map.entry(e.getKey(), e.getValue() * 100 - c));
        }
        restos.sort((a, b) -> Double.compare(b.getValue(), a.getValue()));
        long faltam = alvo - soma;
        for (Map.Entry<String, Double> r : restos) {
            if (faltam <= 0) break;
            cent.merge(r.getKey(), 1L, Long::sum);
            faltam--;
        }
        Map<String, Double> saida = new LinkedHashMap<>();
        for (Map.Entry<String, Long> e : cent.entrySet()) {
            saida.put(e.getKey(), e.getValue() / 100.0);
        }
        return saida;
    }//arredondarSomaExata
}//Contribution
