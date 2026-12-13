package pt.painelfinanceiro.app.domain;

import com.google.gson.JsonObject;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import pt.painelfinanceiro.app.R;

/*
 * Operacoes.java
 *
 * TODAS AS ALTERAÇÕES AOS DADOS (as "regras de negócio"), em Java puro: não sabem nada de ecrãs nem de SQLite.
 * Por isso testam-se na máquina com JUnit (DominioTest, InvestimentoPorTipoTest), sem emulador.
 *
 * Todas seguem o mesmo contrato:
 *   recebem os dados atuais  ->  validam  ->  alteram uma CÓPIA (d.copia())  ->  devolvem a cópia
 * Se alguma coisa estiver errada, lançam RegraException e NÃO alteram nada.
 * Quem as chama é o PainelRepository.executar, fora do thread principal, e depois grava o resultado.
 *
 * Principais operações:
 *  - definirValores / definirDefinicoes : ecrã "Os meus valores";
 *  - definirProtocolo                  : valida e guarda os parâmetros pessoais do protocolo;
 *  - guardarReceita                    : ecrã "Este mês";
 *  - marcarInvestido / definirInvestidos / desfazerInvestido : o "Já investi" (todos ou um tipo de cada vez);
 *  - gerarRegisto / editarRegisto / removerRegisto : registos de rentabilidade;
 *  - importar                          : juntar ou substituir com uma cópia de segurança;
 *  - exemploFicticio                   : dados de exemplo para experimentar.
 */
public final class Operacoes {
    /** Classe só de métodos estáticos: não se cria. */
    private Operacoes() {
    }//Operacoes

    /** Como importar uma cópia de segurança: JUNTAR ao que existe, ou SUBSTITUIR tudo. */
    public enum Modo {JUNTAR, SUBSTITUIR}

    /** Define o valor atual de cada tipo de ativo ("Os meus valores"). Rejeita tipos desconhecidos e valores negativos. */
    public static Dados definirValores(Dados d, Map<String, Double> pilares, String agora) {
        Protocolo p = d.protocolo();
        Dados n = d.copia();
        for (Map.Entry<String, Double> e : pilares.entrySet()) {
            if (!p.pilares.containsKey(e.getKey())) {
                throw new RegraException(R.string.erro_tipo_ativo, e.getKey());
            }
            Double v = e.getValue();
            if (v == null || v.isNaN() || v < 0) {
                throw new RegraException(R.string.erro_valores_negativos);
            }
            n.valores.put(e.getKey(), Money.arredondar(v));
        }
        n.valoresAtualizadoEm = agora;
        return n;
    }//definirValores

    /** Define a fase de idade, a zona de dívida, as despesas fixas mensais e o fundo de emergência. */
    public static Dados definirDefinicoes(Dados d, String fase, String zona, Double despesasFixas, Double fundo, String agora) {
        Protocolo p = d.protocolo();
        if (!p.matrizIdade.containsKey(fase)) throw new RegraException(R.string.erro_fase_invalida);
        if (!p.zonasDivida.containsKey(zona)) throw new RegraException(R.string.erro_zona_invalida);
        if ((despesasFixas != null && despesasFixas < 0) || (fundo != null && fundo < 0)) {
            throw new RegraException(R.string.erro_valores_negativos);
        }
        Dados n = d.copia();
        n.definicoes = new Dados.Definicoes(fase, zona, despesasFixas, fundo, agora);
        return n;
    }//definirDefinicoes

