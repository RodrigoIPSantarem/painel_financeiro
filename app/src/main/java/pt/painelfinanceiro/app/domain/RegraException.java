package pt.painelfinanceiro.app.domain;

import androidx.annotation.StringRes;

import java.util.Arrays;

/*
 * RegraException.java
 *
 * A exceção lançada quando o utilizador tenta algo que as regras não permitem
 * (por exemplo, "as metas da fase têm de somar 100%" ou "já existe um registo nessa data").
 *
 * Não guarda o texto da mensagem, guarda o ID do texto no strings.xml (R.string....) e os argumentos.
 * Assim o domain não depende do idioma: é o repositório (PainelRepository.texto) que monta a mensagem
 * em português ou em inglês, conforme o idioma da app.
 * extends RuntimeException: não obriga a escrever "throws" em todos os métodos.
 */
public class RegraException extends RuntimeException {
    private final int recurso;
    private final Object[] args;

    /**
     * @param recurso identificador do texto da mensagem (R.string...)
     * @param args valores a pôr nos marcadores do texto (%1$s...)
     */
    public RegraException(@StringRes int recurso, Object... args) {
        super("recurso " + recurso + (args.length == 0 ? "" : " " + Arrays.toString(args)));
        this.recurso = recurso;
        this.args = args;
    }//RegraException

    /** O identificador do texto da mensagem. */
    @StringRes
    public int recurso() {
        return recurso;
    }//recurso

    /** Os valores dos marcadores do texto (uma cópia, para ninguém os alterar). */
    public Object[] args() {
        return args.clone();
    }//args
}//RegraException
