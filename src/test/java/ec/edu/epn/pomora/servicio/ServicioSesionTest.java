package ec.edu.epn.pomora.servicio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import ec.edu.epn.pomora.RelojControlable;
import ec.edu.epn.pomora.modelo.BloqueConcentracion;
import ec.edu.epn.pomora.modelo.EstadoBloque;
import ec.edu.epn.pomora.modelo.EstadoSesion;
import ec.edu.epn.pomora.modelo.SesionEstudio;
import ec.edu.epn.pomora.repositorio.RepositorioBloque;
import ec.edu.epn.pomora.repositorio.RepositorioSesion;
import ec.edu.epn.pomora.servicio.ServicioSesion.BloqueEnCursoException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.PlatformTransactionManager;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
class ServicioSesionTest {

    private static final LocalDateTime INICIO = RelojControlable.INICIO;
    private static final int SOLICITUDES = 8;

    @TestConfiguration
    static class ConfiguracionPrueba {
        @Bean
        @Primary
        RelojControlable relojControlable() {
            return new RelojControlable();
        }
    }

    @Autowired
    private ServicioSesion servicio;
    @Autowired
    private RelojControlable reloj;
    @Autowired
    private PlatformTransactionManager gestorTransacciones;
    @Autowired
    private JdbcTemplate jdbc;
    @MockitoSpyBean
    private RepositorioSesion repositorioSesion;
    @MockitoSpyBean
    private RepositorioBloque repositorioBloque;

    private final UUID navegador = UUID.randomUUID();

    @BeforeEach
    void limpiar() {
        repositorioSesion.deleteAll();
        reloj.reiniciar();
    }

    @Test
    void given_navegador_sin_sesion_when_inicia_then_crea_sesion_activa_y_su_primer_bloque() {
        BloqueConcentracion bloque = servicio.iniciarBloque(navegador);

        SesionEstudio sesion = unicaSesion();
        assertThat(sesion.getIdentificadorNavegador()).isEqualTo(navegador);
        assertThat(sesion.getEstado()).isEqualTo(EstadoSesion.ACTIVA);
        assertThat(sesion.getFechaCreacionSesion()).isEqualTo(INICIO);
        assertThat(sesion.getFechaFinalizacionSesion()).isNull();

        BloqueConcentracion guardado = unicoBloque();
        assertThat(guardado.getId()).isEqualTo(bloque.getId());
        assertThat(guardado.getSesionEstudio().getId()).isEqualTo(sesion.getId());
        assertThat(guardado.getEstado()).isEqualTo(EstadoBloque.EN_CURSO);
        assertThat(guardado.getDuracionMinutos()).isEqualTo(25);
        assertThat(guardado.getFechaInicioBloque()).isEqualTo(INICIO);
        assertThat(guardado.getFechaFinalizacionBloque()).isNull();
    }

    @Test
    void given_datos_guardados_when_se_leen_las_columnas_then_siguen_el_erd_y_estan_en_utc() {
        servicio.iniciarBloque(navegador);

        assertThat(jdbc.queryForMap("""
            select identificador_navegador, estado, cast(fecha_creacion_sesion as char) as creada
            from sesion_estudio
            """))
            .containsEntry("identificador_navegador", navegador.toString())
            .containsEntry("estado", "ACTIVA")
            .containsEntry("creada", "2027-01-04 15:00:00.000000");
        assertThat(jdbc.queryForMap("""
            select b.estado, b.duracion_minutos, cast(b.fecha_inicio_bloque as char) as iniciado
            from bloque_concentracion b join sesion_estudio s on s.id = b.sesion_id
            """))
            .containsEntry("estado", "EN_CURSO")
            .containsEntry("duracion_minutos", 25)
            .containsEntry("iniciado", "2027-01-04 15:00:00.000000");
    }

    @ParameterizedTest(name = "{index}: {1}")
    @CsvSource(delimiter = '|', textBlock = """
        update sesion_estudio set estado = 'OTRO'                                 | ck_sesion_estado
        update bloque_concentracion set estado = 'PAUSADO'                        | ck_bloque_estado
        update bloque_concentracion set duracion_minutos = 0                      | ck_bloque_duracion
        update bloque_concentracion set estado = 'COMPLETADO'                     | ck_bloque_finalizacion
        update bloque_concentracion set fecha_finalizacion_bloque = '2027-01-04'  | ck_bloque_finalizacion
        update bloque_concentracion set sesion_id = null                          | 'sesion_id' cannot be null
        update bloque_concentracion set sesion_id = 0                             | fk_bloque_sesion
        """, quoteCharacter = '"')
    void given_datos_guardados_when_se_escribe_un_valor_prohibido_then_la_base_lo_rechaza(String sql, String motivo) {
        servicio.iniciarBloque(navegador);

        assertThatExceptionOfType(DataAccessException.class).isThrownBy(() -> jdbc.update(sql))
            .havingRootCause().withMessageContaining(motivo);
    }

