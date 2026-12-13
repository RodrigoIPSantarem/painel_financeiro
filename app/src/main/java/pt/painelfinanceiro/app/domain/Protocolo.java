package pt.painelfinanceiro.app.domain;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/*
 * Protocolo.java
 *
 * O PROTOCOLO DE INVESTIMENTO: as regras de "onde pôr o dinheiro".
 *  - pilares    : os tipos de ativo (id -> nome): ETFs, ações, cripto, terras/REITs, reserva, renda fixa...
 *  - matrizIdade: para cada fase de idade, a META de cada tipo (23-30 anos: 50% ETFs, 15% ações, ...);
 *  - pieCore    : como os ETFs se dividem pelos fundos (60% no ETF-A, 40% no ETF-B);
 *  - ocultos    : tipos que o utilizador escondeu;
 *  - zonasDivida: as zonas de dívida possíveis.
 *
 * Os valores de fábrica (padrao()) são EXEMPLOS genéricos. Os pessoais do utilizador
 * (importados de um ficheiro ou alterados no ecrã "Tipos de ativo e definições") ficam só no telemóvel.
 *
 * COMO SE GUARDAM OS PESSOAIS: não se guarda o protocolo inteiro, guarda-se só o que é DIFERENTE do
 * de fábrica, num JSON parcial que se "funde" por cima (fundir). É a ideia do "JSON Merge Patch":
 * uma chave com valor null APAGA essa entrada (por exemplo, uma fase que o utilizador retirou).
 * Vantagem: se uma versão nova da app trouxer novos exemplos, os pessoais continuam a valer por cima.
 */
public final class Protocolo {
    /** Chaves do JSON de parâmetros pessoais. */
    static final String CHAVE_PILARES = "pilares";
    static final String CHAVE_OCULTOS = "ocultos";
    static final String CHAVE_MATRIZ = "matriz_idade";
    static final String CHAVE_PIE = "pie_core";

    /** O tipo de ativo que é dinheiro parado: fica de fora da rentabilidade. */
    public static final String RESERVA = "reserva";

    public final Map<String, String> zonasDivida = new LinkedHashMap<>();
    /** Tipos de ativo: identificador → nome. Inclui os de exemplo e os criados pelo utilizador. */
    public final Map<String, String> pilares = new LinkedHashMap<>();
    /** Tipos de ativo que o utilizador escondeu: não aparecem nos formulários nem no plano do mês. */
    public final Set<String> ocultos = new LinkedHashSet<>();
    /** fase de idade → (tipo de ativo → meta). Cada fase deve somar 100%. */
    public final Map<String, Map<String, Double>> matrizIdade = new LinkedHashMap<>();
    /** Como o valor de ETFs se divide pelos fundos da carteira (pesos somam 1). */
    public final Map<String, Double> pieCore = new LinkedHashMap<>();

    /** Só se cria por {@link #padrao()} ou {@link #fundir(JsonObject)}. */
    private Protocolo() {
    }//Protocolo

    /** Os parâmetros de exemplo: zonas de dívida, tipos de ativo, metas por fase de idade e divisão dos ETFs. */
    public static Protocolo padrao() {
        Protocolo p = new Protocolo();
        p.zonasDivida.put("nenhuma", "Sem dívida");
        p.zonasDivida.put("verde", "Verde");
        p.zonasDivida.put("amarela", "Amarela");
        p.zonasDivida.put("laranja", "Laranja");
        p.zonasDivida.put("vermelha", "Vermelha");
        p.zonasDivida.put("emergencia", "Emergência");

        p.pilares.put("etfs", "ETFs Core");
        p.pilares.put("acoes", "Ações Individuais");
        p.pilares.put("cripto", "Cripto");
        p.pilares.put("terras", "Terras/REITs");
        p.pilares.put(RESERVA, "Reserva/Caixa");
        p.pilares.put("renda_fixa", "Renda Fixa");

        p.matrizIdade.put("23-30", fase(0.50, 0.15, 0.05, 0.15, 0.15, 0.00));
        p.matrizIdade.put("30-40", fase(0.45, 0.15, 0.05, 0.15, 0.10, 0.10));
        p.matrizIdade.put("40-50", fase(0.40, 0.10, 0.05, 0.15, 0.10, 0.20));
        p.matrizIdade.put("50+", fase(0.30, 0.10, 0.00, 0.15, 0.10, 0.35));

        p.pieCore.put("ETF-A", 0.60);
        p.pieCore.put("ETF-B", 0.40);
        return p;
    }//padrao

