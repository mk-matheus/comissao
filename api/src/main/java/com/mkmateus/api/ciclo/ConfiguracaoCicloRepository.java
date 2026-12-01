package com.mkmateus.api.ciclo;

import com.mkmateus.api.common.jpa.RecursoUsuarioRepository;

import java.util.List;
import java.util.UUID;

public interface ConfiguracaoCicloRepository extends RecursoUsuarioRepository<ConfiguracaoCiclo> {
    boolean existsByUsuarioId(UUID usuarioId);

    List<ConfiguracaoCiclo> findByUsuarioIdOrderByVigenteAPartirDeAsc(UUID usuarioId);
}
