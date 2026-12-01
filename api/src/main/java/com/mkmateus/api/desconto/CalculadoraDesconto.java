package com.mkmateus.api.desconto;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class CalculadoraDesconto {
    private CalculadoraDesconto() {
    }

    public static BigDecimal valor(ModoDesconto modo, BigDecimal informado, BigDecimal comissao) {
        if (modo == ModoDesconto.VALOR) {
            return informado.setScale(2, RoundingMode.HALF_UP);
        }
        return comissao.multiply(informado).divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);
    }

    public static BigDecimal liquido(BigDecimal comissao, BigDecimal descontos) {
        return comissao.subtract(descontos).setScale(2, RoundingMode.HALF_UP);
    }

    public static boolean somaNaoPassaDaBase(BigDecimal comissao, BigDecimal somaDescontos) {
        return somaDescontos.compareTo(comissao) <= 0;
    }
}
