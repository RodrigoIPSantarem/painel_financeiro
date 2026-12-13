// HistoricoAnosAdapter.java
package pt.painelfinanceiro.app.ui;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.function.Consumer;

import pt.painelfinanceiro.app.R;
import pt.painelfinanceiro.app.domain.Desempenho;
import pt.painelfinanceiro.app.domain.Tempo;

/*
 * HistoricoAnosAdapter.java
 *
 * O "intermediário" da ListView do ecrã Histórico. Esta ListView tem DOIS TIPOS DE LINHA:
 *  - cabeçalho de um ano (layout item_ano.xml): resumo do ano e "Mostrar/Esconder meses";
 *  - um mês (layout item_historico.xml): receita, investido e o botão "Abrir".
 *
 * Para a ListView reaproveitar bem as linhas (convertView), o adapter diz-lhe quantos tipos há
 * (getViewTypeCount) e de que tipo é cada posição (getItemViewType). Assim a ListView nunca nos dá
 * uma linha de mês para reaproveitar num cabeçalho de ano, nem o contrário.
 */
public class HistoricoAnosAdapter extends ArrayAdapter<HistoricoAnosAdapter.Item> {
    public final static int TIPO_ANO = 0;
    public final static int TIPO_MES = 1;

    /** Um elemento da lista: ou o cabeçalho de um ano (ano preenchido), ou um mês (chave preenchida). */
    public static class Item {
        public final Desempenho.Ano ano;   // nos cabeçalhos: o resumo do ano
        public final String chave;         // nos meses: "2026-11"
        public final double receita;
        public final Double investido;
        public final boolean aberto;       // nos cabeçalhos: se os meses do ano estão à vista

        Item(Desempenho.Ano pAno, String pChave, double pReceita, Double pInvestido, boolean pbAberto) {
            this.ano = pAno;
            this.chave = pChave;
            this.receita = pReceita;
            this.investido = pInvestido;
            this.aberto = pbAberto;
        }//constructor for Item

        /** O nome do mês ("novembro de 2026"), calculado ao mostrar para seguir o idioma atual. */
        public String rotulo() {
            return Tempo.rotuloMes(chave);
        }//rotulo

        /** Verdadeiro se a linha é um cabeçalho de ano; falso se é um mês. */
        public boolean eAno() {
            return ano != null;
        }//eAno
    }//class Item

    Context mContext;
    Consumer<String> mAoAbrir; // chamado com a chave do mês ao carregar em "Abrir"

    public HistoricoAnosAdapter(@NonNull Context pContext, Consumer<String> pAoAbrir) {
        super(pContext, 0);
        this.mContext = pContext;
        this.mAoAbrir = pAoAbrir;
    }//constructor for HistoricoAnosAdapter

    /** Há dois tipos de linha (ano e mês), com layouts diferentes. */
    @Override
    public int getViewTypeCount() {
        return 2;
    }//getViewTypeCount

    /** O tipo de linha da posição: a ListView só reaproveita linhas do mesmo tipo. */
    @Override
    public int getItemViewType(int pPosition) {
        return getItem(pPosition).eAno() ? TIPO_ANO : TIPO_MES;
    }//getItemViewType

    @NonNull
    @Override
    public View getView(
        int pPosition,
        @Nullable View pConvertView,
        @NonNull ViewGroup pParent
    )
    {
        Item it = getItem(pPosition);
        LayoutInflater linf = LayoutInflater.from(mContext);

        // ---- cabeçalho de ano ----
        if (it.eAno()) {
            if (pConvertView == null) pConvertView = linf.inflate(R.layout.item_ano, pParent, false);
            TextView tvAno = pConvertView.findViewById(R.id.idTvAno);
            TextView tvResumo = pConvertView.findViewById(R.id.idTvResumo);
            TextView tvAbrirAno = pConvertView.findViewById(R.id.idTvAbrirAno);

            tvAno.setText(String.valueOf(it.ano.ano()));
            tvResumo.setText(mContext.getString(R.string.ano_resumo,
                Fmt.eur(it.ano.receita()), Fmt.eur(it.ano.investido()),
                it.ano.mesesComReceita(), it.ano.mesesInvestidos()));
            // 2026-11-30 - tocar no cabeçalho abre ou fecha os meses do ano (OnItemClickListener na HistoricoActivity)
            tvAbrirAno.setText(it.aberto ? R.string.ano_esconder : R.string.ano_mostrar);
            pConvertView.setContentDescription(mContext.getString(
                it.aberto ? R.string.desc_esconder_ano : R.string.desc_mostrar_ano, it.ano.ano()));
            return pConvertView;
        }

        // ---- mês ----
        if (pConvertView == null) pConvertView = linf.inflate(R.layout.item_historico, pParent, false);
        TextView tvRotulo = pConvertView.findViewById(R.id.idTvRotulo);
        TextView tvDetalhe = pConvertView.findViewById(R.id.idTvDetalhe);
        Button btnAbrir = pConvertView.findViewById(R.id.idBtnAbrir);

        tvRotulo.setText(it.rotulo());
        tvDetalhe.setText(it.investido != null
            ? mContext.getString(R.string.recebeu_investiu, Fmt.eur(it.receita), Fmt.eur(it.investido))
            : mContext.getString(R.string.recebeu_por_registar, Fmt.eur(it.receita)));
        btnAbrir.setContentDescription(mContext.getString(R.string.desc_abrir_mes, it.rotulo()));
        btnAbrir.setOnClickListener(v -> mAoAbrir.accept(it.chave));
        return pConvertView;
    }//getView
}//class HistoricoAnosAdapter
