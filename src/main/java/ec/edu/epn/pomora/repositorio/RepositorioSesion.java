package ec.edu.epn.pomora.repositorio;

import ec.edu.epn.pomora.modelo.SesionEstudio;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface RepositorioSesion extends JpaRepository<SesionEstudio, Long> {

    /**
     * Busca la sesión ACTIVA del navegador y bloquea su fila hasta que termine la transacción,
     * para que otra solicitud, incluso de otra instancia, espere su turno.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        select s from SesionEstudio s
        where s.identificadorNavegador = :identificadorNavegador
          and s.estado = EstadoSesion.ACTIVA
        """)
    Optional<SesionEstudio> buscarActivaConBloqueo(UUID identificadorNavegador);
}
