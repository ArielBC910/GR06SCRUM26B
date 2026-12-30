package ec.edu.epn.pomora.repositorio;

import ec.edu.epn.pomora.modelo.BloqueConcentracion;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface RepositorioBloque extends JpaRepository<BloqueConcentracion, Long> {

    @Query("""
        select b from BloqueConcentracion b
        where b.sesionEstudio.identificadorNavegador = :identificadorNavegador
          and b.estado = EstadoBloque.EN_CURSO
        """)
    Optional<BloqueConcentracion> buscarEnCurso(UUID identificadorNavegador);

    @Query("""
        select b from BloqueConcentracion b
        where b.sesionEstudio.identificadorNavegador = :identificadorNavegador
          and b.estado = EstadoBloque.COMPLETADO
        order by b.fechaFinalizacionBloque desc, b.id desc
        limit 1
        """)
    Optional<BloqueConcentracion> buscarUltimoCompletado(UUID identificadorNavegador);
}
