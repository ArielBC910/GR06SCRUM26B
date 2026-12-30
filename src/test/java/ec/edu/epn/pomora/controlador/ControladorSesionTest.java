package ec.edu.epn.pomora.controlador;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import ec.edu.epn.pomora.RelojControlable;
import jakarta.servlet.http.Cookie;
import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;

/** Recorre los endpoints con el servicio y la base de datos reales, como los usa temporizador.js. */
@SpringBootTest
@AutoConfigureMockMvc
class ControladorSesionTest {

    @TestConfiguration
    static class ConfiguracionPrueba {
        @Bean
        @Primary
        RelojControlable relojControlable() {
            return new RelojControlable();
        }
    }

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private RelojControlable reloj;

    private final Cookie navegador = new Cookie(ControladorSesion.COOKIE_NAVEGADOR, UUID.randomUUID().toString());

    @BeforeEach
    void reiniciarReloj() {
        reloj.reiniciar();
    }

    @Test
    void given_navegador_sin_bloque_when_consulta_then_204_sin_contenido() throws Exception {
        mockMvc.perform(get("/api/bloques/actual").cookie(navegador))
            .andExpect(status().isNoContent())
            .andExpect(content().string(""));
    }

    @Test
    void given_navegador_sin_bloque_when_inicia_then_201_con_los_cuatro_campos() throws Exception {
        String json = mockMvc.perform(post("/api/bloques").cookie(navegador))
            .andExpect(status().isCreated())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
            .andReturn().getResponse().getContentAsString();

        int id = JsonPath.read(json, "$.id");
        assertThat(json).isEqualTo(respuesta(id, "EN_CURSO", 1500));
    }

    @Test
    void given_bloque_en_curso_when_inicia_otro_then_409_con_el_existente() throws Exception {
        int id = iniciar();
        reloj.avanzar(Duration.ofSeconds(90));

        mockMvc.perform(post("/api/bloques").cookie(navegador))
            .andExpect(status().isConflict())
            .andExpect(content().json(respuesta(id, "EN_CURSO", 1410), JsonCompareMode.STRICT));
    }

    @Test
    void given_bloque_en_curso_when_recarga_then_200_con_el_mismo_bloque_y_el_tiempo_restante() throws Exception {
        int id = iniciar();
        reloj.avanzar(Duration.ofMinutes(7));

        consultarYEsperar(respuesta(id, "EN_CURSO", 1080));
    }

    @Test
    void given_tiempo_agotado_when_consulta_then_200_completado_hasta_iniciar_otro() throws Exception {
        int id = iniciar();
        reloj.avanzar(Duration.ofMinutes(25));
        consultarYEsperar(respuesta(id, "COMPLETADO", 0));
        reloj.avanzar(Duration.ofHours(2));
        consultarYEsperar(respuesta(id, "COMPLETADO", 0));

        int siguiente = iniciar();

        assertThat(siguiente).isNotEqualTo(id);
        consultarYEsperar(respuesta(siguiente, "EN_CURSO", 1500));
    }

    @Test
    void given_navegador_sin_cookie_when_consulta_then_recibe_un_uuid_persistente_y_protegido() throws Exception {
        String valor = mockMvc.perform(get("/api/bloques/actual"))
            .andExpect(status().isNoContent())
            .andExpect(cookie().httpOnly(ControladorSesion.COOKIE_NAVEGADOR, true))
            .andExpect(cookie().sameSite(ControladorSesion.COOKIE_NAVEGADOR, "Lax"))
            .andExpect(cookie().maxAge(ControladorSesion.COOKIE_NAVEGADOR, 365 * 24 * 60 * 60))
            .andExpect(cookie().path(ControladorSesion.COOKIE_NAVEGADOR, "/"))
            .andExpect(header().string(HttpHeaders.SET_COOKIE, not(containsString("Secure"))))
            .andReturn().getResponse().getCookie(ControladorSesion.COOKIE_NAVEGADOR).getValue();

        assertThat(UUID.fromString(valor)).hasToString(valor);
    }

    @Test
    void given_conexion_https_when_crea_la_cookie_then_es_secure() throws Exception {
        mockMvc.perform(get("/api/bloques/actual").secure(true))
            .andExpect(cookie().secure(ControladorSesion.COOKIE_NAVEGADOR, true));
    }

    @Test
    void given_cookie_valida_when_consulta_then_no_la_reemplaza() throws Exception {
        mockMvc.perform(get("/api/bloques/actual").cookie(navegador))
            .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE));
    }

    @Test
    void given_cookie_invalida_when_inicia_then_la_reemplaza_y_crea_el_bloque() throws Exception {
        mockMvc.perform(post("/api/bloques").cookie(new Cookie(ControladorSesion.COOKIE_NAVEGADOR, "no-es-uuid")))
            .andExpect(status().isCreated())
            .andExpect(cookie().exists(ControladorSesion.COOKIE_NAVEGADOR));
    }

    @Test
    void given_bloque_de_un_navegador_when_consulta_otro_then_204() throws Exception {
        iniciar();

        mockMvc.perform(get("/api/bloques/actual"))
            .andExpect(status().isNoContent());
    }

    private int iniciar() throws Exception {
        String json = mockMvc.perform(post("/api/bloques").cookie(navegador))
            .andExpect(status().isCreated())
            .andReturn().getResponse().getContentAsString();
        return JsonPath.read(json, "$.id");
    }

    private void consultarYEsperar(String json) throws Exception {
        mockMvc.perform(get("/api/bloques/actual").cookie(navegador))
            .andExpect(status().isOk())
            .andExpect(content().json(json, JsonCompareMode.STRICT));
    }

    private static String respuesta(int id, String estado, int segundosRestantes) {
        return "{\"id\":%d,\"estado\":\"%s\",\"duracionSegundos\":1500,\"segundosRestantes\":%d}"
            .formatted(id, estado, segundosRestantes);
    }
}
