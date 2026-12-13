// RegistosAdapter.java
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
import androidx.core.content.ContextCompat;

import java.util.function.Consumer;

import pt.painelfinanceiro.app.R;
import pt.painelfinanceiro.app.domain.Desempenho;
import pt.painelfinanceiro.app.domain.Tempo;

/*
 * RegistosAdapter.java
 *
 * O "intermediário" da lista de registos de rentabilidade (RentabilidadeActivity), com o layout item_registo.xml.
 * Cada linha: data e tipo, valor e capital investido, ganho, rentabilidade do período e acumulada,
 * e os botões "Editar" e "Remover".
 *
 * Os botões precisam de chamar métodos da Activity. Em vez de o adapter conhecer a Activity,
 * recebe duas AÇÕES no construtor (Consumer<String>: "uma função que recebe a data"),
 * passadas como this::editar e this::confirmarRemocao.
 */
public class RegistosAdapter extends ArrayAdapter<Desempenho.Linha> {
    Context mContext;
    int mLayout;
    Consumer<String> mAoEditar;   // chamado com a data do registo
    Consumer<String> mAoRemover;  // chamado com a data do registo

    public RegistosAdapter(
        @NonNull Context pContext,
        Consumer<String> pAoEditar,
        Consumer<String> pAoRemover
    ) {
        super(pContext, R.layout.item_registo);
        this.mContext = pContext;
        this.mLayout = R.layout.item_registo;
        this.mAoEditar = pAoEditar;
        this.mAoRemover = pAoRemover;
    }//constructor for RegistosAdapter

    @NonNull
    @Override
    public View getView(
        int pPosition,
        @Nullable View pConvertView,
        @NonNull ViewGroup pParent
    )
    {
        if (pConvertView == null) {
            LayoutInflater linf = LayoutInflater.from(mContext);
            pConvertView = linf.inflate(mLayout, pParent, false);
        }

        TextView tvData = pConvertView.findViewById(R.id.idTvData);
        TextView tvTotal = pConvertView.findViewById(R.id.idTvTotal);
        TextView tvGanho = pConvertView.findViewById(R.id.idTvGanho);
        TextView tvPeriodos = pConvertView.findViewById(R.id.idTvPeriodos);
        Button btnEditar = pConvertView.findViewById(R.id.idBtnEditar);
        Button btnRemover = pConvertView.findViewById(R.id.idBtnRemover);

        Desempenho.Linha l = getItem(pPosition);
        String data = Tempo.dataCurta(l.registo().data());
        String dataIso = l.registo().data(); // "2025-12-31", a chave do registo

        tvData.setText(mContext.getString(R.string.data_e_tipo, data, nomeTipo(mContext, l.registo().tipo())));
        tvTotal.setText(l.investido() != null
            ? mContext.getString(R.string.registo_linha_valor, Fmt.eur(l.valor()), Fmt.eur(l.investido()))
            : mContext.getString(R.string.registo_linha_valor_sem, Fmt.eur(l.valor())));

        if (l.ganho() != null) {
            tvGanho.setVisibility(View.VISIBLE);
            tvGanho.setText(mContext.getString(R.string.registo_linha_ganho,
                sinal(l.ganho()), Fmt.spct(l.ganhoPct() == null ? 0 : l.ganhoPct(), 1)));
            tvGanho.setTextColor(cor(mContext, l.ganho()));
        }
        else {
            tvGanho.setVisibility(View.GONE); // registo sem capital investido: não se sabe o ganho
        }

        tvPeriodos.setText(mContext.getString(R.string.registo_linha_rent,
            Fmt.spct(l.periodo(), 1), Fmt.spct(l.acumulada(), 1)));
        tvPeriodos.setTextColor(cor(mContext, l.acumulada()));

        // tocar na linha ou em "Editar" -> editar; "Remover" -> remover (a Activity pede confirmação)
        pConvertView.setOnClickListener(v -> mAoEditar.accept(dataIso));
        btnEditar.setContentDescription(mContext.getString(R.string.desc_editar_registo, data));
        btnEditar.setOnClickListener(v -> mAoEditar.accept(dataIso));
        btnRemover.setContentDescription(mContext.getString(R.string.desc_remover_registo, data));
        btnRemover.setOnClickListener(v -> mAoRemover.accept(dataIso));
        return pConvertView;
    }//getView

    /** Um valor com sinal explícito: "+12,00 €" ou "−12,00 €". */
    static String sinal(double pValor) {
        return (pValor < 0 ? "−" : "+") + Fmt.eur(Math.abs(pValor));
    }//sinal

    /** Verde para valores positivos, vermelho para negativos, cinzento para zero. */
    static int cor(Context pContext, double pValor) {
        return ContextCompat.getColor(pContext,
            pValor > 0 ? R.color.positivo : pValor < 0 ? R.color.negativo : R.color.apagado);
    }//cor

    /** O nome do tipo de registo (início, 31 de dezembro ou aniversário) no idioma atual. */
    static String nomeTipo(Context pContext, String pTipo) {
        switch (pTipo) {
            case "inicio": return pContext.getString(R.string.tipo_inicio);
            case "31dez": return pContext.getString(R.string.tipo_31dez);
            default: return pContext.getString(R.string.tipo_aniversario);
        }
    }//nomeTipo
}//class RegistosAdapter
