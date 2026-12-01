package com.mkmateus.api.ciclo;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.Comparator;
import java.util.List;

/**
 * Calcula o período do ciclo de uma data. Classe pura, sem dependência de framework.
 *
 * <p>Ciclos "a partir de uma data" são sempre derivados da âncora (nunca encadeando o ciclo
 * anterior), o que evita deriva de dia em meses curtos (ex.: 31/jan + 1 mês).
 */
public final class CicloCalculator {

    private static final int DIAS_SEMANA = 7;
    private static final int DIAS_QUINZENA = 15;

    private CicloCalculator() {
    }

    /**
     * Período de {@code data} segundo uma única regra, sem considerar outras vigências.
     */
    public static Periodo calcular(RegraCiclo regra, LocalDate data) {
        return regra.contagem() == ContagemCiclo.CALENDARIO
                ? calendario(regra.tipo(), data)
                : aPartirDaAncora(regra.tipo(), regra.dataInicial(), data);
    }

    /**
     * Resolve a regra vigente para {@code data} e calcula o período, respeitando a troca de regra.
     *
     * <ul>
     *   <li>Vale a regra de maior {@code vigenteAPartirDe} menor ou igual à data; se a data for
     *       anterior a todas, vale a mais antiga.
     *   <li>Corte na troca: se a regra não é a mais antiga, o início nunca é anterior ao início da
     *       sua vigência (o primeiro ciclo da nova regra pode ser mais curto).
     *   <li>Se existe uma regra posterior, o fim nunca ultrapassa o dia anterior ao início dela.
     * </ul>
     *
     * Assim dois períodos calculados por esta função nunca se sobrepõem.
     */
    public static Periodo calcular(List<RegraCiclo> regras, LocalDate data) {
        if (regras.isEmpty()) {
            throw new IllegalArgumentException("Nenhuma regra de ciclo informada");
        }
        List<RegraCiclo> ordenadas = regras.stream()
                .sorted(Comparator.comparing(RegraCiclo::vigenteAPartirDe))
                .toList();
        int indice = 0;
        for (int i = 0; i < ordenadas.size(); i++) {
            if (!ordenadas.get(i).vigenteAPartirDe().isAfter(data)) {
                indice = i;
            }
        }
        RegraCiclo regra = ordenadas.get(indice);
        Periodo bruto = calcular(regra, data);
        LocalDate inicio = bruto.inicio();
        LocalDate fim = bruto.fim();
        if (indice > 0 && inicio.isBefore(regra.vigenteAPartirDe())) {
            inicio = regra.vigenteAPartirDe();
        }
        if (indice + 1 < ordenadas.size()) {
            LocalDate limite = ordenadas.get(indice + 1).vigenteAPartirDe().minusDays(1);
            if (fim.isAfter(limite)) {
                fim = limite;
            }
        }
        return new Periodo(inicio, fim);
    }

    private static Periodo calendario(TipoCiclo tipo, LocalDate data) {
        return switch (tipo) {
            case SEMANAL -> {
                LocalDate inicio = data.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
                yield new Periodo(inicio, inicio.plusDays(DIAS_SEMANA - 1L));
            }
            case QUINZENAL -> data.getDayOfMonth() <= DIAS_QUINZENA
                    ? new Periodo(data.withDayOfMonth(1), data.withDayOfMonth(DIAS_QUINZENA))
                    : new Periodo(data.withDayOfMonth(DIAS_QUINZENA + 1), data.with(TemporalAdjusters.lastDayOfMonth()));
            case MENSAL -> new Periodo(data.withDayOfMonth(1), data.with(TemporalAdjusters.lastDayOfMonth()));
        };
    }

    private static Periodo aPartirDaAncora(TipoCiclo tipo, LocalDate ancora, LocalDate data) {
        return switch (tipo) {
            case SEMANAL -> blocosDeDias(ancora, data, DIAS_SEMANA);
            case QUINZENAL -> blocosDeDias(ancora, data, DIAS_QUINZENA);
            case MENSAL -> mensal(ancora, data);
        };
    }

    private static Periodo blocosDeDias(LocalDate ancora, LocalDate data, int tamanho) {
        long n = Math.floorDiv(ChronoUnit.DAYS.between(ancora, data), (long) tamanho);
        LocalDate inicio = ancora.plusDays(n * tamanho);
        return new Periodo(inicio, inicio.plusDays(tamanho - 1L));
    }

    private static Periodo mensal(LocalDate ancora, LocalDate data) {
        // ChronoUnit.MONTHS trunca em direção a zero; os laços corrigem para o piso (datas anteriores à âncora).
        long n = ChronoUnit.MONTHS.between(ancora, data);
        while (ancora.plusMonths(n).isAfter(data)) {
            n--;
        }
        while (!ancora.plusMonths(n + 1).isAfter(data)) {
            n++;
        }
        return new Periodo(ancora.plusMonths(n), ancora.plusMonths(n + 1).minusDays(1));
    }
}
