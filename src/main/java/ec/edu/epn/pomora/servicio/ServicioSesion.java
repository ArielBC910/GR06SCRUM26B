package ec.edu.epn.pomora.servicio;

import ec.edu.epn.pomora.modelo.BloqueConcentracion;
import ec.edu.epn.pomora.modelo.SesionEstudio;
import ec.edu.epn.pomora.repositorio.RepositorioBloque;
import ec.edu.epn.pomora.repositorio.RepositorioSesion;
import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.stream.Stream;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Reglas para iniciar, consultar y completar los bloques de un navegador.
 *
 * <p>Un navegador no puede tener dos bloques EN_CURSO, aunque lleguen solicitudes simultáneas a
 * varias instancias de la aplicación:
 * <ul>
 *   <li>Las restricciones únicas de MySQL son la garantía: admiten una sola sesión ACTIVA por
 *       navegador y un solo bloque EN_CURSO por sesión.</li>
 *   <li>El bloqueo de la fila de la sesión y el turno en memoria ordenan las solicitudes para que
 *       casi nunca lleguen a chocar con ellas.</li>
 *   <li>Cuando chocan, MySQL revierte una de las transacciones. La operación se repite y encuentra
 *       lo que creó la otra solicitud.</li>
 * </ul>
 *
 * <p>Ver {@code docs/concurrencia-hu09.md}.
 */
@Service
public class ServicioSesion {

    private static final int INTENTOS_MAXIMOS = 3;
    private static final int CANTIDAD_TURNOS = 64;
    private static final String SQLSTATE_INTERBLOQUEO = "40001";
    private static final List<String> RESTRICCIONES_DE_UNICIDAD =
        List.of("uk_sesion_activa_por_navegador", "uk_bloque_en_curso_por_sesion");

    private final RepositorioSesion repositorioSesion;
    private final RepositorioBloque repositorioBloque;
    private final TransactionTemplate transaccion;
    private final Clock reloj;
    private final Object[] turnos = Stream.generate(Object::new).limit(CANTIDAD_TURNOS).toArray();

    public ServicioSesion(
        RepositorioSesion repositorioSesion,
        RepositorioBloque repositorioBloque,
        PlatformTransactionManager gestorTransacciones,
        Clock reloj
    ) {
        this.repositorioSesion = repositorioSesion;
        this.repositorioBloque = repositorioBloque;
        this.transaccion = new TransactionTemplate(gestorTransacciones);
        // Con el aislamiento predeterminado de MySQL, buscar una sesión que no existe bloquea un rango
        // y las solicitudes simultáneas se interbloquean en cadena.
        this.transaccion.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
        this.reloj = reloj;
    }

    /**
     * Inicia un bloque en la sesión activa del navegador y, si no tiene una, la crea en la misma
     * transacción.
     *
     * @throws BloqueEnCursoException si el navegador ya tiene un bloque en curso
     */
    public BloqueConcentracion iniciarBloque(UUID identificadorNavegador) {
        return ejecutarPorTurno(identificadorNavegador, sesionActiva -> {
            LocalDateTime ahora = LocalDateTime.now(reloj);
            Optional<BloqueConcentracion> enCurso = repositorioBloque.buscarEnCurso(identificadorNavegador);
            if (enCurso.isPresent()) {
                BloqueConcentracion bloque = enCurso.get();
                if (!bloque.tieneTiempoAgotado(ahora)) {
                    throw new BloqueEnCursoException(bloque);
                }
                bloque.completar(ahora);
                // Envía el UPDATE antes del INSERT del bloque nuevo: MySQL no admite dos EN_CURSO.
                repositorioBloque.flush();
            }
            SesionEstudio sesion = sesionActiva.orElseGet(
                () -> repositorioSesion.save(new SesionEstudio(identificadorNavegador, ahora)));
            return repositorioBloque.save(sesion.iniciarBloque(ahora));
        });
    }

