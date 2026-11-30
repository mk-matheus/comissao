package com.mkmateus.api.ciclo;

import com.mkmateus.api.common.jpa.RecursoUsuarioRepository;

public interface ConfiguracaoCicloRepository extends RecursoUsuarioRepository<ConfiguracaoCiclo> {
    boolean existsByUsuarioId(java.util.UUID usuarioId);
}
