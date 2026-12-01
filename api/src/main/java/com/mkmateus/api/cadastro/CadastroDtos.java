package com.mkmateus.api.cadastro;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public final class CadastroDtos {
    private CadastroDtos() { }
    public record Conta(String id, String nome, String username, String email, boolean temSenha, boolean temGoogle, boolean cicloConfigurado) { }
    public record AtualizarConta(@NotBlank @Size(min = 2, max = 120) String nome,
                                 @NotBlank @Pattern(regexp = "(?i)[a-z0-9._]{3,30}") String username) { }
    public record ServicoRequest(@NotBlank @Size(max = 100) String nome,
                                 @DecimalMin(value = "0.01") @Digits(integer = 10, fraction = 2) BigDecimal valorSugerido) { }
    public record TipoDescontoRequest(@NotBlank @Size(max = 60) String nome) { }
    public record ClienteRequest(@NotBlank @Size(max = 120) String nome,
                                 @Pattern(regexp = "[0-9+() \\-]{0,20}") String telefone,
                                 @Size(max = 500) String observacao) { }
    public record Ativo(@NotNull Boolean ativo) { }
    public record ServicoItem(UUID id, String nome, String valorSugerido, boolean ativo) { }
    public record TipoDescontoItem(UUID id, String nome, boolean ativo) { }
    public record ClienteItem(UUID id, String nome, String nomeNormalizado, String telefone, String observacao, boolean ativo) { }
    public record ClienteExistente(UUID id, String nome, boolean ativo) { }
    public record Pagina<T>(java.util.List<T> conteudo, int pagina, int tamanho, long totalElementos, int totalPaginas) { }
    public record ClientePerfil(long totalAtendimentos, String comissaoGerada,
                                LocalDate primeiraVisita, LocalDate ultimaVisita) { }
    public record ClienteDetalhe(ClienteItem cliente, ClientePerfil resumo) { }
}
