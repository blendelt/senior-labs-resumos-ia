package com.seniorlabs.resumos.extracao;

import java.util.Arrays;
import java.util.Map;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** Limpeza do texto bruto extraído de arquivos (quebras de linha, espaços, caracteres de controle). */
public final class TextoNormalizer {

    /** Palavra hifenizada na quebra de linha: "conheci-\nmento" -> "conhecimento". */
    private static final Pattern HIFENIZACAO = Pattern.compile("(\\p{L})-\\n(\\p{Ll})");

    /**
     * Quebra de linha no meio de uma frase (típica de PDF, que quebra cada linha da página):
     * a linha anterior termina em letra ou vírgula e a seguinte começa com letra minúscula.
     */
    private static final Pattern QUEBRA_NO_MEIO_DA_FRASE = Pattern.compile("(?<=[\\p{L},])\\n(?=\\p{Ll})");

    /** Numeração de página explícita: "Página 3 de 40", "pág. 7/40", "p. 7", "3 de 40". */
    private static final Pattern PAGINA_EXPLICITA = Pattern.compile(
            "(?iu)^[-–—\\s]*((p[áa]g(ina)?\\.?|p\\.)\\s*\\d{1,4}(\\s*(de|/)\\s*\\d{1,4})?"
                    + "|\\d{1,4}\\s+de\\s+\\d{1,4})[-–—\\s]*$"); // "3/40" sozinho pode ser fração

    /** Linha só com um número ("12", "- 12 -"): pode ser página, mas também célula de tabela. */
    private static final Pattern NUMERO_SOLTO = Pattern.compile("^[-–—\\s]*\\d{1,4}[-–—\\s]*$");

    private static final int TAMANHO_MAXIMO_CABECALHO = 100;
    /** Abaixo disso não há repetição suficiente para distinguir cabeçalho de conteúdo. */
    private static final int PAGINAS_MINIMAS_CABECALHO = 4;

    private TextoNormalizer() {
    }

    public static String normalizar(String bruto) {
        if (bruto == null) {
            return "";
        }
        String texto = limparEspacos(bruto);
        texto = HIFENIZACAO.matcher(texto).replaceAll("$1$2");
        texto = QUEBRA_NO_MEIO_DA_FRASE.matcher(texto).replaceAll(" ");
        return texto;
    }

    /**
     * Limpeza específica de PDF: remove numeração de página e cabeçalhos/rodapés, ou seja, linhas curtas
     * que se repetem em boa parte das páginas (ex.: nome do curso, "Prof. Fulano - 2026"). Deve ser
     * aplicada <b>antes</b> de {@link #normalizar(String)}, enquanto o texto ainda está linha a linha.
     *
     * @param paginas número de páginas do PDF (0 se desconhecido)
     */
    public static String removerRuidoDePdf(String bruto, int paginas) {
        if (bruto == null || bruto.isBlank()) {
            return bruto == null ? "" : bruto;
        }
        String texto = limparEspacos(bruto);
        String[] linhas = texto.split("\n", -1);

        // números soltos só são tratados como numeração de página se forem compatíveis com o total de
        // páginas; muitos números soltos indicam uma tabela, que deve ser preservada
        long numerosSoltos = Arrays.stream(linhas).filter(l -> NUMERO_SOLTO.matcher(l).matches()).count();
        boolean removerNumerosSoltos = paginas > 0 && numerosSoltos <= paginas * 2L;

        boolean removerCabecalhos = paginas >= PAGINAS_MINIMAS_CABECALHO;
        int minimoRepeticoes = Math.max(3, paginas * 2 / 3); // cabeçalho aparece em quase toda página
        Map<String, Long> ocorrencias = Arrays.stream(linhas)
                .filter(TextoNormalizer::podeSerCabecalho)
                .map(TextoNormalizer::chaveCabecalho)
                .collect(Collectors.groupingBy(Function.identity(), Collectors.counting()));

        String limpo = Arrays.stream(linhas)
                .filter(linha -> !PAGINA_EXPLICITA.matcher(linha).matches())
                .filter(linha -> !(removerNumerosSoltos && NUMERO_SOLTO.matcher(linha).matches()))
                .filter(linha -> !(removerCabecalhos && podeSerCabecalho(linha)
                        && ocorrencias.getOrDefault(chaveCabecalho(linha), 0L) >= minimoRepeticoes))
                .collect(Collectors.joining("\n"));
        return limparEspacos(limpo);
    }

    public static int contarPalavras(String texto) {
        if (texto == null || texto.isBlank()) {
            return 0;
        }
        return texto.strip().split("\\s+").length;
    }

    private static boolean podeSerCabecalho(String linha) {
        return !linha.isBlank() && linha.length() <= TAMANHO_MAXIMO_CABECALHO;
    }

    /** Ignora números (ex.: "Capítulo 2 - pág. 14") para reconhecer o mesmo cabeçalho em páginas diferentes. */
    private static String chaveCabecalho(String linha) {
        return linha.strip().toLowerCase().replaceAll("\\d+", "#");
    }

    private static String limparEspacos(String bruto) {
        return bruto
                .replace("\r\n", "\n")
                .replace('\r', '\n')
                .replace(' ', ' ') // espaço não separável
                // remove caracteres de controle, preservando \n e \t
                .replaceAll("[\\p{Cntrl}&&[^\n\t]]", "")
                .replaceAll("[ \t]+", " ")
                .replaceAll(" *\n *", "\n")
                // no máximo uma linha em branco entre parágrafos
                .replaceAll("\n{3,}", "\n\n")
                .strip();
    }
}