    /**
     * Parâmetros pessoais do protocolo (parcial); valida antes de guardar:
     * os pesos dos ETFs somam 100%, as metas são de tipos de ativo que existem e não são negativas,
     * os tipos têm nome, há pelo menos uma fase e a fase em uso continua a existir.
     */
    public static Dados definirProtocolo(Dados d, JsonObject parcial, String agora) {
        Protocolo efetivo;
        try {
            efetivo = Protocolo.padrao().fundir(parcial);
        } catch (RuntimeException e) {
            throw new RegraException(R.string.erro_ficheiro_formato);
        }
        if (!efetivo.pieCore.isEmpty()) {
            double soma = 0;
            for (double v : efetivo.pieCore.values()) {
                if (v < 0) throw new RegraException(R.string.erro_pesos_pie);
                soma += v;
            }
            if (Math.abs(soma - 1) > 1e-6) throw new RegraException(R.string.erro_pesos_pie);
        }
        for (Map.Entry<String, String> t : efetivo.pilares.entrySet()) {
            if (t.getValue() == null || t.getValue().trim().isEmpty()) throw new RegraException(R.string.erro_nome_vazio);
        }
        if (efetivo.pilares.isEmpty()) throw new RegraException(R.string.erro_sem_tipos);
        if (efetivo.matrizIdade.isEmpty()) throw new RegraException(R.string.erro_sem_fases);
        for (Map.Entry<String, Map<String, Double>> fase : efetivo.matrizIdade.entrySet()) {
            for (Map.Entry<String, Double> v : fase.getValue().entrySet()) {
                if (!efetivo.pilares.containsKey(v.getKey()) || v.getValue() < 0) {
                    throw new RegraException(R.string.erro_matriz_invalida, fase.getKey(), v.getKey());
                }
            }
        }
        if (!efetivo.matrizIdade.containsKey(d.definicoes.faseIdade())) {
            throw new RegraException(R.string.erro_fase_em_uso, d.definicoes.faseIdade());
        }
        Dados n = d.copia();
        n.protocoloValores = parcial.deepCopy();
        n.protocoloAtualizadoEm = agora;
        return n;
    }//definirProtocolo

    /** Guarda a receita de um mês. Não se pode alterar a receita de um mês já investido. */
    public static Dados guardarReceita(Dados d, String chave, double receita, String agora) {
        Dados.Mes atual = d.meses.get(chave);
        if (atual != null && atual.algumInvestido()) {
            throw new RegraException(R.string.erro_mes_investido_receita);
        }
        validarReceita(receita);
        Dados n = d.copia();
        n.meses.put(chave, new Dados.Mes(Money.arredondar(receita), null, null, false, agora));
        return n;
    }//guardarReceita

    /**
     * Regista que investiu o plano do mês inteiro (todos os tipos de ativo que ainda faltavam).
     * Se {@code somar}, soma cada aporte ao total do respetivo tipo.
     * Em meses passados normalmente {@code somar} é falso: os valores atuais já incluem esse dinheiro.
     */
    public static Dados marcarInvestido(Dados d, String chave, double receita, boolean somar, String agora) {
        Dados.Mes atual = d.meses.get(chave);
        if (atual != null && atual.jaInvestido()) {
            throw new RegraException(R.string.erro_mes_investido_refazer);
        }
        Map<String, Double> previsto = previsto(d, chave, receita);
        return definirInvestidos(d, chave, receita, new LinkedHashSet<>(previsto.keySet()), somar, agora);
    }//marcarInvestido

    /** Anula o "Já investi" de um mês (todos os tipos). Se os aportes tinham sido somados aos totais, subtrai-os. */
    public static Dados desfazerInvestido(Dados d, String chave, String agora) {
        Dados.Mes atual = d.meses.get(chave);
        if (atual == null || !atual.algumInvestido()) {
            throw new RegraException(R.string.erro_mes_nao_investido);
        }
        return definirInvestidos(d, chave, atual.receita(), new LinkedHashSet<>(), atual.somado(), agora);
    }//desfazerInvestido

    /**
     * O plano de investimento do mês por tipo de ativo: o que ficou fixado quando marcou o primeiro tipo
     * ou, se ainda não marcou nenhum, o que o plano sugere agora para esta receita.
     */
    public static Map<String, Double> previsto(Dados d, String chave, double receita) {
        Dados.Mes atual = d.meses.get(chave);
        if (atual != null && atual.algumInvestido()) {
            if (atual.previsto() != null) return new LinkedHashMap<>(atual.previsto());
            // Ficheiros antigos não guardavam o plano: o que foi registado é o plano.
            return atual.aportes() == null ? new LinkedHashMap<>() : new LinkedHashMap<>(atual.aportes());
        }
        validarReceita(receita);
        Plano plano = PlanoService.calcular(d, d.protocolo(), chave, receita);
        Map<String, Double> r = new LinkedHashMap<>();
        for (Plano.DestinoPlano x : plano.destinos()) r.put(x.id(), x.aporte());
        return r;
    }//previsto

    /** A divisão da receita do mês como está agora (parte → percentagem), para a fixar ao marcar o primeiro tipo. */
    private static Map<String, Double> quotas(Dados d, String chave, double receita) {
        Plano plano = PlanoService.calcular(d, d.protocolo(), chave, receita);
        Map<String, Double> r = new LinkedHashMap<>();
        for (Plano.Linha l : plano.divisao()) r.put(l.id(), l.pct());
        return r;
    }//quotas

