// DestinosAdapter.java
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

import com.google.android.material.progressindicator.LinearProgressIndicator;

import java.util.stream.Collectors;

import pt.painelfinanceiro.app.R;
import pt.painelfinanceiro.app.domain.Plano;

/*
 * DestinosAdapter.java
 *
 * O "intermediário" do trio da lista do cartão "Onde investir" (ecrã Este mês):
 * transforma cada DestinoPlano (um tipo de ativo e quanto investir nele) numa linha desenhada
 * com o layout item_destino.xml. Feito como o MyAdapterForLogEntry do professor (FavCaller):
 * extends ArrayAdapter<T>, guarda o contexto e o layout, e redefine getView.
 */
public class DestinosAdapter extends ArrayAdapter<Plano.DestinoPlano> {
    Context mContext;
    int mLayout;

    public DestinosAdapter(@NonNull Context pContext) {
        super(pContext, R.layout.item_destino);
        this.mContext = pContext;
        this.mLayout = R.layout.item_destino;
    }//constructor for DestinosAdapter

    /**
     * Desenha a linha da posição pPosition: nome, aporte sugerido, barra com o peso real
     * (cheia aos 60%), meta, e se está abaixo/perto/acima da meta (ou se já foi investido);
     * nos ETFs, também a divisão pelos fundos.
     * convertView: uma linha antiga que o Android nos dá para REAPROVEITAR (poupa memória);
     * se vier null, criamos uma nova com o LayoutInflater.
     */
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

        // bindings da linha
        TextView tvNome = pConvertView.findViewById(R.id.idTvNome);
        TextView tvAporte = pConvertView.findViewById(R.id.idTvAporte);
        LinearProgressIndicator pbBarra = pConvertView.findViewById(R.id.idBarra);
        TextView tvDetalhe = pConvertView.findViewById(R.id.idTvDetalhe);
        TextView tvEstado = pConvertView.findViewById(R.id.idTvEstado);
        TextView tvPie = pConvertView.findViewById(R.id.idTvPie);

        // os dados desta posição
        Plano.DestinoPlano d = getItem(pPosition);

        tvNome.setText(Rotulos.pilar(mContext, d.id(), d.nome()));
        tvAporte.setText(Fmt.eur(d.aporte()));
        pbBarra.setIndicatorColor(Cores.pilar(mContext, d.id()));
        // a barra enche-se até 100 quando o peso real chega a 60% do portefólio
        pbBarra.setProgress((int) Math.round(Math.min(1.0, d.real() / 0.6) * 100));
        tvDetalhe.setText(mContext.getString(R.string.tem_meta,
            Fmt.eur(d.atual()), Fmt.pct(d.real(), 0), Fmt.pct(d.meta(), 0)));

        // estado: "Já investido" / "Abaixo da meta" / "Perto da meta" / "Acima da meta"
        int texto;
        int cor;
        if (d.feito()) {
            texto = R.string.destino_feito;
            cor = R.color.positivo;
        }
        else {
            switch (d.estado()) {
                case "abaixo": texto = R.string.estado_abaixo; cor = R.color.estado_abaixo; break;
                case "acima": texto = R.string.estado_acima; cor = R.color.estado_acima; break;
                default: texto = R.string.estado_perto; cor = R.color.apagado; break;
            }
        }
        tvEstado.setText(texto);
        tvEstado.setTextColor(ContextCompat.getColor(mContext, cor));

        // divisão dos ETFs pelos fundos ("ETF-A 180,00 €   ETF-B 120,00 €"), só nos ETFs
        boolean bTemPie = d.pieCore() != null && !d.pieCore().isEmpty();
        if (bTemPie) {
            tvPie.setVisibility(View.VISIBLE);
            tvPie.setText(d.pieCore().stream()
                .map(p -> p.ticker() + " " + Fmt.eur(p.valor()))
                .collect(Collectors.joining("   ")));
        }
        else {
            tvPie.setVisibility(View.GONE);
        }
        return pConvertView;
    }//getView
}//class DestinosAdapter
