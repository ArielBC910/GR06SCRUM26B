package ec.edu.epn.pomora.controlador;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(ControladorInicio.class)
class ControladorInicioTest {

    @Autowired
    private MockMvc mockMvc;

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
}
