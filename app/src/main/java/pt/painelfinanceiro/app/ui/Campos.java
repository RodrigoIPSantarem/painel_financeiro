package pt.painelfinanceiro.app.ui;

import android.content.Context;
import android.graphics.Typeface;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;

import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

/*
 * Campos.java
 *
 * Biblioteca de métodos estáticos (como a AmUtil do professor) para criar CAMPOS DE FORMULÁRIO NO CÓDIGO,
 * em vez de no layout XML. Usa-se quando o número de campos depende dos dados: um campo por tipo de ativo
 * (ValoresActivity, RegistoActivity) ou por fase/fundo nos diálogos (ProtocoloActivity).
 *
 * Os campos têm o mesmo aspeto dos do XML (TextInputLayout do Material com um TextInputEditText dentro).
 * Cada campo leva uma etiqueta (setTag) para se encontrar com findViewWithTag, também nos testes.
 */
final class Campos {
    /** Classe só de métodos estáticos: não se cria. */
    private Campos() {
    }//Campos

    /**
     * Um campo para números com casas decimais.
     * InputType diz ao Android que teclado mostrar (aqui, o numérico com vírgula).
     * Letra monoespaçada (todos os algarismos com a mesma largura), como os valores no resto da app.
     */
    static TextInputLayout numero(Context pContexto, String pDica, String pEtiqueta) {
        TextInputLayout caixa = criar(pContexto, pDica, pEtiqueta);
        EditText campo = caixa.getEditText();
        campo.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        campo.setTypeface(Typeface.MONOSPACE);
        return caixa;
    }//numero

    /** Um campo de texto de uma linha (nomes); a primeira letra de cada frase vem em maiúscula. */
    static TextInputLayout texto(Context pContexto, String pDica, String pEtiqueta) {
        TextInputLayout caixa = criar(pContexto, pDica, pEtiqueta);
        caixa.getEditText().setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        return caixa;
    }//texto

    /**
     * Cria a caixa (TextInputLayout, que desenha a dica e a moldura) com o campo lá dentro.
     * LayoutParams no código = layout_width / layout_height / layout_marginTop do XML.
     */
    private static TextInputLayout criar(Context pContexto, String pDica, String pEtiqueta) {
        TextInputLayout caixa = new TextInputLayout(pContexto);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(pContexto, 8);
        caixa.setLayoutParams(lp);
        caixa.setHint(pDica);

        TextInputEditText campo = new TextInputEditText(caixa.getContext());
        campo.setTag(pEtiqueta);
        campo.setMaxLines(1);
        caixa.addView(campo, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return caixa;
    }//criar

    /**
     * Converte dp em píxeis. No XML escrevemos "8dp"; no código os tamanhos são em píxeis,
     * e 1dp vale mais ou menos píxeis conforme a densidade do ecrã do telemóvel.
     */
    static int dp(Context pContexto, int pValor) {
        return Math.round(pValor * pContexto.getResources().getDisplayMetrics().density);
    }//dp

    /** Um contentor vertical com margens, para o conteúdo dos diálogos criados no código. */
    static LinearLayout coluna(Context pContexto) {
        LinearLayout ll = new LinearLayout(pContexto);
        ll.setOrientation(LinearLayout.VERTICAL);
        int lado = dp(pContexto, 24);
        ll.setPadding(lado, dp(pContexto, 8), lado, 0);
        return ll;
    }//coluna

    /** O texto de um campo, sem espaços nas pontas (trim). */
    static String ler(EditText pCampo) {
        return pCampo.getText().toString().trim();
    }//ler

    /** Corre pAcao sempre que o texto do campo muda (um TextWatcher que só usa afterTextChanged). */
    static void aoMudar(EditText pCampo, Runnable pAcao) {
        pCampo.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence pS, int pInicio, int pQuantos, int pDepois) {
                // não usado
            }//beforeTextChanged

            @Override
            public void onTextChanged(CharSequence pS, int pInicio, int pAntes, int pQuantos) {
                // não usado
            }//onTextChanged

            @Override
            public void afterTextChanged(Editable pS) {
                pAcao.run();
            }//afterTextChanged
        });
    }//aoMudar
}//Campos
