package pt.painelfinanceiro.app.domain;

import com.google.gson.JsonObject;

import java.text.Normalizer;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import pt.painelfinanceiro.app.R;

/*
 * EditorProtocolo.java
 *
 * As REGRAS do ecrã "Tipos de ativo e definições" (ProtocoloActivity): criar, alterar, esconder e apagar
 * tipos de ativo; criar, alterar e apagar fases de idade; mudar a divisão dos ETFs; repor tudo.
 *
 * Todas seguem o mesmo caminho:
 *   1) d.protocolo() dá uma CÓPIA do protocolo em vigor (exemplo + pessoal);
 *   2) altera-se a cópia;
 *   3) aplicar(): escreve-a como parâmetros pessoais (Protocolo.comoParametros) e passa pela MESMA
 *      validação que a importação de um ficheiro (Operacoes.definirProtocolo).
 * Devolve dados novos, ou lança RegraException com a mensagem do que está errado.
 * Por ser Java puro, cada regra tem teste JUnit (EditorProtocoloTest).
 */
public final class EditorProtocolo {
    /** Classe só de métodos estáticos: não se cria. */
    private EditorProtocolo() {
    }//EditorProtocolo

    // ---------- Tipos de ativo ----------

    /**
     * Cria um tipo de ativo novo ({@code id} null) ou altera um existente.
     *
     * @param nome    o nome que o utilizador vê (obrigatório e sem repetir outro tipo)
     * @param meta    meta na fase de idade em uso, como fração (0,10 = 10%); null deixa a meta como está
     * @param visivel falso esconde o tipo dos formulários e do plano do mês, sem apagar o valor guardado
     */
    public static Dados guardarTipo(Dados d, String id, String nome, Double meta, boolean visivel, String agora) {
        Protocolo p = d.protocolo();
        String n = nome == null ? "" : nome.trim();
        if (n.isEmpty()) throw new RegraException(R.string.erro_nome_vazio);
        for (Map.Entry<String, String> t : p.pilares.entrySet()) {
            if (!t.getKey().equals(id) && t.getValue().trim().equalsIgnoreCase(n)) {
                throw new RegraException(R.string.erro_nome_repetido, n);
            }
        }
        if (meta != null && (meta.isNaN() || meta < 0 || meta > 1)) throw new RegraException(R.string.erro_meta_invalida);

        String chave = id;
        if (chave == null) {
            // tipo novo: se tem o nome de um tipo de fábrica apagado, volta a ser esse; senão, cria um id a partir do nome
            chave = idDeFabricaApagado(n, p);
            if (chave == null) chave = novoId(n, p.pilares.keySet());
            for (Map<String, Double> fase : p.matrizIdade.values()) fase.put(chave, 0.0);
        } else if (!p.pilares.containsKey(chave)) {
            throw new RegraException(R.string.erro_tipo_ativo, chave);
        }
        p.pilares.put(chave, n);
        Map<String, Double> emUso = p.matrizIdade.get(d.definicoes.faseIdade());
        if (meta != null && emUso != null) emUso.put(chave, meta);
        if (visivel) p.ocultos.remove(chave);
        else p.ocultos.add(chave);
        return aplicar(d, p, agora);
    }//guardarTipo

    /** Mostra ou esconde um tipo de ativo. */
    public static Dados definirVisivel(Dados d, String id, boolean visivel, String agora) {
        Protocolo p = d.protocolo();
        if (!p.pilares.containsKey(id)) throw new RegraException(R.string.erro_tipo_ativo, id);
        if (visivel) p.ocultos.remove(id);
        else p.ocultos.add(id);
        return aplicar(d, p, agora);
    }//definirVisivel

    /**
     * Apaga um tipo de ativo, de fábrica ou criado pelo utilizador, com as suas metas e o valor guardado.
     * Os meses já investidos e os registos de rentabilidade ficam como estavam (guardam os seus próprios valores).
     * Tem de ficar pelo menos um tipo. Um tipo de fábrica apagado volta com "Repor valores de exemplo"
     * ou criando um tipo com o mesmo nome.
     */
    public static Dados removerTipo(Dados d, String id, String agora) {
        Protocolo p = d.protocolo();
        if (!p.pilares.containsKey(id)) throw new RegraException(R.string.erro_tipo_ativo, id);
        p.pilares.remove(id);
        p.ocultos.remove(id);
        for (Map<String, Double> fase : p.matrizIdade.values()) fase.remove(id);
        Dados n = aplicar(d, p, agora);
        if (n.valores.remove(id) != null) n.valoresAtualizadoEm = agora;
        return n;
    }//removerTipo

    /**
     * Se o nome é o de um tipo de fábrica que foi apagado (por exemplo "ETFs Core"), devolve o identificador desse tipo
     * ("etfs"), para voltar a ser o mesmo tipo (com a divisão pelos fundos, no caso dos ETFs). Senão, null.
     */
    static String idDeFabricaApagado(String nome, Protocolo p) {
        for (java.util.Map.Entry<String, String> t : Protocolo.padrao().pilares.entrySet()) {
            if (!p.pilares.containsKey(t.getKey()) && t.getValue().equalsIgnoreCase(nome)) return t.getKey();
        }
        return null;
    }//idDeFabricaApagado

