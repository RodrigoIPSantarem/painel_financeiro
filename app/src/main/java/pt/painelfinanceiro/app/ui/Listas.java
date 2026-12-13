package pt.painelfinanceiro.app.ui;

import android.widget.BaseAdapter;
import android.widget.LinearLayout;

/*
 * Listas.java
 *
 * Porque é que alguns ecrãs NÃO usam ListView?
 * Os ecrãs "Este mês", "Rentabilidade" e "Tipos de ativo" já estão dentro de uma ScrollView
 * (o ecrã inteiro desliza). Uma ListView dentro de uma ScrollView não funciona bem: as duas querem
 * deslizar e a ListView só mostra uma ou duas linhas.
 *
 * Solução: usamos o MESMO adapter (o "intermediário" do trio), mas em vez de o dar a uma ListView,
 * pedimos-lhe as linhas uma a uma (getView) e pomo-las num LinearLayout vertical.
 * Como as listas destes ecrãs são curtas (no máximo uns 10 a 20 itens), não se perde nada.
 * O ecrã Histórico, que pode ter centenas de linhas, usa uma ListView a sério.
 */
final class Listas {
    /** Classe só de métodos estáticos: não se cria. */
    private Listas() {
    }//Listas

    /** Apaga o que o pContentor tinha e acrescenta-lhe uma linha por cada item do pAdapter. */
    static void preencher(LinearLayout pContentor, BaseAdapter pAdapter) {
        pContentor.removeAllViews();
        for (int i = 0; i < pAdapter.getCount(); i++) {
            // convertView null: não há linha para reaproveitar, o adapter cria uma nova
            pContentor.addView(pAdapter.getView(i, null, pContentor));
        }
    }//preencher
}//Listas
