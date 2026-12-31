package ec.edu.epn.pomora.controlador;

import java.util.Optional;
import java.util.UUID;

/** Interpreta el valor de la cookie que identifica al navegador del estudiante. */
final class IdentificadorNavegador {

    private IdentificadorNavegador() {
    }

    /** Devuelve el UUID de la cookie, o vacío si no existe o no es un UUID válido. */
    static Optional<UUID> leer(String valorCookie) {
        if (valorCookie == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(UUID.fromString(valorCookie));
        } catch (IllegalArgumentException valorInvalido) {
            return Optional.empty();
        }
    }
}