    /**
     * Devuelve el bloque en curso o, si no hay, el último completado. Si el tiempo del bloque en
     * curso ya terminó, lo completa antes de devolverlo.
     */
    public Optional<BloqueConcentracion> consultarBloqueActual(UUID identificadorNavegador) {
        Optional<BloqueConcentracion> actual =
            transaccion.execute(estado -> buscarBloqueActual(identificadorNavegador));
        if (actual.isEmpty() || !actual.get().tieneTiempoAgotado(LocalDateTime.now(reloj))) {
            return actual;
        }
        return ejecutarPorTurno(identificadorNavegador, sesionActiva -> {
            // Se vuelve a leer: otra solicitud pudo completarlo mientras esta esperaba.
            LocalDateTime ahora = LocalDateTime.now(reloj);
            repositorioBloque.buscarEnCurso(identificadorNavegador)
                .filter(bloque -> bloque.tieneTiempoAgotado(ahora))
                .ifPresent(bloque -> bloque.completar(ahora));
            return buscarBloqueActual(identificadorNavegador);
        });
    }

    /**
     * Completa el bloque en curso del navegador, cuyo tiempo debe haber terminado.
     *
     * @throws IllegalStateException si no hay un bloque en curso o todavía le queda tiempo
     */
    public BloqueConcentracion completarBloque(UUID identificadorNavegador) {
        return ejecutarPorTurno(identificadorNavegador, sesionActiva -> {
            BloqueConcentracion bloque = repositorioBloque.buscarEnCurso(identificadorNavegador)
                .orElseThrow(() -> new IllegalStateException("El navegador no tiene un bloque en curso."));
            bloque.completar(LocalDateTime.now(reloj));
            return bloque;
        });
    }

    private Optional<BloqueConcentracion> buscarBloqueActual(UUID identificadorNavegador) {
        return repositorioBloque.buscarEnCurso(identificadorNavegador)
            .or(() -> repositorioBloque.buscarUltimoCompletado(identificadorNavegador));
    }

    /**
     * Ejecuta la operación en una transacción, sin que otra del mismo navegador se intercale. El
     * turno abarca la transacción completa, y el bloqueo de la sesión es su primera consulta para
     * que las siguientes lean lo que ya confirmó la solicitud anterior.
     */
    private <T> T ejecutarPorTurno(UUID identificadorNavegador, OperacionConSesion<T> operacion) {
        synchronized (turnos[Math.floorMod(identificadorNavegador.hashCode(), CANTIDAD_TURNOS)]) {
            return reintentarSiHayColision(() -> transaccion.execute(
                estado -> operacion.ejecutar(repositorioSesion.buscarActivaConBloqueo(identificadorNavegador))));
        }
    }

    private static <T> T reintentarSiHayColision(Supplier<T> operacion) {
        for (int intento = 1; ; intento++) {
            try {
                return operacion.get();
            } catch (DataAccessException error) {
                if (intento == INTENTOS_MAXIMOS || !esColisionConOtraSolicitud(error)) {
                    throw error;
                }
            }
        }
    }

    /**
     * Solo son colisiones los duplicados que rechazan las dos restricciones de unicidad y los
     * interbloqueos. Cualquier otro error de integridad es un defecto y no se debe repetir.
     */
    private static boolean esColisionConOtraSolicitud(Throwable error) {
        for (Throwable causa = error; causa != null; causa = causa.getCause()) {
            if (causa instanceof ConstraintViolationException violacion
                && violacion.getConstraintName() != null
                && RESTRICCIONES_DE_UNICIDAD.stream().anyMatch(violacion.getConstraintName()::endsWith)) {
                return true;
            }
            if (causa instanceof SQLException sql && SQLSTATE_INTERBLOQUEO.equals(sql.getSQLState())) {
                return true;
            }
        }
        return false;
    }

    @FunctionalInterface
    private interface OperacionConSesion<T> {
        T ejecutar(Optional<SesionEstudio> sesionActiva);
    }

    /** El navegador ya tiene un bloque en curso, que se incluye para poder devolverlo. */
    public static class BloqueEnCursoException extends RuntimeException {

        private final transient BloqueConcentracion bloque;

        public BloqueEnCursoException(BloqueConcentracion bloque) {
            super("El navegador ya tiene un bloque en curso.");
            this.bloque = bloque;
        }

        public BloqueConcentracion getBloque() {
            return bloque;
        }
    }
}
