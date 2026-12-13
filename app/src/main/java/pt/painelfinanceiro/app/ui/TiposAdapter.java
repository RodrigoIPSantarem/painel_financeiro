// TiposAdapter.java
package pt.painelfinanceiro.app.ui;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.materialswitch.MaterialSwitch;

import java.util.function.BiConsumer;
import java.util.function.Consumer;

import pt.painelfinanceiro.app.R;

/*
 * TiposAdapter.java
 *
 * O "intermediário" da lista de tipos de ativo do ecrã "Tipos de ativo e definições" (layout item_tipo_ativo.xml).
 * Cada linha: a cor do tipo, o nome, a meta na fase em uso, um interruptor (mostrar/esconder) e "Editar".
 */
public class TiposAdapter extends ArrayAdapter<TiposAdapter.Tipo> {
    /**
     * Um tipo de ativo como aparece na lista. "record" (Java 16+): uma classe só de dados,
     * com construtor, getters (id(), nome(), ...), equals e toString feitos automaticamente.
     * nome = o nome guardado (os de fábrica aparecem traduzidos); meta = fração (0.15 = 15%);
     * criado = verdadeiro se foi criado pelo utilizador.
     */
    public record Tipo(String id, String nome, double meta, boolean visivel, boolean criado) {
    }//record Tipo

    Context mContext;
    int mLayout;
    String mFase;                                  // a fase de idade em uso (aparece no texto da meta)
    BiConsumer<String, Boolean> mAoMudarVisivel;   // chamado com (id do tipo, passa a visível?)
    Consumer<String> mAoEditar;                    // chamado com o id do tipo a editar

    public TiposAdapter(
        @NonNull Context pContext,
        String pFase,
        BiConsumer<String, Boolean> pAoMudarVisivel,
        Consumer<String> pAoEditar
    ) {
        super(pContext, R.layout.item_tipo_ativo);
        this.mContext = pContext;
        this.mLayout = R.layout.item_tipo_ativo;
        this.mFase = pFase;
        this.mAoMudarVisivel = pAoMudarVisivel;
        this.mAoEditar = pAoEditar;
    }//constructor for TiposAdapter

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

        View vCor = pConvertView.findViewById(R.id.idCor);
        TextView tvNome = pConvertView.findViewById(R.id.idTvNome);
        TextView tvDetalhe = pConvertView.findViewById(R.id.idTvDetalhe);
        MaterialSwitch swVisivel = pConvertView.findViewById(R.id.idSwVisivel);
        View btnEditar = pConvertView.findViewById(R.id.idBtnEditar);

        Tipo t = getItem(pPosition);
        String nome = Rotulos.pilar(mContext, t.id(), t.nome());

        vCor.setBackgroundColor(Cores.pilar(mContext, t.id()));
        tvNome.setText(nome);
        // "Meta na fase 23-30: 15% · criado por si · escondido"
        StringBuilder detalhe = new StringBuilder(mContext.getString(R.string.tipo_detalhe, mFase, Fmt.pctAuto(t.meta())));
        if (t.criado()) detalhe.append(" · ").append(mContext.getString(R.string.tipo_criado));
        if (!t.visivel()) detalhe.append(" · ").append(mContext.getString(R.string.tipo_oculto));
        tvDetalhe.setText(detalhe);

        // CUIDADO com linhas reaproveitadas: tiramos o listener antigo ANTES de pôr o estado,
        // senão setChecked avisava o listener de outra linha e escondia o tipo errado
        swVisivel.setOnCheckedChangeListener(null);
        swVisivel.setChecked(t.visivel());
        swVisivel.setContentDescription(mContext.getString(R.string.desc_visivel, nome));
        swVisivel.setOnCheckedChangeListener((botao, bMarcado) -> mAoMudarVisivel.accept(t.id(), bMarcado));

        btnEditar.setContentDescription(mContext.getString(R.string.desc_editar, nome));
        btnEditar.setOnClickListener(v -> mAoEditar.accept(t.id()));
        return pConvertView;
    }//getView
}//class TiposAdapter
