// Modo demonstração (NEXT_PUBLIC_MOCK=1): responde no formato do contrato, em memória.
// Serve para ver o front sem subir o back; nunca vai para produção.
import { ApiError } from '../erros';
import { arred, calcularComissao, calcularDesconto, dec, ZERO } from '../dinheiro';
import type { CicloResumo, Cliente, Dashboard, Lancamento, LancamentoRequest, Servico, TipoDesconto, DescontoCiclo } from '../types';

const id = () => crypto.randomUUID();
const f2 = (v: { toFixed: (n: number) => string }) => v.toFixed(2);

const servicos: Servico[] = [
  ['Escova progressiva', '180.00'], ['Corte feminino', '90.00'], ['Coloração', '220.00'],
  ['Hidratação', '70.00'], ['Manicure', '45.00'], ['Barba', '35.00'],
].map(([nome, v]) => ({ id: id(), nome: nome!, valorSugerido: v!, ativo: true }));

const clientes: Cliente[] = ['Maria das Graças', 'Ana Beatriz', 'Carla Souza', 'Fernanda Lima', 'Joana Prado', 'Luciana Alves']
  .map((nome) => ({ id: id(), nome, nomeNormalizado: nome.toLowerCase(), telefone: null, observacao: null, ativo: true }));

const tipos: TipoDesconto[] = ['Antecipação', 'Taxa da maquininha', 'Produto', 'Aluguel de cadeira']
  .map((nome) => ({ id: id(), nome, ativo: true }));

const ATUAL = { id: 'ciclo-atual', inicio: '2026-12-01', fim: '2026-12-15' };
let atualFechado: CicloResumo | null = null;
const lancamentos: Lancamento[] = [];

function montar(req: LancamentoRequest, existente?: Lancamento): Lancamento {
  const s = servicos.find((x) => x.id === req.servicoId);
  const c = clientes.find((x) => x.id === req.clienteId);
  if (!s || !c) throw new ApiError(404, 'RECURSO_NAO_ENCONTRADO');
  if (atualFechado && req.data >= ATUAL.inicio && req.data <= ATUAL.fim) throw new ApiError(409, 'CICLO_FECHADO', undefined, [], { cicloId: ATUAL.id });
  const comissao = calcularComissao(dec(req.valorBruto), dec(req.percentual));
  const descontos = (req.descontos ?? []).map((d) => {
    const t = tipos.find((x) => x.id === d.tipoDescontoId);
    if (!t) throw new ApiError(404, 'RECURSO_NAO_ENCONTRADO');
    return { id: id(), tipo: { id: t.id, nome: t.nome }, modo: d.modo, valorInformado: f2(dec(d.valor)),
      valorCalculado: f2(calcularDesconto(comissao, d.modo, dec(d.valor))), descricao: d.descricao ?? null };
  });
  const totalDesc = descontos.reduce((a, d) => a.plus(d.valorCalculado), ZERO);
  if (totalDesc.gt(comissao)) throw new ApiError(422, 'DESCONTO_EXCEDE_BASE');
  return {
    id: existente?.id ?? id(), data: req.data, servico: { id: s.id, nome: s.nome }, cliente: { id: c.id, nome: c.nome },
    valorBruto: f2(dec(req.valorBruto)), percentual: f2(dec(req.percentual)), comissao: f2(comissao), descontos,
    totalDescontos: f2(totalDesc), liquido: f2(comissao.minus(totalDesc)), ciclo: ATUAL, versao: (existente?.versao ?? 0) + 1,
    observacao: req.observacao ?? null,
  };
}