    /** Cria um identificador a partir do nome: "Ouro físico" dá "ouro_fisico" (com _2, _3... se já existir). */
    static String novoId(String nome, Set<String> existentes) {
        // tira os acentos (NFD separa "í" em "i" + acento; \p{M} apaga os acentos), põe em minúsculas
        // e troca tudo o que não é letra ou algarismo por "_"
        String base = Normalizer.normalize(nome, Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_").replaceAll("^_+|_+$", "");
        if (base.isEmpty()) base = "tipo";
        String id = base;
        for (int i = 2; existentes.contains(id) || Protocolo.predefinido(id); i++) id = base + "_" + i;
        return id;
    }//novoId

    // ---------- Fases de idade ----------

    /**
     * Cria uma fase de idade ({@code original} null) ou altera uma existente: nome e meta de cada tipo de ativo.
     * Se mudar o nome da fase em uso, as definições passam a usar o nome novo.
     *
     * @param metas tipo de ativo → meta, como fração; os tipos que faltarem ficam com 0
     */
    public static Dados guardarFase(Dados d, String original, String nome, Map<String, Double> metas, String agora) {
        Protocolo p = d.protocolo();
        String n = nome == null ? "" : nome.trim();
        if (n.isEmpty()) throw new RegraException(R.string.erro_nome_vazio);
        if (!n.equals(original) && p.matrizIdade.containsKey(n)) throw new RegraException(R.string.erro_nome_repetido, n);
        if (original != null && !p.matrizIdade.containsKey(original)) throw new RegraException(R.string.erro_fase_invalida);

        Map<String, Double> fase = new LinkedHashMap<>();
        for (String id : p.pilares.keySet()) {
            Double v = metas.get(id);
            if (v != null && (v.isNaN() || v < 0 || v > 1)) throw new RegraException(R.string.erro_meta_invalida);
            fase.put(id, v == null ? 0.0 : Math.round(v * 1e6) / 1e6);
        }

        // Mantém a ordem: a fase alterada fica no mesmo sítio, a nova vai para o fim.
        Map<String, Map<String, Double>> matriz = new LinkedHashMap<>();
        for (Map.Entry<String, Map<String, Double>> e : p.matrizIdade.entrySet()) {
            matriz.put(e.getKey().equals(original) ? n : e.getKey(), e.getKey().equals(original) ? fase : e.getValue());
        }
        if (original == null) matriz.put(n, fase);
        p.matrizIdade.clear();
        p.matrizIdade.putAll(matriz);

        Dados base = d;
        if (original != null && original.equals(d.definicoes.faseIdade()) && !n.equals(original)) {
            base = d.copia();
            Dados.Definicoes def = d.definicoes;
            base.definicoes = new Dados.Definicoes(n, def.zonaDivida(), def.despesasFixas(), def.fundoEmergencia(), agora);
        }
        return aplicar(base, p, agora);
    }//guardarFase

    /** Apaga uma fase de idade. Não se pode apagar a fase em uso nem a única que resta. */
    public static Dados removerFase(Dados d, String nome, String agora) {
        Protocolo p = d.protocolo();
        if (!p.matrizIdade.containsKey(nome)) throw new RegraException(R.string.erro_fase_invalida);
        if (nome.equals(d.definicoes.faseIdade())) throw new RegraException(R.string.erro_fase_em_uso, nome);
        if (p.matrizIdade.size() == 1) throw new RegraException(R.string.erro_sem_fases);
        p.matrizIdade.remove(nome);
        return aplicar(d, p, agora);
    }//removerFase

    // ---------- Divisão dos ETFs ----------

    /** Substitui a divisão dos ETFs pelos fundos: fundo → peso (fração). Os pesos têm de somar 100% (ou não haver fundos). */
    public static Dados guardarPie(Dados d, Map<String, Double> pesos, String agora) {
        Protocolo p = d.protocolo();
        p.pieCore.clear();
        for (Map.Entry<String, Double> e : pesos.entrySet()) {
            String fundo = e.getKey() == null ? "" : e.getKey().trim();
            if (fundo.isEmpty()) throw new RegraException(R.string.erro_nome_vazio);
            if (e.getValue() == null || e.getValue().isNaN()) throw new RegraException(R.string.erro_pesos_pie);
            p.pieCore.put(fundo, Math.round(e.getValue() * 1e6) / 1e6);
        }
        return aplicar(d, p, agora);
    }//guardarPie

    // ---------- Tudo ----------

    /**
     * Volta aos parâmetros de exemplo: apaga os tipos criados (e os seus valores), as fases criadas e as alterações.
     * Se a fase em uso deixar de existir, passa para a primeira fase de exemplo.
     */
    public static Dados repor(Dados d, String agora) {
        Protocolo fabrica = Protocolo.padrao();
        Dados base = d.copia();
        if (!fabrica.matrizIdade.containsKey(d.definicoes.faseIdade())) {
            Dados.Definicoes def = d.definicoes;
            String primeira = fabrica.matrizIdade.keySet().iterator().next();
            base.definicoes = new Dados.Definicoes(primeira, def.zonaDivida(), def.despesasFixas(), def.fundoEmergencia(), agora);
        }
        if (base.valores.keySet().removeIf(id -> !fabrica.pilares.containsKey(id))) base.valoresAtualizadoEm = agora;
        return Operacoes.definirProtocolo(base, new JsonObject(), agora);
    }//repor

    /** Grava o protocolo alterado como parâmetros pessoais, depois de validado. */
    private static Dados aplicar(Dados d, Protocolo p, String agora) {
        return Operacoes.definirProtocolo(d, p.comoParametros(d.protocoloValores), agora);
    }//aplicar
}//EditorProtocolo
