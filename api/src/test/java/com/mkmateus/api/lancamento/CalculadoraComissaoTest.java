package com.mkmateus.api.lancamento;

import com.mkmateus.api.desconto.CalculadoraDesconto;
import com.mkmateus.api.desconto.ModoDesconto;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class CalculadoraComissaoTest {
    @Test
    void calculaOsVetoresCompartilhados() {
        assertThat(comissao("100.00", "33.33")).isEqualByComparingTo("33.33");
        assertThat(comissao("150.00", "40")).isEqualByComparingTo("60.00");
        assertThat(comissao("19.99", "12.5")).isEqualByComparingTo("2.50");
        assertThat(comissao("0.01", "50")).isEqualByComparingTo("0.01");
        assertThat(comissao("99.99", "33.33")).isEqualByComparingTo("33.33");
    }

    @Test
    void calculaDescontosValorPercentualLiquidoEBloqueio() {
        BigDecimal comissao = new BigDecimal("60.00");
        assertThat(CalculadoraDesconto.valor(ModoDesconto.PERCENTUAL, new BigDecimal("10"), comissao))
                .isEqualByComparingTo("6.00");
        assertThat(CalculadoraDesconto.valor(ModoDesconto.PERCENTUAL, new BigDecimal("33.33"),
                new BigDecimal("2.50"))).isEqualByComparingTo("0.83");
        assertThat(CalculadoraDesconto.liquido(comissao, new BigDecimal("6.00")))
                .isEqualByComparingTo("54.00");
        assertThat(CalculadoraDesconto.somaNaoPassaDaBase(comissao, new BigDecimal("60.01")))
                .isFalse();
    }

    private static BigDecimal comissao(String bruto, String percentual) {
        return CalculadoraComissao.comissao(new BigDecimal(bruto), new BigDecimal(percentual));
    }
}