    /**
     * Define exatamente que tipos de ativo do plano do mês já foram investidos: marca os novos e desmarca
     * os que deixaram de estar escolhidos. Serve para marcar um tipo de cada vez, vários ou todos de uma vez.
     * <ul>
     *   <li>Ao marcar o primeiro tipo, o plano do mês fica fixado ({@code previsto}) e a receita deixa de se poder alterar.</li>
     *   <li>A opção {@code somar} escolhe-se no primeiro tipo marcado e vale para o mês inteiro.</li>
     *   <li>Com {@code marcados} vazio, o mês volta a não ter nada investido.</li>
     * </ul>
     */
    public static Dados definirInvestidos(Dados d, String chave, double receita, Set<String> marcados, boolean somar, String agora) {
        Dados.Mes atual = d.meses.get(chave);
        boolean comecado = atual != null && atual.algumInvestido();
        double rec = comecado ? atual.receita() : receita;
        boolean somarMes = comecado ? atual.somado() : somar;
        Map<String, Double> previsto = previsto(d, chave, rec);
        // A divisão da receita também fica fixada no primeiro tipo marcado: mudar depois as definições
        // (dívida, fundo de emergência) ou as metas não altera um mês já investido.
        Map<String, Double> quotas = comecado ? atual.quotas() : quotas(d, chave, rec);
        for (String id : marcados) {
            if (!previsto.containsKey(id)) throw new RegraException(R.string.erro_tipo_ativo, id);
        }
        Map<String, Double> antes = comecado && atual.aportes() != null ? atual.aportes() : Map.of();

        Dados n = d.copia();
        // "somar aos totais": quem marca soma o aporte ao valor desse tipo em "Os meus valores";
        // quem desmarca subtrai-o (nunca fica abaixo de 0)
        boolean mexeuNosValores = false;
        if (somarMes) {
            for (Map.Entry<String, Double> e : antes.entrySet()) {
                if (marcados.contains(e.getKey())) continue;
                double v = n.valores.getOrDefault(e.getKey(), 0.0);
                n.valores.put(e.getKey(), Math.max(0, Money.arredondar(v - e.getValue())));
                mexeuNosValores = true;
            }
            for (String id : marcados) {
                if (antes.containsKey(id)) continue;
                double v = n.valores.getOrDefault(id, 0.0);
                n.valores.put(id, Money.arredondar(v + previsto.get(id)));
                mexeuNosValores = true;
            }
        }
        if (mexeuNosValores) n.valoresAtualizadoEm = agora;

        // nada marcado: o mês volta a estar "por investir" (perde o plano fixado)
        if (marcados.isEmpty()) {
            n.meses.put(chave, new Dados.Mes(Money.arredondar(rec), null, null, false, agora, null));
            return n;
        }
        Map<String, Double> aportes = new LinkedHashMap<>();
        double soma = 0;
        for (Map.Entry<String, Double> e : previsto.entrySet()) {
            if (marcados.contains(e.getKey())) {
                aportes.put(e.getKey(), e.getValue());
                soma += e.getValue();
            }
        }
        n.meses.put(chave, new Dados.Mes(Money.arredondar(rec), Money.arredondar(soma), aportes, somarMes, agora, previsto, quotas));
        return n;
    }//definirInvestidos

    /** Os quatro tipos de ativo que têm coluna própria no registo (o formato da versão web). */
    private static final List<String> BASE_REGISTO = List.of("etfs", "acoes", "terras", "cripto");

    /** Os tipos de registo permitidos: início, 31 de dezembro ou aniversário do investimento. */
    private static final List<String> TIPOS_REGISTO = List.of("inicio", "31dez", "aniversario");

    /** Versão curta: usa os valores atuais e não indica o capital investido. */
    public static Dados gerarRegisto(Dados d, String data, String tipo, Double aportes, Double levantamentos, String agora) {
        return gerarRegisto(d, data, tipo, null, null, aportes, levantamentos, agora);
    }//gerarRegisto