    @Test
    void given_sesion_activa_when_se_inserta_otra_del_mismo_navegador_then_mysql_la_rechaza() {
        insertarSesion("ACTIVA");

        assertThatExceptionOfType(DuplicateKeyException.class).isThrownBy(() -> insertarSesion("ACTIVA"))
            .withMessageContaining("uk_sesion_activa_por_navegador");
    }

    @Test
    void given_bloque_en_curso_when_se_inserta_otro_en_la_sesion_then_mysql_lo_rechaza() {
        servicio.iniciarBloque(navegador);

        assertThatExceptionOfType(DuplicateKeyException.class)
            .isThrownBy(() -> jdbc.update("""
                insert into bloque_concentracion (sesion_id, duracion_minutos, fecha_inicio_bloque, estado)
                select id, 25, now(6), 'EN_CURSO' from sesion_estudio
                """))
            .withMessageContaining("uk_bloque_en_curso_por_sesion");
    }

    @Test
    void given_historial_de_sesiones_y_bloques_when_inicia_then_se_conserva_y_no_lo_impide() {
        insertarSesion("FINALIZADA");
        insertarSesion("FINALIZADA");
        List<Long> bloques = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            bloques.add(servicio.iniciarBloque(navegador).getId());
            reloj.avanzar(Duration.ofMinutes(25));
        }

        servicio.consultarBloqueActual(navegador);

