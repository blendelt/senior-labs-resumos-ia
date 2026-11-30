package com.seniorlabs.resumos.ia;

import java.time.Clock;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Rate limit simples em memória (janela fixa por chave, ex.: IP do cliente).
 * Suficiente para uma instância única; com várias instâncias, o próximo passo seria Redis/Bucket4j.
 */
public class LimitadorJanelaFixa {

    private static final int LIMPAR_ACIMA_DE = 10_000;

    private final int limite;
    private final long janelaMs;
    private final Clock clock;
    private final Map<String, Janela> janelas = new ConcurrentHashMap<>();

    public LimitadorJanelaFixa(int limite, Duration janela, Clock clock) {
        if (limite <= 0) {
            throw new IllegalArgumentException("limite deve ser positivo");
        }
        this.limite = limite;
        this.janelaMs = janela.toMillis();
        this.clock = clock;
    }

    /**
     * Registra uma tentativa.
     *
     * @return 0 se permitida; caso contrário, os segundos até a janela liberar
     */
    public long tentarConsumir(String chave) {
        long agora = clock.millis();
        if (janelas.size() > LIMPAR_ACIMA_DE) {
            janelas.values().removeIf(j -> agora - j.inicioMs() >= janelaMs);
        }
        Janela janela = janelas.compute(chave, (k, atual) ->
                atual == null || agora - atual.inicioMs() >= janelaMs ? new Janela(agora, new AtomicInteger()) : atual);
        if (janela.contador().incrementAndGet() <= limite) {
            return 0;
        }
        long restanteMs = janela.inicioMs() + janelaMs - agora;
        return Math.max(1, (restanteMs + 999) / 1000);
    }

    private record Janela(long inicioMs, AtomicInteger contador) {
    }
}