    /** O nome de fábrica de um tipo de ativo, ou null se o tipo foi criado pelo utilizador. */
    public static String nomePadrao(String id) {
        return padrao().pilares.get(id);
    }//nomePadrao

    /** Verdadeiro se o tipo de ativo vem de fábrica (pode esconder-se ou apagar-se; volta com "Repor valores de exemplo"). */
    public static boolean predefinido(String id) {
        return nomePadrao(id) != null;
    }//predefinido

    /** Cria as metas de uma fase de idade, pela ordem dos tipos de ativo. */
    private static Map<String, Double> fase(double etfs, double acoes, double cripto, double terras, double reserva, double rendaFixa) {
        Map<String, Double> m = new LinkedHashMap<>();
        m.put("etfs", etfs);
        m.put("acoes", acoes);
        m.put("cripto", cripto);
        m.put("terras", terras);
        m.put(RESERVA, reserva);
        m.put("renda_fixa", rendaFixa);
        return m;
    }//fase

    /** Os tipos de ativo visíveis, pela ordem em que foram criados. */
    public List<String> visiveis() {
        List<String> r = new ArrayList<>();
        for (String id : pilares.keySet()) if (!ocultos.contains(id)) r.add(id);
        return r;
    }//visiveis

    /** As metas de uma fase sem os tipos escondidos (o plano reparte só por estes). Vazio se a fase não existir. */
    public Map<String, Double> metasVisiveis(String fase) {
        Map<String, Double> r = new LinkedHashMap<>();
        Map<String, Double> m = matrizIdade.get(fase);
        if (m == null) return r;
        for (Map.Entry<String, Double> e : m.entrySet()) {
            if (!ocultos.contains(e.getKey())) r.put(e.getKey(), e.getValue());
        }
        return r;
    }//metasVisiveis

    /** A soma das metas de uma fase (1.0 = 100%). */
    public double soma(String fase) {
        double s = 0;
        Map<String, Double> m = matrizIdade.get(fase);
        if (m != null) for (double v : m.values()) s += v;
        return s;
    }//soma

