package pt.painelfinanceiro.app.domain;

import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/*
 * Dados.java
 *
 * O MODELO (o "M" do MVC, CP6 da FUC): tudo o que a app guarda, num só objeto.
 *  - definicoes : fase de idade, zona de dívida, despesas fixas, fundo de emergência;
 *  - valores    : quanto o utilizador tem hoje em cada tipo de ativo;
 *  - meses      : receita e investimento de cada mês (TreeMap: fica ordenado pela chave "2026-12");
 *  - registos   : as "fotografias" do portefólio para a rentabilidade;
 *  - protocoloValores : os parâmetros pessoais do protocolo (JSON).
 * O PainelDbHelper lê este objeto da base de dados e grava-o de volta.
 *
 * Regra de ouro: as regras (Operacoes, EditorProtocolo) NUNCA alteram o objeto que recebem.
 * Fazem uma CÓPIA (copia()), alteram a cópia e devolvem-na. Assim, se uma regra falhar a meio,
 * os dados originais ficam intactos, e o que o ecrã está a mostrar nunca muda "por baixo".
 */
public final class Dados {
    // versão do formato do ficheiro de cópia de segurança (JSON), não da base de dados
    public static final int VERSAO = 1;

    /** As definições do utilizador: fase de idade, zona de dívida, despesas fixas e fundo de emergência. */
    public record Definicoes(String faseIdade, String zonaDivida, Double despesasFixas, Double fundoEmergencia, String atualizadoEm) {
    }//Definicoes

    /**
     * Um mês: receita e o que já investiu.
     * <ul>
     *   <li>{@code aportes}: os tipos de ativo que já marcou como investidos e quanto pôs em cada um;</li>
     *   <li>{@code investido}: a soma desses aportes (null enquanto não marcou nenhum);</li>
     *   <li>{@code previsto}: o plano do mês, fixado quando marca o primeiro tipo, para os restantes
     *       não mudarem por o valor dos primeiros já ter sido somado aos totais (null em ficheiros antigos).</li>
     *   <li>{@code quotas}: a divisão da receita (necessidades, desejos, fundo, investir...) fixada no mesmo momento,
     *       para um mês já investido não mudar quando o utilizador altera as definições ou as metas (null em ficheiros antigos).</li>
     * </ul>
     */
    public record Mes(double receita, Double investido, Map<String, Double> aportes, boolean somado, String atualizadoEm,
                      Map<String, Double> previsto, Map<String, Double> quotas) {
        /** Mês sem plano fixado (como nas versões anteriores da app e na versão web). */
        public Mes(double receita, Double investido, Map<String, Double> aportes, boolean somado, String atualizadoEm) {
            this(receita, investido, aportes, somado, atualizadoEm, null, null);
        }//Mes

        /** Mês com o plano dos tipos de ativo fixado, mas sem a divisão da receita (versão 3 da base de dados). */
        public Mes(double receita, Double investido, Map<String, Double> aportes, boolean somado, String atualizadoEm,
                   Map<String, Double> previsto) {
            this(receita, investido, aportes, somado, atualizadoEm, previsto, null);
        }//Mes

        /** Verdadeiro se já marcou pelo menos um tipo de ativo como investido. */
        public boolean algumInvestido() {
            return investido != null;
        }//algumInvestido

        /** Os tipos de ativo do plano, com valor a investir, que ainda não marcou. */
        public List<String> pendentes() {
            List<String> r = new ArrayList<>();
            if (investido == null || previsto == null) return r;
            for (Map.Entry<String, Double> e : previsto.entrySet()) {
                if (e.getValue() > 0 && (aportes == null || !aportes.containsKey(e.getKey()))) r.add(e.getKey());
            }
            return r;
        }//pendentes

        /** Verdadeiro se o mês está registado como investido por inteiro (todos os tipos do plano marcados). */
        public boolean jaInvestido() {
            return investido != null && pendentes().isEmpty();
        }//jaInvestido

        /** Verdadeiro se marcou só parte dos tipos de ativo do plano. */
        public boolean parcial() {
            return investido != null && !pendentes().isEmpty();
        }//parcial
    }//record Mes

