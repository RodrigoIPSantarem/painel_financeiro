package pt.painelfinanceiro.app.domain;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

import pt.painelfinanceiro.app.R;

/*
 * DadosJson.java
 *
 * A CÓPIA DE SEGURANÇA em JSON (exportar e importar no ecrã Dados), com a biblioteca Gson da Google
 * (declarada no app/build.gradle). O professor leu JSON com org.json (JSONObject, JSONArray) na aula do
 * async; a Gson faz o mesmo (JsonObject, JsonArray) e também escreve JSON com indentação.
 *
 * O formato é o mesmo da versão web do projeto: um ficheiro exportado de uma serve na outra.
 *
 * Ao IMPORTAR, nada se confia: verifica-se a versão do formato, que as chaves dos meses são "AAAA-MM",
 * que as datas são válidas, que os números são números... Se algo falhar, lança RegraException com a
 * mensagem certa e os dados atuais ficam como estavam.
 */
public final class DadosJson {
    // expressão regular para as chaves dos meses: 4 algarismos, hífen, 2 algarismos ("2026-12")
    private static final Pattern CHAVE_MES = Pattern.compile("\\d{4}-\\d{2}");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().serializeNulls().create();

    /** Classe só de métodos estáticos: não se cria. */
    private DadosJson() {
    }//DadosJson

    /**
     * Converte todos os dados num texto JSON (com indentação) para a cópia de segurança.
     * Os nomes dos campos são os da versão web da app, para os ficheiros serem trocáveis.
     */
    public static String paraJson(Dados d) {
        JsonObject o = new JsonObject();
        o.addProperty("versao", Dados.VERSAO);

        JsonObject def = new JsonObject();
        def.addProperty("fase_idade", d.definicoes.faseIdade());
        def.addProperty("zona_divida", d.definicoes.zonaDivida());
        def.addProperty("despesas_fixas_mensais", d.definicoes.despesasFixas());
        def.addProperty("fundo_emergencia_saldo", d.definicoes.fundoEmergencia());
        def.addProperty("atualizadoEm", d.definicoes.atualizadoEm());
        o.add("definicoes", def);

        JsonObject valores = new JsonObject();
        for (Map.Entry<String, Double> e : d.valores.entrySet()) valores.addProperty(e.getKey(), e.getValue());
        o.add("valores", valores);
        o.addProperty("valoresAtualizadoEm", d.valoresAtualizadoEm);

        JsonObject prot = new JsonObject();
        prot.add("valores", d.protocoloValores.deepCopy());
        prot.addProperty("atualizadoEm", d.protocoloAtualizadoEm);
        o.add("protocolo", prot);

        JsonObject meses = new JsonObject();
        for (Map.Entry<String, Dados.Mes> e : d.meses.entrySet()) {
            Dados.Mes m = e.getValue();
            JsonObject j = new JsonObject();
            j.addProperty("receita", m.receita());
            if (m.algumInvestido()) {
                j.addProperty("investido", m.investido());
                j.add("aportes", mapa(m.aportes()));
                j.addProperty("somado", m.somado());
                // Campo novo (a versão web ignora-o): o plano fixado quando marcou o primeiro tipo.
                if (m.previsto() != null) j.add("previsto", mapa(m.previsto()));
                if (m.quotas() != null) j.add("quotas", mapa(m.quotas()));
            }
            j.addProperty("atualizadoEm", m.atualizadoEm());
            meses.add(e.getKey(), j);
        }
        o.add("meses", meses);

        JsonArray regs = new JsonArray();
        for (Dados.Registo r : d.registos) {
            JsonObject j = new JsonObject();
            j.addProperty("data", r.data());
            j.addProperty("tipo", r.tipo());
            j.addProperty("etfs", r.etfs());
            j.addProperty("acoes", r.acoes());
            j.addProperty("terras", r.terras());
            j.addProperty("cripto", r.cripto());
            j.addProperty("aportes", r.aportes());
            j.addProperty("levantamentos", r.levantamentos());
            j.addProperty("atualizadoEm", r.atualizadoEm());
            j.addProperty("investido", r.investido());
            // Campo novo (a versão web ignora-o): renda fixa e tipos criados pelo utilizador.
            if (!r.outros().isEmpty()) j.add("outros", mapa(r.outros()));
            regs.add(j);
        }
        o.add("registos", regs);
        return GSON.toJson(o);
    }//paraJson

    /** Um mapa de valores como objeto JSON (vazio se for null). */
    private static JsonObject mapa(Map<String, Double> m) {
        JsonObject o = new JsonObject();
        if (m != null) for (Map.Entry<String, Double> e : m.entrySet()) o.addProperty(e.getKey(), e.getValue());
        return o;
    }//mapa

    /** Lê um objeto JSON de valores (tipo de ativo → euros), ou null se faltar. */
    private static Map<String, Double> lerMapa(JsonObject j, String chave) {
        if (!j.has(chave) || !j.get(chave).isJsonObject()) return null;
        Map<String, Double> m = new LinkedHashMap<>();
        for (Map.Entry<String, JsonElement> e : j.getAsJsonObject(chave).entrySet()) m.put(e.getKey(), e.getValue().getAsDouble());
        return m;
    }//lerMapa

    /** Lê e valida uma cópia de segurança; preenche o que faltar. */
    public static Dados deJson(String texto) {
        JsonObject o;
        try {
            JsonElement el = com.google.gson.JsonParser.parseString(texto);
            if (!el.isJsonObject()) throw new RegraException(R.string.erro_ficheiro_nao_copia);
            o = el.getAsJsonObject();
        } catch (JsonParseException e) {
            throw new RegraException(R.string.erro_ficheiro_ilegivel);
        }
        try {
            return converter(o);
        } catch (RegraException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new RegraException(R.string.erro_ficheiro_formato);
        }
    }//deJson

