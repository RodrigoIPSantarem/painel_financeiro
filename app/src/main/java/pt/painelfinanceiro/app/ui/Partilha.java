package pt.painelfinanceiro.app.ui;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;

import pt.painelfinanceiro.app.R;
import pt.painelfinanceiro.app.domain.Plano;

/*
 * Partilha.java
 *
 * "Partilhar resumo do mês" (menu do ecrã Este mês), com um INTENT IMPLÍCITO (matéria das aulas):
 * não dizemos QUE app abrir, dizemos a AÇÃO (ACTION_SEND, "enviar") e o tipo de dados (texto).
 * O Android procura as apps que sabem fazer isso (WhatsApp, Gmail, Notas...) e, como há várias,
 * mostra um "chooser" (Intent.createChooser), como dizem os slides de generalidades.
 */
final class Partilha {
    /** Classe só de métodos estáticos: não se cria. */
    private Partilha() {
    }//Partilha

    /** O texto a partilhar: o mês, a receita, quanto investir e quanto vai para cada tipo de ativo. */
    static String resumo(Context pContexto, Plano pPlano) {
        StringBuilder sb = new StringBuilder(); // juntar texto aos bocados sem criar muitas Strings
        sb.append(pContexto.getString(R.string.partilha_titulo, pPlano.mes().rotulo())).append('\n');
        sb.append(pContexto.getString(R.string.partilha_receita, Fmt.eur(pPlano.receita()))).append('\n');
        sb.append(pContexto.getString(R.string.partilha_investir, Fmt.eur(pPlano.investir())));
        for (Plano.DestinoPlano d : pPlano.destinos()) {
            if (d.aporte() > 0) {
                sb.append('\n').append(pContexto.getString(R.string.partilha_destino,
                    Rotulos.pilar(pContexto, d.id(), d.nome()), Fmt.eur(d.aporte())));
            }
        }
        return sb.toString();
    }//resumo

    /**
     * Abre o seletor de apps com o texto. Devolve false se não houver nenhuma app que receba texto
     * (startActivity lança ActivityNotFoundException; apanhamo-la para a app não ir abaixo).
     */
    static boolean enviar(Activity pActivity, String pTexto) {
        Intent intentEnviar = new Intent(Intent.ACTION_SEND);
        intentEnviar.setType("text/plain");               // o tipo dos dados (MIME)
        intentEnviar.putExtra(Intent.EXTRA_TEXT, pTexto);  // os dados vão num extra
        try {
            pActivity.startActivity(Intent.createChooser(intentEnviar, pActivity.getString(R.string.partilhar_com)));
            return true;
        }
        catch (ActivityNotFoundException e) {
            return false;
        }
    }//enviar
}//Partilha
