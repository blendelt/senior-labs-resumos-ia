package com.seniorlabs.resumos.ia;

/**
 * Porta de saída para o provedor de LLM. O restante do sistema depende apenas desta interface,
 * o que permite testar sem chamar a API real e trocar de provedor sem mexer nas regras.
 */
public interface ContentGeneratorClient {

    RespostaIa completar(String prompt, int maxTokens);

    record RespostaIa(String texto, int promptTokens, int replyTokens) {
    }
}
