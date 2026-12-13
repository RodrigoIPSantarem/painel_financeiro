package pt.painelfinanceiro.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

import pt.painelfinanceiro.app.ui.Fmt;

/** A leitura dos números escritos pelo utilizador, em qualquer das convenções. */
public class FormatoTest {
    @Test
    public void leVirgulaOuPontoComoDecimal() {
        assertEquals(1500.5, Fmt.lerNumero("1500,5"), 0);
        assertEquals(1500.5, Fmt.lerNumero("1500.5"), 0);
        assertEquals(1500.0, Fmt.lerNumero(" 1500 "), 0);
    }

    @Test
    public void leSeparadorDeMilhares() {
        assertEquals(1500.5, Fmt.lerNumero("1.500,5"), 0);  // à portuguesa
        assertEquals(1500.5, Fmt.lerNumero("1,500.5"), 0);  // à inglesa
        assertEquals(1234567.89, Fmt.lerNumero("1 234 567,89"), 0);
    }

    @Test
    public void textoVazioOuInvalidoDaNulo() {
        assertNull(Fmt.lerNumero(""));
        assertNull(Fmt.lerNumero("   "));
        assertNull(Fmt.lerNumero("abc"));
        assertNull(Fmt.lerNumero(null));
    }

    @Test
    public void paraCampoNaoDeixaZerosInuteis() {
        assertEquals("1500", Fmt.paraCampo(1500.0));
        assertEquals("1500.5", Fmt.paraCampo(1500.5));
        assertEquals("", Fmt.paraCampo(null));
    }
}