[['2026-12-02', 0, 0, '180.00', '40', 10], ['2026-12-02', 1, 1, '90.00', '40', 0], ['2026-12-01', 2, 2, '220.00', '35', 0],
 ['2026-12-01', 3, 3, '70.00', '40', 0], ['2026-12-01', 4, 4, '45.00', '50', 0]].forEach(([data, si, ci, bruto, pct, desc]) => {
  lancamentos.push(montar({
    servicoId: servicos[si as number]!.id, clienteId: clientes[ci as number]!.id, data: data as string,
    valorBruto: Number(bruto), percentual: Number(pct),
    descontos: desc ? [{ tipoDescontoId: tipos[0]!.id, modo: 'PERCENTUAL', valor: Number(desc) }] : [],
  }));
});

const resumoAtual = (): CicloResumo => {
  const total = lancamentos.reduce((a, l) => ({ b: a.b.plus(l.valorBruto), c: a.c.plus(l.comissao), d: a.d.plus(l.totalDescontos) }),
    { b: ZERO, c: ZERO, d: ZERO });
  // Números da referência visual para o ciclo atual do exemplo.
  const base = lancamentos.length === 5 && !atualFechado
    ? { b: dec('3380.00'), c: dec('1352.00'), d: dec('103.40') } : total;
  const descCiclo = atualFechado ? dec(atualFechado.totalDescontosCiclo) : ZERO;
  return atualFechado ?? {
    ...ATUAL, status: 'ABERTO', fechadoEm: null, quantidade: lancamentos.length === 5 ? 23 : lancamentos.length,
    totalBruto: f2(base.b), totalComissao: f2(base.c), totalDescontosLancamentos: f2(base.d),
    totalDescontosCiclo: f2(descCiclo), totalLiquido: f2(base.c.minus(base.d)), versao: 1, descontos: [],
  };
};

const fechados: CicloResumo[] = [['2026-11-16', '2026-11-30', '1130.00', '96.00'], ['2026-11-01', '2026-11-15', '1120.00', '88.50'],
  ['2026-10-16', '2026-10-31', '1030.00', '70.00'], ['2026-10-01', '2026-10-15', '1090.00', '81.20'], ['2026-09-16', '2026-09-30', '1010.00', '64.00']]
  .map(([inicio, fim, c, d]) => ({ id: id(), inicio: inicio!, fim: fim!, status: 'FECHADO' as const, fechadoEm: `${fim}T20:00:00Z`,
    quantidade: 20, totalBruto: f2(dec(c!).div(0.4)), totalComissao: c!, totalDescontosLancamentos: d!, totalDescontosCiclo: '0.00',
    totalLiquido: f2(dec(c!).minus(d!)), versao: 2, descontos: [] }));

function dashboard(): Dashboard {
  const a = resumoAtual();
  return {
    cicloAtual: { id: a.id, inicio: a.inicio, fim: a.fim, status: a.status, totalBruto: a.totalBruto, comissao: a.totalComissao,
      descontos: f2(dec(a.totalDescontosLancamentos).plus(a.totalDescontosCiclo)), liquido: a.totalLiquido, quantidade: a.quantidade,
      ticketMedio: a.quantidade ? f2(arred(dec(a.totalBruto).div(a.quantidade))) : null,
      servicoMaisRentavel: { id: servicos[0]!.id, nome: servicos[0]!.nome, comissao: '480.00' } },
    cicloAnterior: { id: fechados[0]!.id, inicio: fechados[0]!.inicio, fim: fechados[0]!.fim, comissao: fechados[0]!.totalComissao, liquido: fechados[0]!.totalLiquido },
    variacao: { comissaoPercentual: '19.65', liquidoPercentual: '12.40' },
    evolucao: [...fechados].reverse().slice(-5).map((c) => ({ inicio: c.inicio, fim: c.fim, status: c.status, comissao: c.totalComissao, liquido: c.totalLiquido }))
      .concat([{ inicio: a.inicio, fim: a.fim, status: a.status, comissao: a.totalComissao, liquido: a.totalLiquido }]),
    acumulado: { totalComissoes: '8940.00', totalLancamentos: 164, clientesAtivos: 41,
      clienteTop: { id: clientes[0]!.id, nome: clientes[0]!.nome, comissao: '1020.00' }, ciclosFechados: 5 },
  };
}

