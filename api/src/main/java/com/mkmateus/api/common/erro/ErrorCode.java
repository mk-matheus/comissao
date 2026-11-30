package com.mkmateus.api.common.erro;

import org.springframework.http.HttpStatus;

public enum ErrorCode {
    VALIDACAO(HttpStatus.BAD_REQUEST, "Dados inválidos"),
    NAO_AUTENTICADO(HttpStatus.UNAUTHORIZED, "Sua sessão expirou. Entre novamente."),
    ACESSO_NEGADO(HttpStatus.FORBIDDEN, "Acesso negado"),
    RECURSO_NAO_ENCONTRADO(HttpStatus.NOT_FOUND, "Não encontramos este item."),
    ERRO_INTERNO(HttpStatus.INTERNAL_SERVER_ERROR, "Erro interno. Tente novamente."),
    USERNAME_EM_USO(HttpStatus.CONFLICT, "Este nome de usuário já está em uso."),
    EMAIL_EM_USO(HttpStatus.CONFLICT, "Já existe um cadastro com este e-mail."),
    CREDENCIAIS_INVALIDAS(HttpStatus.UNAUTHORIZED, "E-mail, usuário ou senha incorretos."),
    EMAIL_NAO_VERIFICADO(HttpStatus.FORBIDDEN, "Confirme seu e-mail para continuar."),
    CODIGO_INVALIDO(HttpStatus.BAD_REQUEST, "Código incorreto."),
    CODIGO_EXPIRADO(HttpStatus.BAD_REQUEST, "Este código expirou. Peça um novo código."),
    TENTATIVAS_EXCEDIDAS(HttpStatus.BAD_REQUEST, "Muitas tentativas. Peça um novo código."),
    LIMITE_EXCEDIDO(HttpStatus.TOO_MANY_REQUESTS, "Muitas tentativas. Tente de novo em instantes."),
    SESSAO_INVALIDA(HttpStatus.UNAUTHORIZED, "Sua sessão foi encerrada. Entre novamente."),
    TOKEN_GOOGLE_INVALIDO(HttpStatus.UNAUTHORIZED, "Não foi possível entrar com o Google."),
    CLIENTE_DUPLICADO(HttpStatus.CONFLICT, "Já existe um cliente com este nome.");

    private final HttpStatus status;
    private final String titulo;

    ErrorCode(HttpStatus status, String titulo) {
        this.status = status;
        this.titulo = titulo;
    }

    public HttpStatus status() { return status; }
    public String titulo() { return titulo; }
}
