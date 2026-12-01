package com.mkmateus.api.ciclo;

import java.time.LocalDate;
import java.util.Objects;

/**
 * Configuração de ciclo em forma de valor puro (sem JPA), usada pelo {@link CicloCalculator}.
 *
 * @param dataInicial âncora; obrigatória quando a contagem é {@link ContagemCiclo#A_PARTIR_DE_DATA}
 * @param vigenteAPartirDe primeiro dia em que a regra vale
 */
public record RegraCiclo(TipoCiclo tipo,
                         ContagemCiclo contagem,
                         LocalDate dataInicial,
                         LocalDate vigenteAPartirDe) {

    public RegraCiclo {
        Objects.requireNonNull(tipo, "tipo");
        Objects.requireNonNull(contagem, "contagem");
        Objects.requireNonNull(vigenteAPartirDe, "vigenteAPartirDe");
        if (contagem == ContagemCiclo.A_PARTIR_DE_DATA && dataInicial == null) {
            throw new IllegalArgumentException("dataInicial é obrigatória em A_PARTIR_DE_DATA");
        }
    }
}
