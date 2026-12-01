package com.mkmateus.api.lancamento;

import com.mkmateus.api.desconto.ModoDesconto;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class LancamentoDtos {
    private LancamentoDtos() {
    }

    public record DescontoRequest(@NotNull UUID tipoDescontoId,
                                  @NotNull ModoDesconto modo,
                                  @NotNull @DecimalMin("0.01") @Digits(integer = 12, fraction = 2) BigDecimal valor,
                                  @Size(max = 200) String descricao) {
    }

    public record LancamentoRequest(@NotNull UUID servicoId,
                                    @NotNull UUID clienteId,
                                    @NotNull LocalDate data,
                                    @NotNull @DecimalMin("0.01") @Digits(integer = 10, fraction = 2) BigDecimal valorBruto,
                                    @NotNull @DecimalMin("0") @Digits(integer = 3, fraction = 2) @Max(100) BigDecimal percentual,
                                    @Size(max = 500) String observacao,
                                    @Valid List<DescontoRequest> descontos) {
    }

    public record LancamentoEdicao(@NotNull UUID servicoId,
                                   @NotNull UUID clienteId,
                                   @NotNull LocalDate data,
                                   @NotNull @DecimalMin("0.01") @Digits(integer = 10, fraction = 2) BigDecimal valorBruto,
                                   @NotNull @DecimalMin("0") @Digits(integer = 3, fraction = 2) @Max(100) BigDecimal percentual,
                                   @Size(max = 500) String observacao,
                                   @Valid List<DescontoRequest> descontos,
                                   @NotNull Long versao) {
    }

    public record ResumoDesconto(UUID id, Identificador tipo, ModoDesconto modo,
                                 String valorInformado, String valorCalculado, String descricao) {
    }

    public record Identificador(UUID id, String nome) {
    }

    public record Item(UUID id, LocalDate data, Identificador servico, Identificador cliente,
                       String valorBruto, String percentual, String comissao,
                       List<ResumoDesconto> descontos, String totalDescontos, String liquido,
                       CicloIdentificador ciclo, Long versao) {
    }

    public record CicloIdentificador(UUID id, LocalDate inicio, LocalDate fim) {
    }

    public record Resumo(long quantidade, String bruto, String comissao,
                         String descontos, String liquido) {
    }

    public record Pagina<T>(List<T> conteudo, int pagina, int tamanho,
                            long totalElementos, int totalPaginas, Resumo resumo) {
    }
}
