package pt.painelfinanceiro.app.domain;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import pt.painelfinanceiro.app.R;

/*
 * PlanoService.java
 *
 * O "CÉREBRO" DO ECRÃ ESTE MÊS: junta as regras todas para um mês e uma receita.
 *   1) lê as definições (fase, zona de dívida, fundo de emergência em meses de despesas);
 *   2) divide a receita em partes (Allocation): necessidades, desejos, fundo, investir, amortizar;
 *   3) reparte o "investir" pelos tipos de ativo visíveis, segundo as metas da fase (Contribution);
 *   4) nos ETFs, divide ainda pelos fundos (pie);
 *   5) junta os avisos e os últimos 12 meses (histórico).
 * Devolve um Plano, que o ecrã só tem de mostrar.
 *
 * MÊS JÁ INVESTIDO (2026-11-30): quando o utilizador marca o primeiro "Já investi", o plano e a divisão
 * ficam GUARDADOS no mês (previsto e quotas). A partir daí usam-se os guardados, para que mudar
 * percentagens ou definições depois não altere meses que já aconteceram.
 */
public final class PlanoService {
    // nomes de reserva das linhas da divisão; no ecrã aparecem os do strings.xml (Rotulos.linha), no idioma da app
    private static final Map<String, String> NOMES = new LinkedHashMap<>();

    static {
        NOMES.put("despesas", "Necessidades");
        NOMES.put("desejos", "Desejos");
        NOMES.put("fundo", "Fundo de emergência");
        NOMES.put("investimento", "Investir");
        NOMES.put("amortizacao", "Amortizar dívida");
    }

    /** Classe só de métodos estáticos: não se cria. */
    private PlanoService() {
    }//PlanoService

