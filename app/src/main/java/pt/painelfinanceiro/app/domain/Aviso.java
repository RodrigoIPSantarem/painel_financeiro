package pt.painelfinanceiro.app.domain;

import androidx.annotation.StringRes;

/*
 * Aviso.java
 *
 * Um aviso que o plano do mês quer mostrar ("Não tem fundo de emergência", "Os seus valores estão
 * desatualizados"...). Tal como a RegraException, NÃO guarda o texto: guarda o ID do texto no strings.xml
 * (@StringRes) e os argumentos, para o ecrã o mostrar no idioma do utilizador.
 * abrirValores = verdadeiro se o aviso deve levar ao ecrã "Os meus valores" quando se toca nele.
 * "record": classe só de dados (Java 16+), com construtor e getters automáticos.
 */
public record Aviso(@StringRes int recurso, boolean abrirValores, Object... args) {
}//Aviso
