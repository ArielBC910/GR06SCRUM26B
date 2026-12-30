package ec.edu.epn.pomora;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;

/** Reloj en UTC que solo avanza cuando la prueba lo indica. */
public class RelojControlable extends Clock {

    public static final LocalDateTime INICIO = LocalDateTime.of(2027, 1, 4, 15, 0);

    private volatile Instant actual = INICIO.toInstant(ZoneOffset.UTC);

    public void reiniciar() {
        actual = INICIO.toInstant(ZoneOffset.UTC);
    }

    public void avanzar(Duration tiempo) {
        actual = actual.plus(tiempo);
    }

    @Override
    public Instant instant() {
        return actual;
    }

    @Override
    public ZoneId getZone() {
        return ZoneOffset.UTC;
    }

    @Override
    public Clock withZone(ZoneId zona) {
        return Clock.fixed(actual, zona);
    }
}
