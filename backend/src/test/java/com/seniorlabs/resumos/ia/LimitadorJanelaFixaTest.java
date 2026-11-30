package com.seniorlabs.resumos.ia;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

class LimitadorJanelaFixaTest {

    private final RelogioAjustavel relogio = new RelogioAjustavel();
    private final LimitadorJanelaFixa limitador = new LimitadorJanelaFixa(2, Duration.ofMinutes(1), relogio);

    @Test
    void permiteAteOLimiteEBloqueiaDepois() {
        assertThat(limitador.tentarConsumir("ip-1")).isZero();
        assertThat(limitador.tentarConsumir("ip-1")).isZero();
        assertThat(limitador.tentarConsumir("ip-1")).isEqualTo(60);
    }

    @Test
    void chavesDiferentesTemCotasIndependentes() {
        limitador.tentarConsumir("ip-1");
        limitador.tentarConsumir("ip-1");

        assertThat(limitador.tentarConsumir("ip-2")).isZero();
    }

    @Test
    void liberaQuandoAJanelaExpira() {
        limitador.tentarConsumir("ip-1");
        limitador.tentarConsumir("ip-1");
        relogio.avancar(Duration.ofSeconds(45));
        assertThat(limitador.tentarConsumir("ip-1")).isEqualTo(15);

        relogio.avancar(Duration.ofSeconds(15));
        assertThat(limitador.tentarConsumir("ip-1")).isZero();
    }

    /** Relógio controlado pelo teste. */
    static final class RelogioAjustavel extends Clock {
        private Instant agora = Instant.parse("2026-01-01T10:00:00Z");

        void avancar(Duration duracao) {
            agora = agora.plus(duracao);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return agora;
        }
    }
}
