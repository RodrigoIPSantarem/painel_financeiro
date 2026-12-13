// FasesAdapter.java
package pt.painelfinanceiro.app.ui;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import java.util.function.Consumer;

import pt.painelfinanceiro.app.R;

/*
 * FasesAdapter.java
 *
 * O "intermediário" da lista de fases de idade do ecrã "Tipos de ativo e definições" (layout item_fase.xml).
 * Cada linha: o nome da fase, as metas em texto, a soma (verde se der 100%, vermelho se não),
 * "Editar" e "Apagar". A fase em uso (e a última que resta) não se pode apagar: o botão desaparece.
 */
public class FasesAdapter extends ArrayAdapter<FasesAdapter.Fase> {
    /**
     * Uma fase como aparece na lista.
     * metas = já em texto ("ETFs Core 50% · Cripto 5%"); soma = fração (1 = 100%);
     * emUso = verdadeiro se é a fase escolhida em "Os meus valores".
     */
    public record Fase(String nome, String metas, double soma, boolean emUso) {
    }//record Fase

    Context mContext;
    int mLayout;
    Consumer<String> mAoEditar; // chamado com o nome da fase
    Consumer<String> mAoApagar; // chamado com o nome da fase

    public FasesAdapter(@NonNull Context pContext, Consumer<String> pAoEditar, Consumer<String> pAoApagar) {
        super(pContext, R.layout.item_fase);
        this.mContext = pContext;
        this.mLayout = R.layout.item_fase;
        this.mAoEditar = pAoEditar;
        this.mAoApagar = pAoApagar;
    }//constructor for FasesAdapter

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

        TextView tvNome = pConvertView.findViewById(R.id.idTvNome);
        TextView tvDetalhe = pConvertView.findViewById(R.id.idTvDetalhe);
        TextView tvSoma = pConvertView.findViewById(R.id.idTvSoma);
        View btnEditar = pConvertView.findViewById(R.id.idBtnEditar);
        View btnApagar = pConvertView.findViewById(R.id.idBtnApagar);

        Fase f = getItem(pPosition);

        tvNome.setText(f.emUso() ? mContext.getString(R.string.fase_em_uso, f.nome()) : f.nome());
        tvDetalhe.setText(f.metas());

        // 1e-6: com números decimais, 0.1 + 0.2 não dá exatamente 0.3; comparamos com uma pequena tolerância
        boolean bCerta = Math.abs(f.soma() - 1) < 1e-6;
        tvSoma.setText(mContext.getString(R.string.fase_soma, Fmt.pctAuto(f.soma())));
        tvSoma.setTextColor(ContextCompat.getColor(mContext, bCerta ? R.color.positivo : R.color.negativo));

        btnEditar.setContentDescription(mContext.getString(R.string.desc_editar, f.nome()));
        btnEditar.setOnClickListener(v -> mAoEditar.accept(f.nome()));

        boolean bPodeApagar = !f.emUso() && getCount() > 1;
        btnApagar.setVisibility(bPodeApagar ? View.VISIBLE : View.GONE);
        btnApagar.setContentDescription(mContext.getString(R.string.desc_apagar, f.nome()));
        btnApagar.setOnClickListener(v -> mAoApagar.accept(f.nome()));
        return pConvertView;
    }//getView
}//class FasesAdapter
