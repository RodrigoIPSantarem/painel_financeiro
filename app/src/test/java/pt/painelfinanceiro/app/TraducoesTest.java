package pt.painelfinanceiro.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import java.io.File;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.xml.parsers.DocumentBuilderFactory;

/**
 * Garante que o inglês (values-en) não deixa nenhum texto por traduzir e usa os mesmos marcadores
 * (%1$s, %2$d...) que o português (values), que é o idioma por omissão.
 */
public class TraducoesTest {
    private static final Pattern MARCADOR = Pattern.compile("%(\\d+)\\$[sd]");

    private static Map<String, String> ler(String caminho) throws Exception {
        File f = new File(caminho);
        assertTrue("não existe: " + f.getAbsolutePath(), f.exists());
        NodeList nos = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(f).getElementsByTagName("string");
        Map<String, String> m = new TreeMap<>();
        for (int i = 0; i < nos.getLength(); i++) {
            Element e = (Element) nos.item(i);
            m.put(e.getAttribute("name"), e.getTextContent());
        }
        return m;
    }

    private static String marcadores(String texto) {
        StringBuilder s = new StringBuilder();
        Matcher m = MARCADOR.matcher(texto);
        while (m.find()) s.append(m.group()).append(' ');
        return s.toString().trim();
    }

    @Test
    public void inglesTemOsMesmosTextosQuePortugues() throws Exception {
        Map<String, String> pt = ler("src/main/res/values/strings.xml");
        Map<String, String> en = ler("src/main/res/values-en/strings.xml");
        assertEquals("textos que existem num idioma e não no outro", pt.keySet(), en.keySet());
    }

    @Test
    public void inglesUsaOsMesmosMarcadores() throws Exception {
        Map<String, String> pt = ler("src/main/res/values/strings.xml");
        Map<String, String> en = ler("src/main/res/values-en/strings.xml");
        for (String nome : pt.keySet()) {
            // ordem diferente é permitida (%2$s antes de %1$s), por isso comparam-se ordenados
            String a = java.util.Arrays.stream(marcadores(pt.get(nome)).split(" ")).sorted().reduce("", String::concat);
            String b = java.util.Arrays.stream(marcadores(en.get(nome)).split(" ")).sorted().reduce("", String::concat);
            assertEquals("marcadores diferentes em " + nome, a, b);
        }
    }

    @Test
    public void inglesNaoEPortuguesCopiado() throws Exception {
        Map<String, String> pt = ler("src/main/res/values/strings.xml");
        Map<String, String> en = ler("src/main/res/values-en/strings.xml");
        // Algumas palavras são iguais nos dois idiomas; o resto não pode ser idêntico.
        java.util.Set<String> iguaisPermitidos = java.util.Set.of("pilar_etfs", "tipo_inicio", "zona_x", "ganho_valor",
                "partilha_destino", "registo_periodos", "desc_abrir_mes", "pilar_cripto", "total_valor", "idioma_pt", "idioma_en",
                "ano_anterior_botao", "ano_seguinte_botao", "campo_valor",
                "nome_e_percentagem", "aviso_e_ligacao", "data_e_tipo");
        for (String nome : pt.keySet()) {
            if (iguaisPermitidos.contains(nome)) continue;
            if (pt.get(nome).equals(en.get(nome))) throw new AssertionError("sem tradução: " + nome);
        }
    }
}
