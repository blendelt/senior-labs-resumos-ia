package com.seniorlabs.resumos.ia;

import com.seniorlabs.resumos.resumo.TagNormalizer;

import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Separa o texto devolvido pela IA em conteúdo do resumo + tags sugeridas
 * (a partir da linha "TAGS: a, b, c" pedida no prompt). Tolerante a variações
 * comuns do modelo, como "**Tags:**" ou "Palavras-chave:".
 */
public final class RespostaResumoParser {

    private static final Pattern LINHA_TAGS = Pattern.compile(
            "(?im)^[ \\t>*_-]*(tags|palavras-chave)[ \\t*_]*:[ \\t*_]*(.*)$");

    private RespostaResumoParser() {
    }

    public static ResumoGerado ler(String resposta) {
        if (resposta == null || resposta.isBlank()) {
            return new ResumoGerado("", List.of());
        }
        // o prompt pede as tags na primeira linha; se o modelo as colocar no fim, vale a última ocorrência
        Matcher matcher = LINHA_TAGS.matcher(resposta);
        int inicioUltima = -1;
        int fimUltima = -1;
        String tagsBrutas = null;
        while (matcher.find()) {
            inicioUltima = matcher.start();
            fimUltima = matcher.end();
            tagsBrutas = matcher.group(2);
            if (resposta.substring(0, matcher.start()).isBlank()) {
                break; // tags na primeira linha: não procura mais
            }
        }
        if (tagsBrutas == null) {
            return new ResumoGerado(resposta.strip(), List.of());
        }
        String conteudo = (resposta.substring(0, inicioUltima) + resposta.substring(fimUltima)).strip();
        List<String> tags = List.copyOf(TagNormalizer.normalizar(
                Arrays.stream(tagsBrutas.split("[,;]"))
                        .map(t -> t.replaceAll("[*_`.]", ""))
                        .toList()));
        return new ResumoGerado(conteudo, tags);
    }

    public record ResumoGerado(String conteudo, List<String> tags) {
    }
}
