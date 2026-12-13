// MesesRegistadosAdapter.java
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
import pt.painelfinanceiro.app.domain.Plano;

/*
 * MesesRegistadosAdapter.java
 *
 * O "intermediário" da lista "Meses registados" no fundo do ecrã Este mês (layout item_historico.xml).
 * Cada linha: o mês, quanto recebeu e quanto investiu, e o botão "Abrir" (muda o ecrã para esse mês).
 * O mês que já está aberto no ecrã não mostra o botão.
 */
public class MesesRegistadosAdapter extends ArrayAdapter<Plano.Historico> {
    Context mContext;
    int mLayout;
    Consumer<String> mAoAbrir;  // chamado com a chave do mês ("2026-11")
    String mChaveAberta = "";   // o mês que está aberto no ecrã

    public MesesRegistadosAdapter(@NonNull Context pContext, Consumer<String> pAoAbrir) {
        super(pContext, R.layout.item_historico);
        this.mContext = pContext;
        this.mLayout = R.layout.item_historico;
        this.mAoAbrir = pAoAbrir;
    }//constructor for MesesRegistadosAdapter

    /** Diz qual é o mês aberto no ecrã, para essa linha não ter o botão "Abrir". */
    public void definirChaveAberta(String pChave) {
        mChaveAberta = pChave;
    }//definirChaveAberta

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

        TextView tvRotulo = pConvertView.findViewById(R.id.idTvRotulo);
        TextView tvDetalhe = pConvertView.findViewById(R.id.idTvDetalhe);
        Button btnAbrir = pConvertView.findViewById(R.id.idBtnAbrir);

        Plano.Historico m = getItem(pPosition);

        tvRotulo.setText(m.rotulo());
        tvDetalhe.setText(m.investido() != null
            ? mContext.getString(R.string.recebeu_investiu, Fmt.eur(m.receita()), Fmt.eur(m.investido()))
            : mContext.getString(R.string.recebeu_por_registar, Fmt.eur(m.receita())));

        boolean bEOAberto = m.chave().equals(mChaveAberta);
        btnAbrir.setVisibility(bEOAberto ? View.GONE : View.VISIBLE);
        btnAbrir.setContentDescription(mContext.getString(R.string.desc_abrir_mes, m.rotulo()));
        btnAbrir.setOnClickListener(v -> mAoAbrir.accept(m.chave()));
        return pConvertView;
    }//getView
}//class MesesRegistadosAdapter