    /** Lê um ficheiro de parâmetros do protocolo (um objeto JSON). */
    public static JsonObject objeto(String texto) {
        try {
            JsonElement el = com.google.gson.JsonParser.parseString(texto);
            if (el.isJsonObject()) return el.getAsJsonObject();
        } catch (JsonParseException ignorado) {
            // cai na mensagem abaixo
        }
        throw new RegraException(R.string.erro_ficheiro_ilegivel);
    }//objeto

    /**
     * Valida a estrutura do JSON (versão, meses, registos, chaves e datas) e constrói os dados.
     * Qualquer erro de conteúdo vira uma {@link RegraException} com mensagem para o utilizador.
     */
    private static Dados converter(JsonObject o) {
        if (!o.has("versao") || !o.get("versao").isJsonPrimitive() || !o.get("versao").getAsJsonPrimitive().isNumber()) {
            throw new RegraException(R.string.erro_ficheiro_nao_copia);
        }
        if (o.get("versao").getAsInt() > Dados.VERSAO) {
            throw new RegraException(R.string.erro_ficheiro_versao);
        }
        if (!o.has("meses") || !o.get("meses").isJsonObject()) throw new RegraException(R.string.erro_ficheiro_sem_meses);
        if (!o.has("registos") || !o.get("registos").isJsonArray()) throw new RegraException(R.string.erro_ficheiro_sem_registos);

        Dados d = Dados.vazios("1970-01-01T00:00:00.000Z");

        if (o.has("definicoes") && o.get("definicoes").isJsonObject()) {
            JsonObject j = o.getAsJsonObject("definicoes");
            d.definicoes = new Dados.Definicoes(
                    texto(j, "fase_idade", d.definicoes.faseIdade()),
                    texto(j, "zona_divida", d.definicoes.zonaDivida()),
                    numeroOuNulo(j, "despesas_fixas_mensais"),
                    numeroOuNulo(j, "fundo_emergencia_saldo"),
                    texto(j, "atualizadoEm", d.definicoes.atualizadoEm()));
        }
        if (o.has("valores") && o.get("valores").isJsonObject()) {
            for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("valores").entrySet()) {
                d.valores.put(e.getKey(), e.getValue().getAsDouble());
            }
        }
        d.valoresAtualizadoEm = texto(o, "valoresAtualizadoEm", d.valoresAtualizadoEm);
        if (o.has("protocolo") && o.get("protocolo").isJsonObject()) {
            JsonObject p = o.getAsJsonObject("protocolo");
            if (p.has("valores") && p.get("valores").isJsonObject()) d.protocoloValores = p.getAsJsonObject("valores").deepCopy();
            d.protocoloAtualizadoEm = texto(p, "atualizadoEm", d.protocoloAtualizadoEm);
        }

        for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("meses").entrySet()) {
            if (!CHAVE_MES.matcher(e.getKey()).matches() || !e.getValue().isJsonObject()) {
                throw new RegraException(R.string.erro_ficheiro_mes, e.getKey());
            }
            JsonObject j = e.getValue().getAsJsonObject();
            Double investido = numeroOuNulo(j, "investido");
            Map<String, Double> aportes = investido == null ? null : lerMapa(j, "aportes");
            Map<String, Double> previsto = investido == null ? null : lerMapa(j, "previsto");
            Map<String, Double> quotas = investido == null ? null : lerMapa(j, "quotas");
            double receita = numeroOuNulo(j, "receita") != null ? numeroOuNulo(j, "receita") : 0.0;
            boolean somado = j.has("somado") && j.get("somado").isJsonPrimitive() && j.get("somado").getAsBoolean();
            d.meses.put(e.getKey(), new Dados.Mes(receita, investido, aportes, somado, texto(j, "atualizadoEm", ""), previsto, quotas));
        }

        for (JsonElement el : o.getAsJsonArray("registos")) {
            JsonObject j = el.getAsJsonObject();
            String data = texto(j, "data", "");
            if (!Pattern.matches("\\d{4}-\\d{2}-\\d{2}", data)) throw new RegraException(R.string.erro_ficheiro_data, data);
            d.registos.add(new Dados.Registo(data, texto(j, "tipo", "aniversario"),
                    num(j, "etfs"), num(j, "acoes"), num(j, "terras"), num(j, "cripto"),
                    num(j, "aportes"), num(j, "levantamentos"), texto(j, "atualizadoEm", ""), numeroOuNulo(j, "investido"),
                    lerMapa(j, "outros")));
        }
        d.registos.sort((a, b) -> a.data().compareTo(b.data()));
        return d;
    }//converter

    /** Lê um campo de texto, ou devolve o valor por omissão se faltar. */
    private static String texto(JsonObject j, String chave, String omissao) {
        return j.has(chave) && j.get(chave).isJsonPrimitive() ? j.get(chave).getAsString() : omissao;
    }//texto

    /** Lê um campo numérico, ou null se faltar. */
    private static Double numeroOuNulo(JsonObject j, String chave) {
        return j.has(chave) && j.get(chave).isJsonPrimitive() ? j.get(chave).getAsDouble() : null;
    }//numeroOuNulo

    /** Lê um campo numérico; se faltar, vale 0. */
    private static double num(JsonObject j, String chave) {
        Double v = numeroOuNulo(j, chave);
        return v == null ? 0 : v;
    }//num
}//DadosJson
