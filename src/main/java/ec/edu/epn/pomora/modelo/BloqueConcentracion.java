package ec.edu.epn.pomora.modelo;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Objects;
import org.hibernate.annotations.Check;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Bloque de concentración de una sesión. Todas sus fechas están en UTC. */
@Entity
@Table(name = "bloque_concentracion")
@Check(constraints = "duracion_minutos > 0 and estado in ('EN_CURSO', 'COMPLETADO')")
public class BloqueConcentracion {

    public static final int DURACION_INICIAL_MINUTOS = 25;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "duracion_minutos", nullable = false)
    private Integer duracionMinutos;

    @Column(name = "fecha_inicio_bloque", nullable = false)
    private LocalDateTime fechaInicioBloque;

    /** Nula mientras el bloque está EN_CURSO. */
    @Column(name = "fecha_finalizacion_bloque")
    private LocalDateTime fechaFinalizacionBloque;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "estado", nullable = false, length = 20)
    private EstadoBloque estado;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sesion_id", nullable = false)
    private SesionEstudio sesionEstudio;

    protected BloqueConcentracion() {
        // Requerido por JPA.
    }

    /** Solo la sesión crea sus bloques: ver {@link SesionEstudio#iniciarBloque}. */
    BloqueConcentracion(SesionEstudio sesionEstudio, LocalDateTime fechaInicioBloque) {
        this.sesionEstudio = Objects.requireNonNull(sesionEstudio);
        this.fechaInicioBloque = Objects.requireNonNull(fechaInicioBloque);
        this.duracionMinutos = DURACION_INICIAL_MINUTOS;
        this.estado = EstadoBloque.EN_CURSO;
    }

    /** Indica si el bloque sigue EN_CURSO aunque su tiempo ya terminó. */
    public boolean tieneTiempoAgotado(LocalDateTime ahora) {
        return estado == EstadoBloque.EN_CURSO && !ahora.isBefore(calcularFechaLimite());
    }

    /**
     * Pasa el bloque de EN_CURSO a COMPLETADO. La fecha de finalización es el momento en que
     * se cumplió la duración, aunque se detecte después.
     */
    public void completar(LocalDateTime ahora) {
        if (estado != EstadoBloque.EN_CURSO) {
            throw new IllegalStateException("Solo se puede completar un bloque en curso.");
        }
        if (!tieneTiempoAgotado(ahora)) {
            throw new IllegalStateException("El bloque todavía tiene tiempo restante.");
        }
        estado = EstadoBloque.COMPLETADO;
        fechaFinalizacionBloque = calcularFechaLimite();
    }

    /** Segundos que faltan, redondeados hacia arriba y siempre entre cero y la duración. */
    public long calcularSegundosRestantes(LocalDateTime ahora) {
        if (estado == EstadoBloque.COMPLETADO) {
            return 0;
        }
        long milisegundos = Duration.between(ahora, calcularFechaLimite()).toMillis();
        long segundos = -Math.floorDiv(-milisegundos, 1000L);
        return Math.max(0, Math.min(segundos, Duration.ofMinutes(duracionMinutos).toSeconds()));
    }

    private LocalDateTime calcularFechaLimite() {
        return fechaInicioBloque.plusMinutes(duracionMinutos);
    }

    public Long getId() {
        return id;
    }

    public Integer getDuracionMinutos() {
        return duracionMinutos;
    }

    public LocalDateTime getFechaInicioBloque() {
        return fechaInicioBloque;
    }

    public LocalDateTime getFechaFinalizacionBloque() {
        return fechaFinalizacionBloque;
    }

    public EstadoBloque getEstado() {
        return estado;
    }

    public SesionEstudio getSesionEstudio() {
        return sesionEstudio;
    }
}
