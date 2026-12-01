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
    CLIENTE_DUPLICADO(HttpStatus.CONFLICT, "Já existe um cliente com este nome."),
    CICLO_NAO_CONFIGURADO(HttpStatus.UNPROCESSABLE_ENTITY, "Defina o seu ciclo de pagamento para continuar."),
    SERVICO_INATIVO(HttpStatus.UNPROCESSABLE_ENTITY, "Este serviço está inativo."),
    CLIENTE_INATIVO(HttpStatus.UNPROCESSABLE_ENTITY, "Este cliente está inativo."),
    TIPO_DESCONTO_INATIVO(HttpStatus.UNPROCESSABLE_ENTITY, "Este tipo de desconto está inativo."),
    DATA_FUTURA(HttpStatus.UNPROCESSABLE_ENTITY, "Não é permitido lançar uma data futura."),
    CICLO_FECHADO(HttpStatus.CONFLICT, "Este ciclo já foi fechado."),
    DESCONTO_EXCEDE_BASE(HttpStatus.UNPROCESSABLE_ENTITY, "A soma dos descontos não pode ultrapassar a comissão."),
    CONFLITO_VERSAO(HttpStatus.CONFLICT, "Este lançamento foi alterado por outra operação."),
    CICLO_JA_FECHADO(HttpStatus.CONFLICT, "Este ciclo já foi fechado."),
    CICLO_NAO_FECHADO(HttpStatus.CONFLICT, "Este ciclo não está fechado."),
    RELATORIO_INVALIDO(HttpStatus.BAD_REQUEST, "Parâmetros do relatório inválidos."),
    RELATORIO_MUITO_GRANDE(HttpStatus.UNPROCESSABLE_ENTITY, "O relatório excede o limite de 20.000 linhas.");

    private final HttpStatus status;
    private final String titulo;

    ErrorCode(HttpStatus status, String titulo) {
        this.status = status;
        this.titulo = titulo;
    }

    public HttpStatus status() { return status; }
    public String titulo() { return titulo; }
}
