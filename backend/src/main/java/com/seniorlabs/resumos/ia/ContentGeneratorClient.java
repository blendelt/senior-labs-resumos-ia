package com.seniorlabs.resumos.ia;

/**
 * Porta de saída para o provedor de LLM. O restante do sistema depende apenas desta interface,
 * o que permite testar sem chamar a API real e trocar de provedor sem mexer nas regras.
 */
public interface ContentGeneratorClient {

    /**
     * Envia um prompt e devolve o texto gerado.
     *
     * @throws com.seniorlabs.resumos.shared.error.IaTimeoutException     se o provedor não responder a tempo
     * @throws com.seniorlabs.resumos.shared.error.IaIndisponivelException para demais falhas de comunicação
     */
    RespostaIa completar(String prompt, int maxTokens);

    record RespostaIa(String texto, int promptTokens, int replyTokens) {
    }
}