    /**
     * Calcula o plano do mês pChave ("2026-12").
     * receitaOuNula: a receita escrita no ecrã (ainda por guardar); se for null, usa a guardada.
     */
    public static Plano calcular(Dados d, Protocolo p, String chave, Double receitaOuNula) {
        Dados.Definicoes def = d.definicoes;
        Dados.Mes mes = d.meses.get(chave);
        double rec = Math.max(0, receitaOuNula != null ? receitaOuNula : (mes != null ? mes.receita() : 0));

        List<Aviso> avisos = new ArrayList<>();
        double despesas = def.despesasFixas() != null ? def.despesasFixas() : 0;
        Double fundoMeses = null;
        if (def.fundoEmergencia() != null && despesas > 0) {
            // quantos meses de despesas o fundo de emergência aguenta (ex.: 6000 € / 1000 € = 6 meses)
            fundoMeses = def.fundoEmergencia() / despesas;
        } else {
            avisos.add(new Aviso(R.string.aviso_definir_valores, true));
        }

        Allocation.Resultado aloc = Allocation.calcular(rec, def.zonaDivida(), fundoMeses != null ? fundoMeses : 4.0, def.faseIdade(), p);

        List<Plano.Linha> divisao = new ArrayList<>();
        Map<String, Double> fixadas = mes != null && mes.algumInvestido() ? mes.quotas() : null;
        if (fixadas != null) {
            // Mês já investido: a divisão é a que ficou guardada, mesmo que as definições tenham mudado depois.
            for (Map.Entry<String, Double> e : fixadas.entrySet()) {
                divisao.add(new Plano.Linha(e.getKey(), NOMES.getOrDefault(e.getKey(), e.getKey()), e.getValue(),
                        Money.arredondar(rec * e.getValue())));
            }
        } else {
            for (Map.Entry<String, Allocation.Quota> e : aloc.quotas().entrySet()) {
                if (e.getValue().pct() > 0) {
                    divisao.add(new Plano.Linha(e.getKey(), NOMES.get(e.getKey()), e.getValue().pct(), e.getValue().valor()));
                }
            }
        }

        double investir = aloc.quotas().get("investimento").valor();
        // Os tipos escondidos ficam fora do plano: as metas dos restantes são reescaladas.
        Map<String, Double> metas = p.metasVisiveis(def.faseIdade());
        if (d.valores.isEmpty()) {
            avisos.add(new Aviso(R.string.aviso_sem_valores, true));
        }

        Map<String, Plano.DestinoPlano> calculados = new LinkedHashMap<>();
        for (Contribution.Destino x : Contribution.distribuir(d.valores, investir, metas)) {
            calculados.put(x.id(), new Plano.DestinoPlano(x.id(), p.pilares.get(x.id()), x.meta(), x.atual(), x.real(),
                    x.aporte(), x.estado(), pie(p, x.id(), x.aporte()), false));
        }

        List<Plano.DestinoPlano> destinos = new ArrayList<>();
        // Mês já começado: o plano é o que ficou fixado (em ficheiros antigos, sem plano guardado, é o que foi registado).
        Map<String, Double> previsto = mes == null || !mes.algumInvestido() ? null
                : mes.previsto() != null ? mes.previsto() : mes.aportes();
        if (previsto == null) {
            destinos.addAll(calculados.values());
        } else {
            // Mostra o plano fixado quando marcou o primeiro tipo e o que já está feito.
            investir = 0;
            for (Map.Entry<String, Double> e : previsto.entrySet()) {
                String id = e.getKey();
                double aporte = e.getValue();
                investir += aporte;
                boolean feito = mes.aportes() != null && mes.aportes().containsKey(id);
                Plano.DestinoPlano c = calculados.get(id);
                // Um tipo apagado depois de investido continua com o nome (o de fábrica, se for um deles).
                String nome = p.pilares.getOrDefault(id, Protocolo.nomePadrao(id) != null ? Protocolo.nomePadrao(id) : id);
                destinos.add(c == null
                        ? new Plano.DestinoPlano(id, nome, 0, Money.arredondar(d.valores.getOrDefault(id, 0.0)), 0, aporte, "perto", pie(p, id, aporte), feito)
                        : new Plano.DestinoPlano(id, nome, c.meta(), c.atual(), c.real(), aporte, c.estado(), pie(p, id, aporte), feito));
            }
            investir = Money.arredondar(investir);
        }

        if (investir <= 0 && rec > 0) {
            avisos.add(new Aviso(R.string.aviso_sem_investimento, false));
        }
        avisos.addAll(aloc.avisos());

        List<Plano.Historico> historico = new ArrayList<>();
        boolean atualTemReceita = mes != null && mes.receita() > 0;
        for (Map.Entry<String, Dados.Mes> e : d.meses.descendingMap().entrySet()) {
            if (e.getKey().equals(chave) && !atualTemReceita) continue;
            if (historico.size() >= 12) break;
            historico.add(new Plano.Historico(e.getKey(), e.getValue().receita(), e.getValue().investido()));
        }

        double total = 0;
        for (double v : d.valores.values()) total += v;

        Plano.MesInfo info = new Plano.MesInfo(chave,
                mes != null && mes.jaInvestido(), mes != null && mes.parcial(), mes != null ? mes.investido() : null,
                mes != null ? mes.aportes() : null, mes != null && mes.somado());

        return new Plano(info, rec, divisao, investir, destinos, Money.arredondar(total), historico, avisos);
    }//calcular

    /** A divisão do aporte dos ETFs pelos fundos da carteira (null nos outros tipos ou sem aporte). */
    private static List<Plano.PieItem> pie(Protocolo p, String id, double aporte) {
        if (!id.equals("etfs") || aporte <= 0 || p.pieCore.isEmpty()) return null;
        List<Plano.PieItem> pie = new ArrayList<>();
        for (Map.Entry<String, Double> e : p.pieCore.entrySet()) {
            pie.add(new Plano.PieItem(e.getKey(), e.getValue(), Money.arredondar(aporte * e.getValue())));
        }
        return pie;
    }//pie
}//PlanoService
