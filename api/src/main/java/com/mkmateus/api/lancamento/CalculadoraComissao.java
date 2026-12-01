package com.mkmateus.api.lancamento;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class CalculadoraComissao {
    private CalculadoraComissao() {
    }

    public static BigDecimal comissao(BigDecimal bruto, BigDecimal percentual) {
        if (bruto == null || percentual == null) {
            throw new IllegalArgumentException("Valores obrigatorios");
        }
        return bruto.multiply(percentual).divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);
    }
}
