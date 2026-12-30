package ec.edu.epn.pomora.dto;

import ec.edu.epn.pomora.modelo.BloqueConcentracion;
import ec.edu.epn.pomora.modelo.EstadoBloque;
import java.time.Duration;
import java.time.LocalDateTime;

/** Datos del bloque que necesita {@code temporizador.js}, con la duración en segundos. */
public record RespuestaTemporizador(Long id, EstadoBloque estado, long duracionSegundos, long segundosRestantes) {

    public static RespuestaTemporizador desde(BloqueConcentracion bloque, LocalDateTime ahora) {
        return new RespuestaTemporizador(
            bloque.getId(),
            bloque.getEstado(),
            Duration.ofMinutes(bloque.getDuracionMinutos()).toSeconds(),
            bloque.calcularSegundosRestantes(ahora));
    }
}
