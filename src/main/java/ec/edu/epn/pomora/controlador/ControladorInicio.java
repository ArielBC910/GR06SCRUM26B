package ec.edu.epn.pomora.controlador;

import ec.edu.epn.pomora.dto.RespuestaTemporizador;
import ec.edu.epn.pomora.modelo.BloqueConcentracion;
import ec.edu.epn.pomora.servicio.ServicioSesion;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class ControladorInicio {

    private static final long DURACION_INICIAL_SEGUNDOS =
        Duration.ofMinutes(BloqueConcentracion.DURACION_INICIAL_MINUTOS).toSeconds();

    private final ServicioSesion servicioSesion;
    private final Clock reloj;

    public ControladorInicio(ServicioSesion servicioSesion, Clock reloj) {
        this.servicioSesion = servicioSesion;
        this.reloj = reloj;
    }

    @GetMapping("/")
    public String mostrarTemporizador(
        @CookieValue(name = ControladorSesion.COOKIE_NAVEGADOR, required = false) String cookie, Model modelo
    ) {
        modelo.addAttribute("duracionInicialSegundos", DURACION_INICIAL_SEGUNDOS);
        IdentificadorNavegador.leer(cookie)
            .flatMap(servicioSesion::consultarBloqueActual)
            .map(bloque -> RespuestaTemporizador.desde(bloque, LocalDateTime.now(reloj)))
            .ifPresent(temporizador -> modelo.addAttribute("temporizador", temporizador));
        return "inicio";
    }
}
