package com.mkmateus.api.ciclo;

import java.time.LocalDate;

/** Intervalo fechado de datas {@code [inicio, fim]} de um ciclo de pagamento. */
public record Periodo(LocalDate inicio, LocalDate fim) {

    public Periodo {
        if (inicio == null || fim == null || fim.isBefore(inicio)) {
            throw new IllegalArgumentException("Período inválido: " + inicio + " a " + fim);
        }
    }

    public boolean contem(LocalDate data) {
        return !data.isBefore(inicio) && !data.isAfter(fim);
    }
}
