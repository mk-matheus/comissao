package com.mkmateus.api.ciclo;

import com.mkmateus.api.common.jpa.RecursoUsuarioRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

public interface CicloRepository extends RecursoUsuarioRepository<Ciclo> {

    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("select c from Ciclo c where c.id = :id and c.usuario.id = :usuarioId")
    Optional<Ciclo> findBloqueadoPorIdEUsuario(@Param("id") UUID id,
                                                @Param("usuarioId") UUID usuarioId);

    Page<Ciclo> findByUsuarioId(UUID usuarioId, Pageable pageable);

    Page<Ciclo> findByUsuarioIdAndStatus(UUID usuarioId, StatusCiclo status, Pageable pageable);

    /** Ciclo do usuário cujo intervalo contém a data (no máximo um: a restrição EXCLUDE impede sobreposição). */
    @Query("select c from Ciclo c where c.usuario.id = :usuarioId and c.dataInicio <= :data and c.dataFim >= :data")
    Optional<Ciclo> findContendo(@Param("usuarioId") UUID usuarioId, @Param("data") LocalDate data);

    /**
     * Inserção idempotente. Sem alvo de conflito, também absorve a corrida contra a restrição de
     * sobreposição, não só contra {@code UNIQUE (usuario_id, data_inicio)}.
     */
    @Modifying
    @Query(value = "INSERT INTO ciclo (id, usuario_id, data_inicio, data_fim) "
            + "VALUES (:id, :usuarioId, :inicio, :fim) ON CONFLICT DO NOTHING", nativeQuery = true)
    int inserirSeAusente(@Param("id") UUID id,
                         @Param("usuarioId") UUID usuarioId,
                         @Param("inicio") LocalDate inicio,
                         @Param("fim") LocalDate fim);
}