    /**
     * Funde os parâmetros pessoais por cima destes. Os tipos de ativo e a matriz fundem-se por chave
     * (um valor {@code null} apaga), os ocultos e o pie_core são substituídos inteiros (os pesos têm de somar 1).
     */
    public Protocolo fundir(JsonObject local) {
        Protocolo r = padrao();
        r.pilares.clear();
        r.pilares.putAll(pilares);
        r.ocultos.addAll(ocultos);
        r.matrizIdade.clear();
        for (Map.Entry<String, Map<String, Double>> e : matrizIdade.entrySet()) {
            r.matrizIdade.put(e.getKey(), new LinkedHashMap<>(e.getValue()));
        }
        r.pieCore.clear();
        r.pieCore.putAll(pieCore);

        if (local == null) {
            return r;
        }
        if (local.has(CHAVE_PILARES) && local.get(CHAVE_PILARES).isJsonObject()) {
            for (Map.Entry<String, JsonElement> e : local.getAsJsonObject(CHAVE_PILARES).entrySet()) {
                if (e.getValue().isJsonNull()) {
                    r.pilares.remove(e.getKey());
                    for (Map<String, Double> fase : r.matrizIdade.values()) fase.remove(e.getKey());
                } else {
                    r.pilares.put(e.getKey(), e.getValue().getAsString());
                }
            }
        }
        if (local.has(CHAVE_OCULTOS) && local.get(CHAVE_OCULTOS).isJsonArray()) {
            r.ocultos.clear();
            for (JsonElement el : local.getAsJsonArray(CHAVE_OCULTOS)) {
                if (el.isJsonPrimitive()) r.ocultos.add(el.getAsString());
            }
        }
        if (local.has(CHAVE_MATRIZ) && local.get(CHAVE_MATRIZ).isJsonObject()) {
            for (Map.Entry<String, JsonElement> fase : local.getAsJsonObject(CHAVE_MATRIZ).entrySet()) {
                if (fase.getValue().isJsonNull()) {
                    r.matrizIdade.remove(fase.getKey());
                    continue;
                }
                if (!fase.getValue().isJsonObject()) {
                    continue;
                }
                Map<String, Double> destino = r.matrizIdade.computeIfAbsent(fase.getKey(), k -> new LinkedHashMap<>());
                for (Map.Entry<String, JsonElement> v : fase.getValue().getAsJsonObject().entrySet()) {
                    if (v.getValue().isJsonNull()) destino.remove(v.getKey());
                    else destino.put(v.getKey(), v.getValue().getAsDouble());
                }
            }
        }
        if (local.has(CHAVE_PIE) && local.get(CHAVE_PIE).isJsonObject()) {
            r.pieCore.clear();
            for (Map.Entry<String, JsonElement> v : local.getAsJsonObject(CHAVE_PIE).entrySet()) {
                r.pieCore.put(v.getKey(), v.getValue().getAsDouble());
            }
        }
        r.ocultos.retainAll(r.pilares.keySet());
        return r;
    }//fundir

    /**
     * O contrário de {@link #fundir(JsonObject)}: escreve este protocolo como parâmetros pessoais.
     * Parte de {@code base} (para não perder chaves que esta versão da app não conhece) e marca com
     * {@code null} o que existe nos de exemplo mas foi retirado.
     */
    public JsonObject comoParametros(JsonObject base) {
        JsonObject o = base == null ? new JsonObject() : base.deepCopy();
        Protocolo fabrica = padrao();

        JsonObject pil = new JsonObject();
        for (Map.Entry<String, String> e : pilares.entrySet()) pil.addProperty(e.getKey(), e.getValue());
        for (String id : fabrica.pilares.keySet()) if (!pilares.containsKey(id)) pil.add(id, JsonNull.INSTANCE);
        o.add(CHAVE_PILARES, pil);

        JsonArray ocu = new JsonArray();
        for (String id : ocultos) ocu.add(id);
        o.add(CHAVE_OCULTOS, ocu);

        JsonObject mat = new JsonObject();
        for (Map.Entry<String, Map<String, Double>> fase : matrizIdade.entrySet()) {
            JsonObject f = new JsonObject();
            for (Map.Entry<String, Double> v : fase.getValue().entrySet()) f.addProperty(v.getKey(), v.getValue());
            Map<String, Double> deFabrica = fabrica.matrizIdade.get(fase.getKey());
            if (deFabrica != null) {
                for (String id : deFabrica.keySet()) if (!fase.getValue().containsKey(id)) f.add(id, JsonNull.INSTANCE);
            }
            mat.add(fase.getKey(), f);
        }
        for (String fase : fabrica.matrizIdade.keySet()) if (!matrizIdade.containsKey(fase)) mat.add(fase, JsonNull.INSTANCE);
        o.add(CHAVE_MATRIZ, mat);

        JsonObject pie = new JsonObject();
        for (Map.Entry<String, Double> e : pieCore.entrySet()) pie.addProperty(e.getKey(), e.getValue());
        o.add(CHAVE_PIE, pie);
        return o;
    }//comoParametros
}//Protocolo
