// Tipos escritos a partir de apoio/CONTRATO-API-FRONTEND.md.
// Valores monetários chegam como string decimal ("125.50").
export type StatusCiclo = 'ABERTO' | 'FECHADO';
export type ModoDesconto = 'VALOR' | 'PERCENTUAL';

export interface Pagina<T> {
  conteudo: T[];
  pagina: number;
  tamanho: number;
  totalElementos: number;
  totalPaginas: number;
}

export interface Usuario {
  id: string;
  nome: string;
  username: string;
  email: string;
  temSenha: boolean;
  temGoogle: boolean;
  cicloConfigurado: boolean;
}

export interface Servico { id: string; nome: string; valorSugerido: string | null; ativo: boolean }
export interface Cliente { id: string; nome: string; nomeNormalizado: string; telefone: string | null; observacao: string | null; ativo: boolean }
export interface TipoDesconto { id: string; nome: string; ativo: boolean }

export interface DescontoRequest { tipoDescontoId: string; modo: ModoDesconto; valor: number; descricao?: string }

export interface LancamentoRequest {
  servicoId: string;
  clienteId: string;
  data: string;
  valorBruto: number;
  percentual: number;
  observacao?: string;
  descontos?: DescontoRequest[];
  versao?: number;
}

export interface DescontoLancamento {
  id: string;
  tipo: { id: string; nome: string };
  modo: ModoDesconto;
  valorInformado: string;
  valorCalculado: string;
  descricao: string | null;
}

export interface Lancamento {
  id: string;
  data: string;
  servico: { id: string; nome: string };
  cliente: { id: string; nome: string };
  valorBruto: string;
  percentual: string;
  comissao: string;
  descontos: DescontoLancamento[];
  totalDescontos: string;
  liquido: string;
  ciclo: { id: string; inicio: string; fim: string };
  versao: number;
  observacao?: string | null;
}

export interface ResumoLancamentos { quantidade: number; bruto: string; comissao: string; descontos: string; liquido: string }
export interface PaginaLancamentos extends Pagina<Lancamento> { resumo: ResumoLancamentos }

export interface DescontoCiclo {
  id: string;
  tipoDescontoId: string;
  tipoDescontoNome: string;
  modo: ModoDesconto;
  valorInformado: string;
  valorCalculado: string;
  descricao: string | null;
}

export interface CicloResumo {
  id: string;
  inicio: string;
  fim: string;
  status: StatusCiclo;
  fechadoEm: string | null;
  quantidade: number;
  totalBruto: string;
  totalComissao: string;
  totalDescontosLancamentos: string;
  totalDescontosCiclo: string;
  totalLiquido: string;
  versao: number;
  descontos: DescontoCiclo[];
}

export interface Dashboard {
  cicloAtual: {
    id: string; inicio: string; fim: string; status: StatusCiclo;
    totalBruto: string; comissao: string; descontos: string; liquido: string;
    quantidade: number; ticketMedio: string | null;
    servicoMaisRentavel: { id: string; nome: string; comissao: string } | null;
  } | null;
  cicloAnterior: { id: string; inicio: string; fim: string; comissao: string; liquido: string } | null;
  variacao: { comissaoPercentual: string | null; liquidoPercentual: string | null } | null;
  evolucao: { inicio: string; fim: string; status: StatusCiclo; comissao: string; liquido: string }[];
  acumulado: {
    totalComissoes: string; totalLancamentos: number; clientesAtivos: number;
    clienteTop: { id: string; nome: string; comissao: string } | null; ciclosFechados: number;
  };
}

export interface ConfigCiclo { tipo: 'SEMANAL' | 'QUINZENAL' | 'MENSAL'; contagem: 'CALENDARIO' | 'A_PARTIR_DE_DATA'; dataInicial: string | null; vigenteAPartirDe?: string }

export interface Coluna { codigo: string; rotulo: string; tipo: 'TEXTO' | 'MOEDA' | 'INTEIRO' | 'DATA' | 'PERCENTUAL' }
export interface Relatorio {
  codigo: string; titulo: string; colunas: Coluna[];
  linhas: Record<string, string | number | null>[];
  totais: Record<string, string | number | null> | null;
  truncado: boolean; geradoEm: string;
}
