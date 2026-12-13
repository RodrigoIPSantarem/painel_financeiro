package pt.painelfinanceiro.app.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import java.util.ArrayList;
import java.util.List;

import pt.painelfinanceiro.app.R;

/*
 * GraficoBarrasView.java
 *
 * Uma VIEW PERSONALIZADA: em vez de usar uma biblioteca de gráficos, desenhamos nós o gráfico.
 * Funciona como qualquer View (TextView, Button...): está no layout conteudo_rentabilidade.xml
 * com o nome completo da classe, e o Android chama onDraw(Canvas) sempre que a tem de desenhar.
 *
 * Para cada registo de rentabilidade: uma barra cinzenta (capital investido) e uma verde (valor),
 * com a data por baixo. A altura das barras é proporcional ao maior valor.
 *
 * Paint = "pincel" (cor, espessura, tamanho do texto); Canvas = "tela" onde se desenha;
 * RectF = retângulo com coordenadas em float (esquerda, topo, direita, base).
 * No Canvas, o y cresce para BAIXO: o topo do ecrã é y = 0.
 */
public class GraficoBarrasView extends View {

    /** Um grupo de barras: rótulo por baixo, capital investido (pode faltar em registos antigos) e valor. */
    public record Barra(String rotulo, Double investido, double valor) {
    }//record Barra

    final List<Barra> mBarras = new ArrayList<>();
    // os pincéis criam-se uma vez (aqui) e não dentro do onDraw, que corre muitas vezes
    final Paint mPincelInvestido = new Paint(Paint.ANTI_ALIAS_FLAG); // ANTI_ALIAS: bordas suaves
    final Paint mPincelValor = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Paint mPincelTexto = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Paint mPincelEixo = new Paint(Paint.ANTI_ALIAS_FLAG);
    final RectF mRet = new RectF();

    /** Construtor chamado quando o layout XML cria a View: prepara as cores e o tamanho do texto. */
    public GraficoBarrasView(Context pContext, @Nullable AttributeSet pAttrs) {
        super(pContext, pAttrs);
        mPincelInvestido.setColor(ContextCompat.getColor(pContext, R.color.pilar_reserva));
        mPincelValor.setColor(ContextCompat.getColor(pContext, R.color.primaria));
        mPincelTexto.setColor(ContextCompat.getColor(pContext, R.color.apagado));
        // 11sp convertidos em píxeis (sp respeita o tamanho de letra escolhido pelo utilizador no telemóvel)
        mPincelTexto.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 11, getResources().getDisplayMetrics()));
        mPincelTexto.setTextAlign(Paint.Align.CENTER);
        mPincelEixo.setColor(ContextCompat.getColor(pContext, R.color.linha));
        mPincelEixo.setStrokeWidth(2f);
    }//GraficoBarrasView

    /** Define as barras a desenhar; invalidate() pede ao Android para chamar onDraw outra vez. */
    public void setBarras(List<Barra> pNovas) {
        mBarras.clear();
        mBarras.addAll(pNovas);
        invalidate();
    }//setBarras

    /** Uma cópia das barras atuais (usado nos testes). */
    public List<Barra> getBarras() {
        return new ArrayList<>(mBarras);
    }//getBarras

    /** Desenha o eixo e, para cada registo, a barra do capital investido, a barra do valor e o rótulo. */
    @Override
    protected void onDraw(Canvas pCanvas) {
        super.onDraw(pCanvas);
        if (mBarras.isEmpty()) return;

        // medidas da área de desenho (em píxeis)
        float dp = getResources().getDisplayMetrics().density;
        float alturaTexto = mPincelTexto.getTextSize() * 1.6f;
        float base = getHeight() - getPaddingBottom() - alturaTexto; // linha do eixo
        float topo = getPaddingTop() + 4 * dp;
        float esquerda = getPaddingLeft();
        float largura = getWidth() - getPaddingLeft() - getPaddingRight();

        // escala: o maior valor (investido ou valor) ocupa a altura toda
        double maximo = 0;
        for (Barra b : mBarras) {
            maximo = Math.max(maximo, b.valor());
            if (b.investido() != null) maximo = Math.max(maximo, b.investido());
        }
        if (maximo <= 0) maximo = 1; // evita dividir por zero

        float larguraGrupo = largura / mBarras.size();
        float larguraBarra = Math.min(28 * dp, larguraGrupo * 0.32f);
        pCanvas.drawLine(esquerda, base, esquerda + largura, base, mPincelEixo);

        for (int i = 0; i < mBarras.size(); i++) {
            Barra b = mBarras.get(i);
            float centro = esquerda + larguraGrupo * i + larguraGrupo / 2;

            // barra da esquerda: capital investido
            if (b.investido() != null) {
                float altura = (float) (b.investido() / maximo) * (base - topo);
                mRet.set(centro - larguraBarra - 2 * dp, base - altura, centro - 2 * dp, base);
                pCanvas.drawRoundRect(mRet, 4 * dp, 4 * dp, mPincelInvestido);
            }
            // barra da direita: valor
            float altura = (float) (b.valor() / maximo) * (base - topo);
            mRet.set(centro + 2 * dp, base - altura, centro + larguraBarra + 2 * dp, base);
            pCanvas.drawRoundRect(mRet, 4 * dp, 4 * dp, mPincelValor);

            // rótulo por baixo do eixo
            pCanvas.drawText(b.rotulo(), centro, base + mPincelTexto.getTextSize() * 1.3f, mPincelTexto);
        }
    }//onDraw
}//GraficoBarrasView
