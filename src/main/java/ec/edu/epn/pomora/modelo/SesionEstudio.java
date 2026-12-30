package ec.edu.epn.pomora.modelo;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.hibernate.annotations.Check;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Sesión de estudio de un navegador. Todas sus fechas están en UTC. */
@Entity
@Table(name = "sesion_estudio")
@Check(constraints = "estado in ('ACTIVA', 'FINALIZADA')")
public class SesionEstudio {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "identificador_navegador", nullable = false, length = 36)
    private UUID identificadorNavegador;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "estado", nullable = false, length = 20)
    private EstadoSesion estado;

    @Column(name = "fecha_creacion_sesion", nullable = false)
    private LocalDateTime fechaCreacionSesion;

    /** Permanece nula en HU09, que no finaliza sesiones. */
    @Column(name = "fecha_finalizacion_sesion")
    private LocalDateTime fechaFinalizacionSesion;

    @OneToMany(mappedBy = "sesionEstudio", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<BloqueConcentracion> bloques = new ArrayList<>();

    protected SesionEstudio() {
        // Requerido por JPA.
    }

    public SesionEstudio(UUID identificadorNavegador, LocalDateTime fechaCreacionSesion) {
        this.identificadorNavegador = Objects.requireNonNull(identificadorNavegador);
        this.fechaCreacionSesion = Objects.requireNonNull(fechaCreacionSesion);
        this.estado = EstadoSesion.ACTIVA;
    }

    /** Crea un bloque EN_CURSO dentro de esta sesión, que debe estar ACTIVA. */
    public BloqueConcentracion iniciarBloque(LocalDateTime fechaInicioBloque) {
        if (estado != EstadoSesion.ACTIVA) {
            throw new IllegalStateException("Una sesión finalizada no puede recibir nuevos bloques.");
        }
        BloqueConcentracion bloque = new BloqueConcentracion(this, fechaInicioBloque);
        bloques.add(bloque);
        return bloque;
    }

    public Long getId() {
        return id;
    }

    public UUID getIdentificadorNavegador() {
        return identificadorNavegador;
    }

    public EstadoSesion getEstado() {
        return estado;
    }

    public LocalDateTime getFechaCreacionSesion() {
        return fechaCreacionSesion;
    }

    public LocalDateTime getFechaFinalizacionSesion() {
        return fechaFinalizacionSesion;
    }

    public List<BloqueConcentracion> getBloques() {
        return Collections.unmodifiableList(bloques);
    }
}
