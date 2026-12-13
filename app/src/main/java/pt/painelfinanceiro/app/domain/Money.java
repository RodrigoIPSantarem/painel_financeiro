package pt.painelfinanceiro.app.domain;

/*
 * Money.java
 *
 * Arredondamento de dinheiro a 2 casas decimais.
 * Porquê? Os double não guardam todos os números decimais exatamente (0.1 + 0.2 = 0.30000000000000004).
 * Arredondamos sempre que se guarda um valor em euros, para não acumular estes "restos" ao longo dos anos.
 */
public final class Money {
    /** Classe só de métodos estáticos: não se cria. */
    private Money() {
    }//Money

    /** Arredonda a 2 casas (meio para cima), tolerando ruído de vírgula flutuante. */
    public static double arredondar(double valor) {
        return Math.signum(valor) * (Math.round((Math.abs(valor) + 1e-9) * 100.0) / 100.0);
    }//arredondar
}//Money