    /**
     * Cria (ou substitui, se a data já existir) o registo de uma data.
     *
     * @param investido capital realmente investido até essa data (opcional)
     * @param valores   valor de cada tipo de ativo nessa data; se nulo, usa "Os meus valores" (sem Reserva/Caixa)
     * @param aportes   aportes do período; se nulo, calcula-os: pela diferença do capital investido face ao
     *                  registo anterior, ou, sem esse dado, pela soma do que marcou como investido nos meses
     */
    public static Dados gerarRegisto(Dados d, String data, String tipo, Double investido, Map<String, Double> valores,
                                     Double aportes, Double levantamentos, String agora) {
        LocalDate dia;
        try {
            dia = LocalDate.parse(data);
        } catch (RuntimeException e) {
            throw new RegraException(R.string.erro_data_invalida);
        }
        if (!TIPOS_REGISTO.contains(tipo)) throw new RegraException(R.string.erro_tipo_registo);
        if (investido != null && (investido.isNaN() || investido < 0)) {
            throw new RegraException(R.string.erro_capital_invalido);
        }
        Map<String, Double> v = valores != null ? valores : d.valores;
        for (Double x : v.values()) {
            if (x != null && (x.isNaN() || x < 0)) throw new RegraException(R.string.erro_valores_negativos);
        }

        // o registo imediatamente anterior a esta data (para calcular os aportes do período)
        Dados.Registo anterior = null;
        for (Dados.Registo r : d.registos) {
            if (r.data().compareTo(data) < 0 && (anterior == null || r.data().compareTo(anterior.data()) > 0)) anterior = r;
        }

        double ap;
        double lev = levantamentos != null ? Math.max(0, levantamentos) : 0;
        if (aportes != null) {
            ap = Math.max(0, aportes);
        } else if (anterior == null) {
            ap = 0;
        } else if (investido != null && anterior.investido() != null) {
            double delta = Money.arredondar(investido - anterior.investido());
            ap = Math.max(0, delta);
            if (delta < 0 && levantamentos == null) lev = -delta;
        } else {
            // sem capital investido: soma o que marcou como investido nos meses entre os dois registos
            String de = anterior.data().substring(0, 7);
            String ate = data.substring(0, 7);
            double soma = 0;
            for (Map.Entry<String, Dados.Mes> e : d.meses.entrySet()) {
                if (e.getKey().compareTo(de) > 0 && e.getKey().compareTo(ate) <= 0 && e.getValue().jaInvestido()) {
                    soma += e.getValue().investido();
                }
            }
            ap = Money.arredondar(soma);
        }

        // Além dos quatro tipos de base, guarda os outros (renda fixa e os criados pelo utilizador), menos a reserva.
        Map<String, Double> outros = new LinkedHashMap<>();
        for (Map.Entry<String, Double> e : v.entrySet()) {
            if (BASE_REGISTO.contains(e.getKey()) || Protocolo.RESERVA.equals(e.getKey())) continue;
            if (e.getValue() != null && e.getValue() > 0) outros.put(e.getKey(), Money.arredondar(e.getValue()));
        }

        Dados n = d.copia();
        Dados.Registo novo = new Dados.Registo(dia.toString(), tipo, val(v, "etfs"), val(v, "acoes"), val(v, "terras"), val(v, "cripto"),
                ap, lev, agora, investido == null ? null : Money.arredondar(investido), outros);
        n.registos.removeIf(r -> r.data().equals(novo.data()));
        n.registos.add(novo);
        n.registos.sort((x, y) -> x.data().compareTo(y.data()));
        return n;
    }//gerarRegisto

    /** Altera um registo existente (pode mudar a data); os levantamentos calculam-se como num registo novo. */
    public static Dados editarRegisto(Dados d, String dataOriginal, String data, String tipo, Double investido,
                                      Map<String, Double> valores, Double aportes, String agora) {
        return editarRegisto(d, dataOriginal, data, tipo, investido, valores, aportes, null, agora);
    }//editarRegisto

    /**
     * Altera um registo existente para corrigir o que estiver errado: data, tipo, capital investido,
     * valores de cada tipo de ativo, aportes e levantamentos. A rentabilidade recalcula-se a partir dele.
     */
    public static Dados editarRegisto(Dados d, String dataOriginal, String data, String tipo, Double investido,
                                      Map<String, Double> valores, Double aportes, Double levantamentos, String agora) {
        boolean existe = d.registos.stream().anyMatch(r -> r.data().equals(dataOriginal));
        if (!existe) throw new RegraException(R.string.erro_registo_inexistente);
        if (!dataOriginal.equals(data) && d.registos.stream().anyMatch(r -> r.data().equals(data))) {
            throw new RegraException(R.string.erro_registo_duplicado);
        }
        if (levantamentos != null && (levantamentos.isNaN() || levantamentos < 0)) {
            throw new RegraException(R.string.erro_valores_negativos);
        }
        // editar = apagar o antigo e criar o novo com as mesmas validações
        return gerarRegisto(removerRegisto(d, dataOriginal), data, tipo, investido, valores, aportes, levantamentos, agora);
    }//editarRegisto

