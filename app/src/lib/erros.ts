// Catálogo de mensagens por `code` (plano, seção 7.1). O texto do back não é estável.
const MENSAGENS: Record<string, string> = {
  VALIDACAO: 'Confira os campos destacados.',
  NAO_AUTENTICADO: 'Sua sessão expirou. Entre novamente.',
  CREDENCIAIS_INVALIDAS: 'E-mail, usuário ou senha incorretos.',
  SESSAO_INVALIDA: 'Sua sessão foi encerrada. Entre novamente.',
  TOKEN_GOOGLE_INVALIDO: 'Não foi possível entrar com o Google.',
  EMAIL_NAO_VERIFICADO: 'Confirme seu e-mail para continuar.',
  RECURSO_NAO_ENCONTRADO: 'Não encontramos este item.',
  USERNAME_EM_USO: 'Este nome de usuário já está em uso.',
  EMAIL_EM_USO: 'Já existe um cadastro com este e-mail.',
  CODIGO_INVALIDO: 'Código incorreto.',
  CODIGO_EXPIRADO: 'Este código expirou. Peça um novo.',
  TENTATIVAS_EXCEDIDAS: 'Muitas tentativas. Peça um novo código.',
  LIMITE_EXCEDIDO: 'Muitas tentativas. Tente de novo em instantes.',
  CLIENTE_DUPLICADO: 'Já existe um cliente com este nome. Selecione-o ou diferencie o nome.',
  SERVICO_INATIVO: 'Este serviço está inativo.',
  CLIENTE_INATIVO: 'Este cliente está inativo.',
  TIPO_DESCONTO_INATIVO: 'Este tipo de desconto está inativo.',
  DATA_FUTURA: 'A data não pode ser futura.',
  CICLO_FECHADO: 'Este ciclo está fechado. Reabra para lançar.',
  CICLO_JA_FECHADO: 'Este ciclo já está fechado.',
  CICLO_NAO_FECHADO: 'Este ciclo já está aberto.',
  CICLO_NAO_CONFIGURADO: 'Defina como seus ciclos funcionam antes de lançar.',
  DESCONTO_EXCEDE_BASE: 'Os descontos não podem passar do valor da comissão.',
  CONFLITO_VERSAO: 'Este item foi alterado em outro lugar. Recarregue.',
  RELATORIO_INVALIDO: 'Esta combinação de relatório não é válida.',
  RELATORIO_MUITO_GRANDE: 'Resultado muito grande. Refine os filtros.',
  ERRO_INTERNO: 'Algo deu errado do nosso lado. Tente novamente.',
  REDE: 'Sem conexão. Verifique a internet e tente de novo.',
};

export class ApiError extends Error {
  constructor(
    public status: number,
    public code: string,
    public detail?: string,
    public fields: { campo: string; mensagem: string }[] = [],
    public extra: Record<string, unknown> = {},
  ) {
    super(MENSAGENS[code] ?? detail ?? 'Erro inesperado.');
  }
}

export const mensagemDeErro = (e: unknown): string =>
  e instanceof ApiError ? (MENSAGENS[e.code] ?? e.detail ?? 'Erro inesperado.') : MENSAGENS.REDE!;

export const codigoDeErro = (e: unknown) => (e instanceof ApiError ? e.code : null);