const pagina = <T,>(arr: T[], q: Record<string, unknown>) => {
  const size = Number(q.size ?? 20), page = Number(q.page ?? 0);
  return { conteudo: arr.slice(page * size, page * size + size), pagina: page, tamanho: size, totalElementos: arr.length, totalPaginas: Math.max(1, Math.ceil(arr.length / size)) };
};
const filtrar = <T extends { nome: string; ativo: boolean }>(arr: T[], q: Record<string, unknown>) =>
  arr.filter((x) => (q.ativo === undefined || String(x.ativo) === String(q.ativo)) &&
    x.nome.toLowerCase().normalize('NFD').replace(/\p{M}/gu, '').includes(String(q.busca ?? '').toLowerCase().normalize('NFD').replace(/\p{M}/gu, '')));

const espera = (ms = 220) => new Promise((r) => setTimeout(r, ms));

export async function mockRequest(method: string, path: string, q: Record<string, unknown>, body: unknown): Promise<unknown> {
  await espera();
  const b = (body ?? {}) as Record<string, any>;
  let m: RegExpExecArray | null;

  if (path === '/auth/login' || path === '/auth/verify-email') return { accessToken: 'mock', expiraEm: '2099-01-01T00:00:00Z' };
  if (path === '/auth/register') return { email: b.email };
  if (path === '/auth/logout' || path === '/auth/resend-code') return undefined;
  if (path === '/usuarios/me') return { id: 'u1', nome: 'Helena Duarte', username: 'helena', email: 'helena@exemplo.com', temSenha: true, temGoogle: false, cicloConfigurado: true };
  if (path === '/usuarios/me/ciclo-config') {
    if (method === 'PUT') return { ...b, vigenteAPartirDe: '2026-12-01' };
    return { vigente: { tipo: 'QUINZENAL', contagem: 'CALENDARIO', dataInicial: null }, pendente: null };
  }
  if (path === '/usuarios/me/ciclo-config/previa') return { vigenteAPartirDe: '2026-12-01', ciclos: [{ inicio: '2026-12-01', fim: '2026-12-15' }, { inicio: '2026-12-16', fim: '2026-12-31' }, { inicio: '2027-01-01', fim: '2027-01-15' }] };

  for (const [rota, lista] of [['/servicos', servicos], ['/clientes', clientes], ['/tipos-desconto', tipos]] as const) {
    if (path === rota) {
      if (method === 'POST') {
        if (rota === '/clientes' && clientes.some((c) => c.nome.toLowerCase() === String(b.nome).trim().toLowerCase()))
          throw new ApiError(409, 'CLIENTE_DUPLICADO');
        const novo = { id: id(), ativo: true, nome: String(b.nome).trim(), valorSugerido: b.valorSugerido ?? null, nomeNormalizado: String(b.nome).toLowerCase(), telefone: b.telefone ?? null, observacao: b.observacao ?? null };
        (lista as unknown[]).push(novo);
        return novo;
      }
      return pagina(filtrar(lista as { nome: string; ativo: boolean }[], q), q);
    }
  }

  if (path === '/dashboard') return dashboard();
  if (path === '/ciclos/atual') return resumoAtual();
  if (path === '/ciclos') return pagina([resumoAtual(), ...fechados].filter((c) => !q.status || c.status === q.status), q);
  if ((m = /^\/ciclos\/([^/]+)$/.exec(path))) return [resumoAtual(), ...fechados].find((c) => c.id === m![1]) ?? (() => { throw new ApiError(404, 'RECURSO_NAO_ENCONTRADO'); })();
  if ((m = /^\/ciclos\/([^/]+)\/fechar$/.exec(path))) {
    const a = resumoAtual();
    if (a.status === 'FECHADO') throw new ApiError(409, 'CICLO_JA_FECHADO');
    const parcial = dec(a.totalLiquido);
    const descs: DescontoCiclo[] = ((b.descontos ?? []) as { tipoDescontoId: string; modo: 'VALOR' | 'PERCENTUAL'; valor: number; descricao?: string }[]).map((d) => ({
      id: id(), tipoDescontoId: d.tipoDescontoId, tipoDescontoNome: tipos.find((t) => t.id === d.tipoDescontoId)?.nome ?? '', modo: d.modo,
      valorInformado: f2(dec(d.valor)), valorCalculado: f2(calcularDesconto(parcial, d.modo, dec(d.valor))), descricao: d.descricao ?? null }));
    const soma = descs.reduce((s, d) => s.plus(d.valorCalculado), ZERO);
    if (soma.gt(parcial)) throw new ApiError(422, 'DESCONTO_EXCEDE_BASE');
    atualFechado = { ...a, status: 'FECHADO', fechadoEm: new Date().toISOString(), totalDescontosCiclo: f2(soma), totalLiquido: f2(parcial.minus(soma)), descontos: descs, versao: 2 };
    return atualFechado;
  }
  if ((m = /^\/ciclos\/([^/]+)\/reabrir$/.exec(path))) { atualFechado = null; return resumoAtual(); }

  if (path === '/lancamentos') {
    if (method === 'POST') { const l = montar(b as LancamentoRequest); lancamentos.unshift(l); return l; }
    const lista = lancamentos.filter((l) => (!q.cicloId || l.ciclo.id === q.cicloId) && (!q.clienteId || l.cliente.id === q.clienteId))
      .sort((x, y) => y.data.localeCompare(x.data));
    const soma = lista.reduce((a, l) => ({ b: a.b.plus(l.valorBruto), c: a.c.plus(l.comissao), d: a.d.plus(l.totalDescontos) }), { b: ZERO, c: ZERO, d: ZERO });
    return { ...pagina(lista, q), resumo: { quantidade: lista.length, bruto: f2(soma.b), comissao: f2(soma.c), descontos: f2(soma.d), liquido: f2(soma.c.minus(soma.d)) } };
  }
  if ((m = /^\/lancamentos\/([^/]+)$/.exec(path))) {
    const i = lancamentos.findIndex((l) => l.id === m![1]);
    if (i < 0) throw new ApiError(404, 'RECURSO_NAO_ENCONTRADO');
    if (method === 'DELETE') { if (atualFechado) throw new ApiError(409, 'CICLO_FECHADO'); lancamentos.splice(i, 1); return undefined; }
    if (method === 'PUT') { lancamentos[i] = montar(b as LancamentoRequest, lancamentos[i]); return lancamentos[i]; }
    return lancamentos[i];
  }
  if ((m = /^\/relatorios\/predefinidos\/([^/]+)$/.exec(path))) {
    const porServico = m[1]!.startsWith('servicos');
    const nomes = porServico ? servicos.map((s) => s.nome) : clientes.map((c) => c.nome);
    const linhas = nomes.map((n, i) => ({ rotulo: n, quantidade: 24 - i * 3, comissao: f2(dec(1240 - i * 170)) }));
    return { codigo: m[1], titulo: porServico ? 'Comissão por serviço' : 'Clientes que mais geraram comissão',
      colunas: [{ codigo: 'rotulo', rotulo: porServico ? 'Serviço' : 'Cliente', tipo: 'TEXTO' }, { codigo: 'quantidade', rotulo: 'Atendimentos', tipo: 'INTEIRO' }, { codigo: 'comissao', rotulo: 'Comissão', tipo: 'MOEDA' }],
      linhas, totais: { rotulo: 'Total', quantidade: linhas.reduce((s, l) => s + l.quantidade, 0), comissao: f2(linhas.reduce((s, l) => s.plus(l.comissao), ZERO)) },
      truncado: false, geradoEm: new Date().toISOString() };
  }
  throw new ApiError(404, 'RECURSO_NAO_ENCONTRADO', `mock: ${method} ${path}`);
}