    /** O valor de um tipo de ativo arredondado a cêntimos; zero se não existir. */
    private static double val(Map<String, Double> v, String id) {
        Double x = v.get(id);
        return x == null ? 0 : Money.arredondar(x);
    }//val

    /** Apaga o registo de uma data. */
    public static Dados removerRegisto(Dados d, String data) {
        Dados n = d.copia();
        n.registos.removeIf(r -> r.data().equals(data));
        return n;
    }//removerRegisto

    /**
     * SUBSTITUIR troca tudo pelo ficheiro. JUNTAR combina os dois aparelhos: por mês, por registo e por bloco
     * (definições, valores, protocolo) ganha o mais recente, comparando os carimbos "atualizadoEm"
     * (como têm sempre o mesmo formato e estão em UTC, comparar como texto dá a ordem certa).
     */
    public static Dados importar(Dados atual, Dados novo, Modo modo) {
        if (modo == Modo.SUBSTITUIR) return novo.copia();

        Dados r = atual.copia();
        for (Map.Entry<String, Dados.Mes> e : novo.meses.entrySet()) {
            Dados.Mes existente = r.meses.get(e.getKey());
            if (existente == null || nz(e.getValue().atualizadoEm()).compareTo(nz(existente.atualizadoEm())) > 0) {
                r.meses.put(e.getKey(), e.getValue());
            }
        }
        List<Dados.Registo> juntos = new ArrayList<>(r.registos);
        for (Dados.Registo x : novo.registos) {
            Dados.Registo o = null;
            for (Dados.Registo y : juntos) if (y.data().equals(x.data())) o = y;
            if (o == null) {
                juntos.add(x);
            } else if (nz(x.atualizadoEm()).compareTo(nz(o.atualizadoEm())) > 0) {
                juntos.remove(o);
                juntos.add(x);
            }
        }
        juntos.sort((a, b) -> a.data().compareTo(b.data()));
        r.registos.clear();
        r.registos.addAll(juntos);

        if (nz(novo.definicoes.atualizadoEm()).compareTo(nz(atual.definicoes.atualizadoEm())) > 0) r.definicoes = novo.definicoes;
        if (nz(novo.valoresAtualizadoEm).compareTo(nz(atual.valoresAtualizadoEm)) > 0) {
            r.valores.clear();
            r.valores.putAll(novo.valores);
            r.valoresAtualizadoEm = novo.valoresAtualizadoEm;
        }
        if (nz(novo.protocoloAtualizadoEm).compareTo(nz(atual.protocoloAtualizadoEm)) > 0) {
            r.protocoloValores = novo.protocoloValores.deepCopy();
            r.protocoloAtualizadoEm = novo.protocoloAtualizadoEm;
        }
        return r;
    }//importar

    /** Dados FICTÍCIOS para experimentar a app. */
    public static Dados exemploFicticio(LocalDate hoje, String agora) {
        Dados d = Dados.vazios(agora);
        d = definirDefinicoes(d, "23-30", "verde", 585.0, 3000.0, agora);
        Map<String, Double> v = new LinkedHashMap<>();
        v.put("etfs", 1440.0);
        v.put("acoes", 560.0);
        v.put("cripto", 1200.0);
        v.put("terras", 1050.0);
        v.put("reserva", 1500.0);
        d = definirValores(d, v, agora);
        d = guardarReceita(d, Tempo.chaveMes(hoje), 1500, agora);
        d.registos.add(new Dados.Registo("2024-01-01", "inicio", 3000, 1000, 1000, 1000, 0, 0, agora, 6000.0));
        d.registos.add(new Dados.Registo("2024-12-31", "31dez", 3600, 1200, 1100, 1300, 800, 0, agora, 6800.0));
        d.registos.add(new Dados.Registo("2025-12-31", "31dez", 4200, 1400, 1250, 1500, 600, 0, agora, 7400.0));
        return d;
    }//exemploFicticio

    /** Trata um texto null como vazio (para comparar datas de atualização). */
    private static String nz(String s) {
        return s == null ? "" : s;
    }//nz

    /** Rejeita receitas negativas ou inválidas (NaN). */
    private static void validarReceita(double r) {
        if (Double.isNaN(r) || r < 0) throw new RegraException(R.string.erro_receita_invalida);
    }//validarReceita
}//Operacoes
