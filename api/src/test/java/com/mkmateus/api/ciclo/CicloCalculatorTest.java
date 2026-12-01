package com.mkmateus.api.ciclo;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CicloCalculatorTest {

    private static final LocalDate ANTIGA = LocalDate.of(2000, 1, 1);

    private static RegraCiclo calendario(TipoCiclo tipo, LocalDate vigente) {
        return new RegraCiclo(tipo, ContagemCiclo.CALENDARIO, null, vigente);
    }

    private static RegraCiclo ancora(TipoCiclo tipo, String ancora, LocalDate vigente) {
        return new RegraCiclo(tipo, ContagemCiclo.A_PARTIR_DE_DATA, LocalDate.parse(ancora), vigente);
    }

    private static void assertPeriodo(Periodo periodo, String inicio, String fim) {
        assertThat(periodo).isEqualTo(new Periodo(LocalDate.parse(inicio), LocalDate.parse(fim)));
    }

    @ParameterizedTest(name = "{0} {1} -> {2} a {3}")
    @CsvSource({
            // semanal (segunda a domingo)
            "SEMANAL,2026-11-04,2026-11-02,2026-11-08",
            "SEMANAL,2026-11-08,2026-11-02,2026-11-08",
            "SEMANAL,2026-11-09,2026-11-09,2026-11-15",
            "SEMANAL,2026-11-02,2026-11-02,2026-11-08",
            // virada de ano
            "SEMANAL,2026-12-31,2026-12-28,2027-01-03",
            "SEMANAL,2027-01-01,2026-12-28,2027-01-03",
            // quinzenal
            "QUINZENAL,2026-11-04,2026-11-01,2026-11-15",
            "QUINZENAL,2026-11-15,2026-11-01,2026-11-15",
            "QUINZENAL,2026-11-16,2026-11-16,2026-11-30",
            "QUINZENAL,2026-12-31,2026-12-16,2026-12-31",
            "QUINZENAL,2027-01-01,2027-01-01,2027-01-15",
            // bissexto
            "QUINZENAL,2028-02-20,2028-02-16,2028-02-29",
            "QUINZENAL,2026-02-20,2026-02-16,2026-02-28",
            "MENSAL,2028-02-10,2028-02-01,2028-02-29",
            "MENSAL,2026-02-10,2026-02-01,2026-02-28",
            // mensal
            "MENSAL,2026-01-31,2026-01-01,2026-01-31",
            "MENSAL,2026-12-31,2026-12-01,2026-12-31"
    })
    void calendario(TipoCiclo tipo, String data, String inicio, String fim) {
        assertPeriodo(CicloCalculator.calcular(calendario(tipo, ANTIGA), LocalDate.parse(data)), inicio, fim);
    }

    @ParameterizedTest(name = "{0} ancora {1} data {2} -> {3} a {4}")
    @CsvSource({
            // quinzenal a partir de 04/11/2026
            "QUINZENAL,2026-11-04,2026-11-04,2026-11-04,2026-11-18",
            "QUINZENAL,2026-11-04,2026-11-18,2026-11-04,2026-11-18",
            "QUINZENAL,2026-11-04,2026-11-19,2026-11-19,2026-12-03",
            "QUINZENAL,2026-11-04,2026-11-03,2026-10-20,2026-11-03",
            // datas bem anteriores à âncora (n negativo)
            "QUINZENAL,2026-11-04,2026-10-20,2026-10-20,2026-11-03",
            "QUINZENAL,2026-11-04,2026-10-19,2026-10-05,2026-10-19",
            // semanal a partir de 04/11/2026 (quarta)
            "SEMANAL,2026-11-04,2026-11-10,2026-11-04,2026-11-10",
            "SEMANAL,2026-11-04,2026-11-11,2026-11-11,2026-11-17",
            "SEMANAL,2026-11-04,2026-11-03,2026-10-28,2026-11-03",
            // mensal a partir de 31/01/2026 (nunca encadeia o ciclo anterior)
            "MENSAL,2026-01-31,2026-02-27,2026-01-31,2026-02-27",
            "MENSAL,2026-01-31,2026-02-28,2026-02-28,2026-03-30",
            "MENSAL,2026-01-31,2026-03-30,2026-02-28,2026-03-30",
            "MENSAL,2026-01-31,2026-03-31,2026-03-31,2026-04-29",
            "MENSAL,2026-01-31,2026-04-30,2026-04-30,2026-05-30",
            // mensal, datas anteriores à âncora
            "MENSAL,2026-01-31,2026-01-30,2025-12-31,2026-01-30",
            "MENSAL,2026-01-31,2025-12-31,2025-12-31,2026-01-30",
            "MENSAL,2026-01-31,2025-12-30,2025-11-30,2025-12-30",
            "MENSAL,2026-01-15,2026-01-14,2025-12-15,2026-01-14",
            // mensal em ano bissexto
            "MENSAL,2028-01-31,2028-02-29,2028-02-29,2028-03-30"
    })
    void aPartirDeData(TipoCiclo tipo, String ancora, String data, String inicio, String fim) {
        var regra = ancora(tipo, ancora, ANTIGA);
        assertPeriodo(CicloCalculator.calcular(regra, LocalDate.parse(data)), inicio, fim);
    }

    @Test
    void trocaDeConfiguracaoCortaOPrimeiroCicloDaNovaRegra() {
        var quinzenal = calendario(TipoCiclo.QUINZENAL, ANTIGA);
        var semanal = ancora(TipoCiclo.SEMANAL, "2026-11-10", LocalDate.of(2026, 11, 16));
        var regras = List.of(quinzenal, semanal);

        assertPeriodo(CicloCalculator.calcular(regras, LocalDate.of(2026, 11, 4)), "2026-11-01", "2026-11-15");
        assertPeriodo(CicloCalculator.calcular(regras, LocalDate.of(2026, 11, 15)), "2026-11-01", "2026-11-15");
        assertPeriodo(CicloCalculator.calcular(regras, LocalDate.of(2026, 11, 16)), "2026-11-16", "2026-11-16");
        assertPeriodo(CicloCalculator.calcular(regras, LocalDate.of(2026, 11, 17)), "2026-11-17", "2026-11-23");
    }

    @Test
    void ordemDaListaNaoImportaEDataAnteriorATodasUsaAMaisAntiga() {
        var antiga = calendario(TipoCiclo.MENSAL, LocalDate.of(2026, 3, 1));
        var nova = calendario(TipoCiclo.QUINZENAL, LocalDate.of(2026, 5, 1));

        assertPeriodo(CicloCalculator.calcular(List.of(nova, antiga), LocalDate.of(2026, 1, 20)), "2026-01-01", "2026-01-31");
        assertPeriodo(CicloCalculator.calcular(List.of(nova, antiga), LocalDate.of(2026, 4, 10)), "2026-04-01", "2026-04-30");
        assertPeriodo(CicloCalculator.calcular(List.of(nova, antiga), LocalDate.of(2026, 5, 20)), "2026-05-16", "2026-05-31");
    }

    @Test
    void regraAntigaNaoUltrapassaOInicioDaProximaVigencia() {
        // vigência da nova regra desalinhada de propósito: o ciclo da regra antiga termina na véspera
        var antiga = calendario(TipoCiclo.MENSAL, ANTIGA);
        var nova = calendario(TipoCiclo.SEMANAL, LocalDate.of(2026, 11, 20));

        assertPeriodo(CicloCalculator.calcular(List.of(antiga, nova), LocalDate.of(2026, 11, 10)), "2026-11-01", "2026-11-19");
        assertPeriodo(CicloCalculator.calcular(List.of(antiga, nova), LocalDate.of(2026, 11, 20)), "2026-11-20", "2026-11-22");
    }

    @Test
    void periodosNuncaSeSobrepoemNemDeixamLacunasMesmoComTrocasDeRegra() {
        var regras = List.of(
                calendario(TipoCiclo.QUINZENAL, ANTIGA),
                ancora(TipoCiclo.SEMANAL, "2026-03-04", LocalDate.of(2026, 4, 1)),
                ancora(TipoCiclo.MENSAL, "2026-01-31", LocalDate.of(2026, 7, 16)),
                calendario(TipoCiclo.MENSAL, LocalDate.of(2027, 1, 1)));

        LocalDate data = LocalDate.of(2025, 12, 1);
        LocalDate limite = LocalDate.of(2028, 3, 1);
        LocalDate fimAnterior = null;
        while (data.isBefore(limite)) {
            Periodo periodo = CicloCalculator.calcular(regras, data);
            assertThat(periodo.contem(data)).as("período de %s contém a data", data).isTrue();
            // o mesmo período é obtido a partir de qualquer dia dele
            assertThat(CicloCalculator.calcular(regras, periodo.inicio())).isEqualTo(periodo);
            assertThat(CicloCalculator.calcular(regras, periodo.fim())).isEqualTo(periodo);
            if (fimAnterior != null && data.equals(fimAnterior.plusDays(1))) {
                assertThat(periodo.inicio()).isEqualTo(data);
            }
            fimAnterior = periodo.fim();
            data = periodo.fim().plusDays(1);
        }
    }

    @Test
    void entradasInvalidasSaoRecusadas() {
        assertThatThrownBy(() -> CicloCalculator.calcular(List.of(), LocalDate.of(2026, 1, 1)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RegraCiclo(TipoCiclo.MENSAL, ContagemCiclo.A_PARTIR_DE_DATA, null, ANTIGA))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Periodo(LocalDate.of(2026, 1, 2), LocalDate.of(2026, 1, 1)))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
