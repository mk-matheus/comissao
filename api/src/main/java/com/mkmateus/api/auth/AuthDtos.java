package com.mkmateus.api.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class AuthDtos {
    private AuthDtos() { }
    public record Cadastro(@NotBlank @Size(min = 2, max = 120) String nome,
                           @NotBlank @Size(max = 30) String username,
                           @NotBlank @Email @Size(max = 254) String email,
                           @NotBlank @Size(min = 8, max = 72) String senha) { }
    public record EmailRequest(@NotBlank @Email @Size(max = 254) String email) { }
    public record Verificacao(@NotBlank @Email @Size(max = 254) String email,
                              @NotBlank @Pattern(regexp = "[0-9]{6}") String codigo) { }
    public record Login(@NotBlank @Size(max = 254) String identificador,
                        @NotBlank @Size(max = 72) String senha) { }
    public record EmailResponse(String email) { }
    public record Disponibilidade(boolean disponivel) { }
    public record Token(String accessToken, java.time.Instant expiraEm) { }
    public record RecuperarSenha(@NotBlank @Email @Size(max = 254) String email) { }
    public record RedefinirSenha(@NotBlank @Email @Size(max = 254) String email,
                                 @NotBlank @Pattern(regexp = "[0-9]{6}") String codigo,
                                 @NotBlank @Size(min = 8, max = 72) String novaSenha) { }
    public record Google(@NotBlank String idToken) { }
}