    /**
     * Fotografia do portefólio numa data (31 de dezembro ou aniversário).
     * {@code investido} é o capital que realmente investiu até essa data (pode faltar em registos antigos).
     * {@code outros} guarda o valor dos tipos de ativo além dos quatro de base (renda fixa e os criados pelo utilizador).
     */
    public record Registo(String data, String tipo, double etfs, double acoes, double terras, double cripto,
                          double aportes, double levantamentos, String atualizadoEm, Double investido,
                          Map<String, Double> outros) {
        /** Normaliza {@code outros}: nunca é null e não se altera depois de criado. */
        public Registo {
            // construtor "compacto" do record: corre antes de guardar os campos
            outros = outros == null ? Collections.emptyMap() : Collections.unmodifiableMap(new LinkedHashMap<>(outros));
        }//Registo

        /** Registo só com os quatro tipos de base (o formato da versão web). */
        public Registo(String data, String tipo, double etfs, double acoes, double terras, double cripto,
                       double aportes, double levantamentos, String atualizadoEm, Double investido) {
            this(data, tipo, etfs, acoes, terras, cripto, aportes, levantamentos, atualizadoEm, investido, null);
        }//Registo

        /** Reserva/Caixa fica de fora, tal como no cálculo da rentabilidade. */
        public double valorTotal() {
            double s = etfs + acoes + terras + cripto;
            for (double v : outros.values()) s += v;
            return s;
        }//valorTotal

        /** O valor de um tipo de ativo neste registo (0 se não tiver). */
        public double valor(String id) {
            switch (id) {
                case "etfs": return etfs;
                case "acoes": return acoes;
                case "terras": return terras;
                case "cripto": return cripto;
                default: return outros.getOrDefault(id, 0.0);
            }
        }//valor

        /** Diferença entre o que tem e o que investiu (null se não indicou o capital investido). */
        public Double ganho() {
            return investido == null ? null : Money.arredondar(valorTotal() - investido);
        }//ganho
    }//record Registo

    // ---- o conteúdo (públicos: este objeto é só um "saco" de dados, como os records) ----
    public Definicoes definicoes;
    public final Map<String, Double> valores = new LinkedHashMap<>();
    public String valoresAtualizadoEm;
    public JsonObject protocoloValores = new JsonObject();
    public String protocoloAtualizadoEm;
    /** Ordenados por chave ("2026-10"). */
    public final TreeMap<String, Mes> meses = new TreeMap<>();
    public final List<Registo> registos = new ArrayList<>();

    /** Dados de uma instalação nova: sem meses nem registos e com definições por omissão. */
    public static Dados vazios(String agora) {
        Dados d = new Dados();
        d.definicoes = new Definicoes("23-30", "nenhuma", null, null, agora);
        d.valoresAtualizadoEm = agora;
        d.protocoloAtualizadoEm = agora;
        return d;
    }//vazios

    /** Cópia profunda: as regras alteram a cópia, nunca os dados que o ecrã está a mostrar. */
    public Dados copia() {
        Dados c = new Dados();
        c.definicoes = definicoes;
        c.valores.putAll(valores);
        c.valoresAtualizadoEm = valoresAtualizadoEm;
        c.protocoloValores = protocoloValores.deepCopy();
        c.protocoloAtualizadoEm = protocoloAtualizadoEm;
        for (Map.Entry<String, Mes> e : meses.entrySet()) {
            Mes m = e.getValue();
            c.meses.put(e.getKey(), new Mes(m.receita(), m.investido(),
                    m.aportes() == null ? null : new LinkedHashMap<>(m.aportes()), m.somado(), m.atualizadoEm(),
                    m.previsto() == null ? null : new LinkedHashMap<>(m.previsto()),
                    m.quotas() == null ? null : new LinkedHashMap<>(m.quotas())));
        }
        c.registos.addAll(registos);
        return c;
    }//copia

    /** Protocolo em vigor: exemplo + parâmetros pessoais guardados. */
    public Protocolo protocolo() {
        return Protocolo.padrao().fundir(protocoloValores);
    }//protocolo
}//Dados
