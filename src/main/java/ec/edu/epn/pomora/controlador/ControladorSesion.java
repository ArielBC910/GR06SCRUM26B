package ec.edu.epn.pomora.controlador;

import ec.edu.epn.pomora.dto.RespuestaTemporizador;
import ec.edu.epn.pomora.modelo.BloqueConcentracion;
import ec.edu.epn.pomora.servicio.ServicioSesion;
import ec.edu.epn.pomora.servicio.ServicioSesion.BloqueEnCursoException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.WebUtils;

@RestController
@RequestMapping("/api/bloques")
public class ControladorSesion {

    static final String COOKIE_NAVEGADOR = "pomora_navegador";
    private static final Duration VIGENCIA_COOKIE = Duration.ofDays(365);

    private final ServicioSesion servicioSesion;
    private final Clock reloj;

    public ControladorSesion(ServicioSesion servicioSesion, Clock reloj) {
        this.servicioSesion = servicioSesion;
        this.reloj = reloj;
    }

    @PostMapping
    public ResponseEntity<RespuestaTemporizador> iniciarTemporizador(
        HttpServletRequest solicitud, HttpServletResponse respuesta
    ) {
        UUID identificadorNavegador = obtenerIdentificadorNavegador(solicitud, respuesta);
        try {
            BloqueConcentracion bloque = servicioSesion.iniciarBloque(identificadorNavegador);
            return ResponseEntity.status(HttpStatus.CREATED).body(convertir(bloque));
        } catch (BloqueEnCursoException excepcion) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(convertir(excepcion.getBloque()));
        }
    }

    @GetMapping("/actual")
    public ResponseEntity<RespuestaTemporizador> consultarTemporizador(
        HttpServletRequest solicitud, HttpServletResponse respuesta
    ) {
        return servicioSesion.consultarBloqueActual(obtenerIdentificadorNavegador(solicitud, respuesta))
            .map(bloque -> ResponseEntity.ok(convertir(bloque)))
            .orElseGet(() -> ResponseEntity.noContent().build());
    }

    private RespuestaTemporizador convertir(BloqueConcentracion bloque) {
        return RespuestaTemporizador.desde(bloque, LocalDateTime.now(reloj));
    }

    /** Reutiliza el UUID de la cookie. Si falta o no es válido, genera otro y lo guarda en ella. */
    private static UUID obtenerIdentificadorNavegador(HttpServletRequest solicitud, HttpServletResponse respuesta) {
        Cookie cookie = WebUtils.getCookie(solicitud, COOKIE_NAVEGADOR);
        Optional<UUID> identificadorGuardado = IdentificadorNavegador.leer(cookie == null ? null : cookie.getValue());
        if (identificadorGuardado.isPresent()) {
            return identificadorGuardado.get();
        }
        UUID identificadorNavegador = UUID.randomUUID();
        respuesta.addHeader(HttpHeaders.SET_COOKIE,
            ResponseCookie.from(COOKIE_NAVEGADOR, identificadorNavegador.toString())
                .path("/")
                .maxAge(VIGENCIA_COOKIE)
                .httpOnly(true)
                .sameSite("Lax")
                .secure(solicitud.isSecure())
                .build()
                .toString());
        return identificadorNavegador;
    }
}
