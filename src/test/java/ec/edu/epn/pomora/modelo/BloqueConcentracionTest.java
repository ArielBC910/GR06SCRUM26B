package ec.edu.epn.pomora.modelo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.test.util.ReflectionTestUtils;

class BloqueConcentracionTest {

    private static final LocalDateTime INICIO = LocalDateTime.of(2027, 1, 4, 15, 0);

    private final SesionEstudio sesion = new SesionEstudio(UUID.randomUUID(), INICIO);
    private final BloqueConcentracion bloque = sesion.iniciarBloque(INICIO);

    @Test
    void given_sesion_activa_when_inicia_bloque_then_queda_en_curso_con_25_minutos_y_relacionado() {
        assertThat(bloque.getEstado()).isEqualTo(EstadoBloque.EN_CURSO);
        assertThat(bloque.getDuracionMinutos()).isEqualTo(25);
        assertThat(bloque.getFechaInicioBloque()).isEqualTo(INICIO);
        assertThat(bloque.getFechaFinalizacionBloque()).isNull();
        assertThat(bloque.getSesionEstudio()).isSameAs(sesion);
        assertThat(sesion.getBloques()).containsExactly(bloque);
    }

    @Test
    void given_sesion_finalizada_when_inicia_bloque_then_lo_rechaza() {
        // HU09 no finaliza sesiones, así que la prueba fija el estado directamente.
        ReflectionTestUtils.setField(sesion, "estado", EstadoSesion.FINALIZADA);

        assertThatIllegalStateException().isThrownBy(() -> sesion.iniciarBloque(INICIO));
        assertThat(sesion.getBloques()).containsExactly(bloque);
    }

    @ParameterizedTest(name = "{index}: a los {0} ms quedan {1} s")
    @CsvSource({
        "0, 1500",
        "1, 1500",
        "1000, 1499",
        "420000, 1080",
        "1499999, 1",
        "1500000, 0",
        "9000000, 0",
        "-5000, 1500"
    })
    void given_bloque_en_curso_when_transcurre_tiempo_then_calcula_segundos_restantes(long milisegundos, long esperados) {
        assertThat(bloque.calcularSegundosRestantes(INICIO.plus(Duration.ofMillis(milisegundos)))).isEqualTo(esperados);
    }

    @Test
    void given_bloque_con_tiempo_restante_when_se_completa_then_lo_rechaza() {
        assertThatIllegalStateException().isThrownBy(() -> bloque.completar(INICIO.plusMinutes(25).minusNanos(1)));
        assertThat(bloque.getEstado()).isEqualTo(EstadoBloque.EN_CURSO);
        assertThat(bloque.getFechaFinalizacionBloque()).isNull();
    }

    @Test
    void given_tiempo_agotado_when_se_completa_mas_tarde_then_registra_el_momento_en_que_se_cumplio_la_duracion() {
        bloque.completar(INICIO.plusHours(3));

        assertThat(bloque.getEstado()).isEqualTo(EstadoBloque.COMPLETADO);
        assertThat(bloque.getFechaFinalizacionBloque()).isEqualTo(INICIO.plusMinutes(25));
        assertThat(bloque.calcularSegundosRestantes(INICIO)).isZero();
    }

    @Test
    void given_bloque_completado_when_se_completa_de_nuevo_then_lo_rechaza_y_conserva_la_fecha() {
        bloque.completar(INICIO.plusMinutes(25));

        assertThatIllegalStateException().isThrownBy(() -> bloque.completar(INICIO.plusMinutes(60)));
        assertThat(bloque.getEstado()).isEqualTo(EstadoBloque.COMPLETADO);
        assertThat(bloque.getFechaFinalizacionBloque()).isEqualTo(INICIO.plusMinutes(25));
    }
}
