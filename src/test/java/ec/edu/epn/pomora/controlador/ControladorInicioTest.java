package ec.edu.epn.pomora.controlador;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import ec.edu.epn.pomora.RelojControlable;
import ec.edu.epn.pomora.modelo.BloqueConcentracion;
import ec.edu.epn.pomora.modelo.SesionEstudio;
import ec.edu.epn.pomora.servicio.ServicioSesion;
import jakarta.servlet.http.Cookie;
import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.ResultMatcher;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@WebMvcTest(ControladorInicio.class)
class ControladorInicioTest {

    @TestConfiguration
    static class ConfiguracionPrueba {
        @Bean
        RelojControlable relojControlable() {
            return new RelojControlable();
        }
    }

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private RelojControlable reloj;
    @MockitoBean
    private ServicioSesion servicioSesion;

    private final UUID navegador = UUID.randomUUID();
    private final Cookie cookie = new Cookie(ControladorSesion.COOKIE_NAVEGADOR, navegador.toString());

    @BeforeEach
    void setUp() {
        reloj.reiniciar();
    }

    @AfterEach
    void tearDown() {
        Mockito.reset(servicioSesion);
    }

    @Test
    void given_estudiante_sin_bloque_when_abre_pomora_then_muestra_vista_inicio() throws Exception {
        mockMvc.perform(get("/"))
            .andExpect(status().isOk())
            .andExpect(view().name("inicio"));
    }

    @Test
    void given_estudiante_sin_bloque_when_abre_pomora_then_muestra_bloque_concentracion_en_25_00() throws Exception {
        mockMvc.perform(get("/"))
            .andExpect(content().string(containsString("Concentración")))
            .andExpect(content().string(containsString("25:00")));
    }

    @Test
    void given_estudiante_sin_bloque_when_abre_pomora_then_muestra_estado_listo_y_opcion_iniciar_temporizador() throws Exception {
        mockMvc.perform(get("/"))
            .andExpect(content().string(containsString("Listo para comenzar")))
            .andExpect(content().string(containsString("Iniciar temporizador")));
    }

    @ParameterizedTest(name = "{index}: incluye «{0}»")
    @ValueSource(strings = {
        "En curso",
        "Completado",
        "Ya tienes una sesión de estudio en curso.",
        "No se pudo conectar con Pomora. Intenta de nuevo."
    })
    void given_pantalla_temporizador_when_se_carga_then_incluye_textos_de_estados_y_mensajes(String texto) throws Exception {
        mockMvc.perform(get("/"))
            .andExpect(content().string(containsString(texto)));
    }

    @ParameterizedTest(name = "{index}: {0}")
    @ValueSource(strings = {
        "/css/temporizador.css",
        "/js/navegacion.js",
        "/js/temporizador.js",
        "/img/logo-pomora.png"
    })
    void given_pantalla_temporizador_when_se_carga_then_enlaza_recurso_disponible(String ruta) throws Exception {
        mockMvc.perform(get("/"))
            .andExpect(content().string(containsString(ruta)));
        mockMvc.perform(get(ruta))
            .andExpect(status().isOk());
    }

    @ParameterizedTest(name = "{index}: {0}")
    @ValueSource(strings = {
        "/fonts/nunito-400.woff",
        "/fonts/nunito-600.woff",
        "/fonts/fredoka-500.woff",
        "/fonts/fredoka-600.woff"
    })
    void given_estilos_del_temporizador_when_se_cargan_then_fuente_disponible(String ruta) throws Exception {
        mockMvc.perform(get("/css/temporizador.css"))
            .andExpect(content().string(containsString(ruta.replace("/fonts/", "../fonts/"))));
        mockMvc.perform(get(ruta))
            .andExpect(status().isOk());
    }

    @Test
    void given_bloque_con_18_40_restantes_when_recarga_then_muestra_18_40_en_curso() throws Exception {
        cuandoHayBloque(bloqueIniciado(), Duration.ofMinutes(6).plusSeconds(20));

        abrirPomora()
            .andExpect(pantalla("18:40", "En curso"));
    }

    @Test
    void given_pestana_cerrada_con_18_40_when_vuelve_3_minutos_despues_then_muestra_15_40_en_curso() throws Exception {
        cuandoHayBloque(bloqueIniciado(), Duration.ofMinutes(9).plusSeconds(20));

        abrirPomora()
            .andExpect(pantalla("15:40", "En curso"));
    }

    @Test
    void given_bloque_que_llego_a_cero_when_recarga_then_muestra_00_00_completado() throws Exception {
        BloqueConcentracion bloque = bloqueIniciado();
        bloque.completar(RelojControlable.INICIO.plusMinutes(25));
        cuandoHayBloque(bloque, Duration.ofMinutes(25));

        abrirPomora()
            .andExpect(pantalla("00:00", "Completado"));
    }

    @Test
    void given_bloque_con_18_40_restantes_when_recarga_then_entrega_datos_iniciales_al_script() throws Exception {
        cuandoHayBloque(bloqueIniciado(), Duration.ofMinutes(6).plusSeconds(20));

        abrirPomora()
            .andExpect(content().string(containsString("data-estado=\"EN_CURSO\"")))
            .andExpect(content().string(containsString("data-duracion-segundos=\"1500\"")))
            .andExpect(content().string(containsString("data-segundos-restantes=\"1120\"")));
    }

    @ParameterizedTest(name = "{index}: cookie={0}")
    @NullSource
    @ValueSource(strings = {"abc", ""})
    void given_navegador_sin_identificador_valido_when_abre_pomora_then_muestra_25_00_sin_consultar(String valor)
        throws Exception {
        MockHttpServletRequestBuilder solicitud = get("/");
        if (valor != null) {
            solicitud.cookie(new Cookie(ControladorSesion.COOKIE_NAVEGADOR, valor));
        }

        mockMvc.perform(solicitud)
            .andExpect(status().isOk())
            .andExpect(pantalla("25:00", "Listo para comenzar"));
        verify(servicioSesion, never()).consultarBloqueActual(any());
    }

    private BloqueConcentracion bloqueIniciado() {
        return new SesionEstudio(navegador, RelojControlable.INICIO).iniciarBloque(RelojControlable.INICIO);
    }

    private void cuandoHayBloque(BloqueConcentracion bloque, Duration transcurrido) {
        reloj.avanzar(transcurrido);
        when(servicioSesion.consultarBloqueActual(navegador)).thenReturn(Optional.of(bloque));
    }

    private ResultActions abrirPomora() throws Exception {
        return mockMvc.perform(get("/").cookie(cookie));
    }

    private static ResultMatcher pantalla(String tiempo, String estado) {
        return ResultMatcher.matchAll(
            content().string(containsString("role=\"timer\">" + tiempo + "<")),
            content().string(containsString("role=\"status\">" + estado + "<")));
    }
}