        assertThat(repositorioSesion.findAll()).extracting(SesionEstudio::getEstado).containsExactlyInAnyOrder(
            EstadoSesion.FINALIZADA, EstadoSesion.FINALIZADA, EstadoSesion.ACTIVA);
        assertThat(repositorioBloque.findAll())
            .allSatisfy(b -> assertThat(b.getEstado()).isEqualTo(EstadoBloque.COMPLETADO))
            .extracting(BloqueConcentracion::getId).containsExactlyInAnyOrderElementsOf(bloques);
    }

    @Test
    void given_bloque_en_curso_when_inicia_otro_then_lo_rechaza_con_el_bloque_existente() {
        BloqueConcentracion primero = servicio.iniciarBloque(navegador);

        assertThatExceptionOfType(BloqueEnCursoException.class)
            .isThrownBy(() -> servicio.iniciarBloque(navegador))
            .satisfies(e -> assertThat(e.getBloque().getId()).isEqualTo(primero.getId()));
        assertThat(repositorioBloque.count()).isEqualTo(1);
    }

    @Test
    void given_bloque_vencido_sin_consultar_when_inicia_otro_then_completa_el_anterior_y_usa_la_misma_sesion() {
        BloqueConcentracion primero = servicio.iniciarBloque(navegador);
        reloj.avanzar(Duration.ofMinutes(40));

        BloqueConcentracion segundo = servicio.iniciarBloque(navegador);

        SesionEstudio sesion = unicaSesion();
        assertThat(repositorioBloque.findAll())
            .hasSize(2)
            .allSatisfy(b -> assertThat(b.getSesionEstudio().getId()).isEqualTo(sesion.getId()));
        BloqueConcentracion anterior = repositorioBloque.findById(primero.getId()).orElseThrow();
        assertThat(anterior.getEstado()).isEqualTo(EstadoBloque.COMPLETADO);
        assertThat(anterior.getFechaFinalizacionBloque()).isEqualTo(INICIO.plusMinutes(25));
        assertThat(segundo.getFechaInicioBloque()).isEqualTo(INICIO.plusMinutes(40));
    }

    @Test
    void given_solo_una_sesion_finalizada_when_inicia_then_crea_otra_sesion() {
        servicio.iniciarBloque(navegador);
        reloj.avanzar(Duration.ofMinutes(25));
        servicio.completarBloque(navegador);
        // HU09 no finaliza sesiones, así que la prueba fija el estado directamente.
        jdbc.update("update sesion_estudio set estado = 'FINALIZADA'");

        servicio.iniciarBloque(navegador);

        assertThat(repositorioSesion.findAll()).extracting(SesionEstudio::getEstado)
            .containsExactlyInAnyOrder(EstadoSesion.FINALIZADA, EstadoSesion.ACTIVA);
    }

    @Test
    void given_dos_navegadores_when_inician_then_cada_uno_tiene_su_bloque() {
        BloqueConcentracion propio = servicio.iniciarBloque(navegador);
        UUID otroNavegador = UUID.randomUUID();
        BloqueConcentracion ajeno = servicio.iniciarBloque(otroNavegador);

        assertThat(servicio.consultarBloqueActual(navegador)).get()
            .extracting(BloqueConcentracion::getId).isEqualTo(propio.getId());
        assertThat(servicio.consultarBloqueActual(otroNavegador)).get()
            .extracting(BloqueConcentracion::getId).isEqualTo(ajeno.getId());
    }

    @Test
    void given_navegador_sin_bloques_when_consulta_then_no_devuelve_nada_ni_crea_sesion() {
        assertThat(servicio.consultarBloqueActual(navegador)).isEmpty();
        assertThat(repositorioSesion.count()).isZero();
    }

    @Test
    void given_bloque_en_curso_when_consulta_a_los_7_minutos_then_quedan_18() {
        servicio.iniciarBloque(navegador);
        reloj.avanzar(Duration.ofMinutes(7));

        BloqueConcentracion actual = servicio.consultarBloqueActual(navegador).orElseThrow();

        assertThat(actual.getEstado()).isEqualTo(EstadoBloque.EN_CURSO);
        assertThat(actual.calcularSegundosRestantes(LocalDateTime.now(reloj))).isEqualTo(18 * 60);
    }

    @Test
    void given_tiempo_agotado_when_consulta_then_completa_y_guarda_el_bloque() {
        servicio.iniciarBloque(navegador);
        reloj.avanzar(Duration.ofMinutes(25));

        BloqueConcentracion actual = servicio.consultarBloqueActual(navegador).orElseThrow();

        assertThat(actual.getEstado()).isEqualTo(EstadoBloque.COMPLETADO);
        assertThat(unicoBloque().getEstado()).isEqualTo(EstadoBloque.COMPLETADO);
        assertThat(unicoBloque().getFechaFinalizacionBloque()).isEqualTo(INICIO.plusMinutes(25));
        assertThat(unicaSesion().getEstado()).isEqualTo(EstadoSesion.ACTIVA);
    }

    @Test
    void given_varios_completados_when_consulta_then_devuelve_el_ultimo_hasta_que_inicie_otro() {
        servicio.iniciarBloque(navegador);
        reloj.avanzar(Duration.ofMinutes(30));
        BloqueConcentracion segundo = servicio.iniciarBloque(navegador);
        reloj.avanzar(Duration.ofHours(5));

        assertThat(servicio.consultarBloqueActual(navegador)).get()
            .extracting(BloqueConcentracion::getId, BloqueConcentracion::getEstado)
            .containsExactly(segundo.getId(), EstadoBloque.COMPLETADO);

        BloqueConcentracion tercero = servicio.iniciarBloque(navegador);

        assertThat(servicio.consultarBloqueActual(navegador)).get()
            .extracting(BloqueConcentracion::getId, BloqueConcentracion::getEstado)
            .containsExactly(tercero.getId(), EstadoBloque.EN_CURSO);
    }

    @Test
    void given_bloque_en_curso_when_se_completa_antes_o_dos_veces_then_lo_rechaza() {
        assertThatIllegalStateException().isThrownBy(() -> servicio.completarBloque(navegador));
        servicio.iniciarBloque(navegador);
        assertThatIllegalStateException().isThrownBy(() -> servicio.completarBloque(navegador));
        assertThat(unicoBloque().getEstado()).isEqualTo(EstadoBloque.EN_CURSO);

        reloj.avanzar(Duration.ofMinutes(25));
        assertThat(servicio.completarBloque(navegador).getEstado()).isEqualTo(EstadoBloque.COMPLETADO);
        assertThatIllegalStateException().isThrownBy(() -> servicio.completarBloque(navegador));
    }

    @Test
    void given_falla_al_guardar_el_bloque_when_inicia_then_tampoco_queda_la_sesion() {
        doThrow(new IllegalArgumentException("fallo simulado")).when(repositorioBloque).save(any());

        assertThatExceptionOfType(Exception.class).isThrownBy(() -> servicio.iniciarBloque(navegador))
            .withMessageContaining("fallo simulado");

        assertThat(jdbc.queryForObject("select count(*) from sesion_estudio", Integer.class)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from bloque_concentracion", Integer.class)).isZero();
    }

    @RepeatedTest(5)
    void given_navegador_sin_sesion_when_llegan_solicitudes_simultaneas_then_solo_una_crea_el_bloque() throws Exception {
        assertThat(iniciarALaVez(List.of(servicio))).isEqualTo(1);
        assertThat(repositorioSesion.count()).isEqualTo(1);
        assertThat(repositorioBloque.count()).isEqualTo(1);
    }

    @RepeatedTest(5)
    void given_sesion_activa_when_dos_instancias_reciben_solicitudes_simultaneas_then_solo_una_crea_el_bloque()
        throws Exception {
        servicio.iniciarBloque(navegador);
        reloj.avanzar(Duration.ofMinutes(25));
        // Cada servicio tiene su propio turno en memoria: solo comparten la base de datos.
        ServicioSesion otraInstancia = crearOtraInstancia();

        assertThat(iniciarALaVez(List.of(servicio, otraInstancia))).isEqualTo(1);
        assertThat(repositorioSesion.count()).isEqualTo(1);
        assertThat(repositorioBloque.findAll()).extracting(BloqueConcentracion::getEstado)
            .containsExactlyInAnyOrder(EstadoBloque.COMPLETADO, EstadoBloque.EN_CURSO);
    }

    @RepeatedTest(20)
    void given_ninguna_sesion_when_varias_instancias_reciben_solicitudes_simultaneas_then_solo_una_crea_el_bloque()
        throws Exception {
        // Una instancia por solicitud: ningún turno en memoria las ordena, solo MySQL.
        List<ServicioSesion> instancias =
            Stream.generate(this::crearOtraInstancia).limit(SOLICITUDES).toList();

        assertThat(iniciarALaVez(instancias)).isEqualTo(1);
        assertThat(repositorioSesion.count()).isEqualTo(1);
        assertThat(repositorioBloque.count()).isEqualTo(1);
    }

    /** Reproduce siempre la colisión: la otra instancia termina entre la comprobación y la inserción de esta. */
    @Test
    void given_otra_instancia_se_adelanta_when_inicia_then_reintenta_y_devuelve_el_bloque_existente() {
        AtomicReference<BloqueConcentracion> adelantado = new AtomicReference<>();
        RepositorioSesion interferido = mock(RepositorioSesion.class);
        doReturn(Optional.empty()).doAnswer(llamada -> repositorioSesion.buscarActivaConBloqueo(navegador))
            .when(interferido).buscarActivaConBloqueo(navegador);
        doAnswer(llamada -> {
            adelantado.set(CompletableFuture.supplyAsync(() -> servicio.iniciarBloque(navegador)).join());
            return repositorioSesion.save(llamada.<SesionEstudio>getArgument(0));
        }).when(interferido).save(any());
        ServicioSesion retrasada = new ServicioSesion(interferido, repositorioBloque, gestorTransacciones, reloj);

        assertThatExceptionOfType(BloqueEnCursoException.class).isThrownBy(() -> retrasada.iniciarBloque(navegador))
            .satisfies(e -> assertThat(e.getBloque().getId()).isEqualTo(adelantado.get().getId()));

        verify(interferido, times(2)).buscarActivaConBloqueo(navegador);
        verify(interferido, times(1)).save(any());
        assertThat(unicoBloque().getSesionEstudio().getId()).isEqualTo(unicaSesion().getId());
    }

    @Test
    void given_error_de_integridad_ajeno_a_la_concurrencia_when_inicia_then_no_reintenta() {
        doThrow(new DataIntegrityViolationException("otro error")).when(repositorioSesion).save(any());

        assertThatExceptionOfType(DataIntegrityViolationException.class)
            .isThrownBy(() -> servicio.iniciarBloque(navegador));

        verify(repositorioSesion, times(1)).save(any());
    }

    /** Lanza las solicitudes a la vez, comprueba que las rechazadas lo sean por el bloque en curso y cuenta el resto. */
    private long iniciarALaVez(List<ServicioSesion> instancias) throws Exception {
        ExecutorService hilos = Executors.newFixedThreadPool(SOLICITUDES);
        try {
            CountDownLatch salida = new CountDownLatch(1);
            List<Future<Boolean>> resultados = new ArrayList<>();
            for (int i = 0; i < SOLICITUDES; i++) {
                ServicioSesion instancia = instancias.get(i % instancias.size());
                resultados.add(hilos.submit(() -> {
                    salida.await();
                    try {
                        instancia.iniciarBloque(navegador);
                        return true;
                    } catch (BloqueEnCursoException rechazada) {
                        return false;
                    }
                }));
            }
            salida.countDown();
            long creados = 0;
            for (Future<Boolean> resultado : resultados) {
                if (resultado.get(20, TimeUnit.SECONDS)) {
                    creados++;
                }
            }
            return creados;
        } finally {
            hilos.shutdownNow();
        }
    }

    private ServicioSesion crearOtraInstancia() {
        return new ServicioSesion(repositorioSesion, repositorioBloque, gestorTransacciones, reloj);
    }

    private void insertarSesion(String estado) {
        jdbc.update("""
            insert into sesion_estudio (identificador_navegador, estado, fecha_creacion_sesion)
            values (?, ?, now(6))
            """, navegador.toString(), estado);
    }

    private SesionEstudio unicaSesion() {
        List<SesionEstudio> sesiones = repositorioSesion.findAll();
        assertThat(sesiones).hasSize(1);
        return sesiones.get(0);
    }

    private BloqueConcentracion unicoBloque() {
        List<BloqueConcentracion> bloques = repositorioBloque.findAll();
        assertThat(bloques).hasSize(1);
        return bloques.get(0);
    }
}
