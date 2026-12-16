'use client';
import { useEffect, useMemo, useRef, useState } from 'react';
import Link from 'next/link';
import { useRouter } from 'next/navigation';
import { useQueryClient } from '@tanstack/react-query';
import { Check, Plus, Trash2 } from 'lucide-react';
import { api } from '@/lib/api';
import { ApiError, codigoDeErro, mensagemDeErro } from '@/lib/erros';
import { calcularComissao, calcularDesconto, dec, fmtBRL, fmtDesconto, parseEntrada, ZERO } from '@/lib/dinheiro';
import { hojeISO, ontemISO } from '@/lib/datas';
import type { Cliente, Lancamento, LancamentoRequest, Pagina, Servico, TipoDesconto } from '@/lib/types';
import { Aviso, Button, Campo, Cabecalho, Input, Segmentado, cn, useToast } from '@/components/ui';
import { Combobox } from '@/components/ui/combobox';

interface Desc { chave: number; tipo: TipoDesconto | null; modo: 'VALOR' | 'PERCENTUAL'; valor: string; descricao: string }
interface Estado { cliente: Cliente | null; servico: Servico | null; bruto: string; pct: string; data: string; temDesc: boolean; descs: Desc[]; obs: string }
const RASCUNHO = 'lancamento-rascunho'; // só dados do formulário, nunca tokens
let seq = 1;
const novaLinha = (): Desc => ({ chave: seq++, tipo: null, modo: 'PERCENTUAL', valor: '', descricao: '' });
const vazio = (data = hojeISO()): Estado => ({ cliente: null, servico: null, bruto: '', pct: '', data, temDesc: false, descs: [], obs: '' });
const num2 = (s: string) => s.replace('.', ',');

function deLancamento(l: Lancamento): Estado {
  return {
    cliente: { id: l.cliente.id, nome: l.cliente.nome } as Cliente, servico: { id: l.servico.id, nome: l.servico.nome } as Servico,
    bruto: num2(l.valorBruto), pct: num2(String(Number(l.percentual))), data: l.data, obs: l.observacao ?? '',
    temDesc: l.descontos.length > 0,
    descs: l.descontos.map((d) => ({ chave: seq++, tipo: { id: d.tipo.id, nome: d.tipo.nome } as TipoDesconto, modo: d.modo, valor: num2(String(Number(d.valorInformado))), descricao: d.descricao ?? '' })),
  };
}

export function LancamentoForm({ inicial }: { inicial?: Lancamento }) {
  const router = useRouter(); const qc = useQueryClient(); const toast = useToast();
  const editando = !!inicial;
  const [s, setS] = useState<Estado>(() => (inicial ? deLancamento(inicial) : vazio()));
  const [mostrarObs, setMostrarObs] = useState(!!inicial?.observacao);
  const [erros, setErros] = useState<Record<string, string>>({});
  const [erroGeral, setErroGeral] = useState<{ texto: string; cicloId?: string } | null>(null);
  const [env, setEnv] = useState(false);
  const refCliente = useRef<HTMLInputElement>(null);
  const hoje = hojeISO();
  const set = (p: Partial<Estado>) => setS((x) => ({ ...x, ...p }));

  // Rascunho: recupera se o PWA recarregar ao voltar do segundo plano.
  useEffect(() => { if (editando) return; try { const r = sessionStorage.getItem(RASCUNHO); if (r) { const d = JSON.parse(r) as Estado; setS(d); setMostrarObs(!!d.obs); } } catch { /* ignora */ } }, [editando]);
  useEffect(() => { if (!editando) try { sessionStorage.setItem(RASCUNHO, JSON.stringify(s)); } catch { /* ignora */ } }, [s, editando]);

  // Prévia: mesma conta do back (big.js, HALF_UP). O valor oficial é sempre o da resposta da API.
  const prev = useMemo(() => {
    const bruto = parseEntrada(s.bruto), pct = parseEntrada(s.pct);
    const comissao = bruto && pct && pct.lte(100) ? calcularComissao(bruto, pct) : ZERO;
    const descontos = s.temDesc ? s.descs.reduce((t, d) => { const v = parseEntrada(d.valor); return v ? t.plus(calcularDesconto(comissao, d.modo, v)) : t; }, ZERO) : ZERO;
    return { comissao, descontos, liquido: comissao.minus(descontos), excede: descontos.gt(comissao) };
  }, [s.bruto, s.pct, s.temDesc, s.descs]);

  const buscar = <T,>(rota: string) => async (busca: string) => (await api<Pagina<T>>(rota, { query: { ativo: true, busca, size: 20 } })).conteudo;
  const criar = <T,>(rota: string, extra: object = {}) => async (nome: string) => api<T>(rota, { method: 'POST', body: { nome, ...extra } });
  const criarCliente = async (nome: string) => {
    try { return await api<Cliente>('/clientes', { method: 'POST', body: { nome } }); }
    catch (e) { if (codigoDeErro(e) === 'CLIENTE_DUPLICADO') setErros((x) => ({ ...x, cliente: mensagemDeErro(e) })); throw e; }
  };

  function escolherServico(sv: Servico | null) {
    set({ servico: sv, ...(sv?.valorSugerido && !s.bruto ? { bruto: num2(String(Number(sv.valorSugerido).toFixed(2))) } : {}) });
  }
  const setDesc = (chave: number, p: Partial<Desc>) => set({ descs: s.descs.map((d) => (d.chave === chave ? { ...d, ...p } : d)) });

  async function salvar() {
    const e: Record<string, string> = {};
    const bruto = parseEntrada(s.bruto), pct = parseEntrada(s.pct);
    if (!s.cliente) e.cliente = 'Escolha o cliente.';
    if (!s.servico) e.servico = 'Escolha o serviço.';
    if (!bruto || bruto.lte(0)) e.bruto = 'Informe um valor maior que zero.';
    if (!pct || pct.gt(100)) e.pct = 'Use de 0 a 100.';
    if (!s.data || s.data > hoje) e.data = 'A data não pode ser futura.';
    if (s.temDesc) s.descs.forEach((d) => { const v = parseEntrada(d.valor); if (!d.tipo) e[`t${d.chave}`] = 'Escolha o tipo.'; if (!v || v.lte(0)) e[`v${d.chave}`] = 'Informe o valor.'; });
    if (prev.excede) e.desconto = 'Os descontos não podem passar do valor da comissão.';
    setErros(e); setErroGeral(null);
    if (Object.keys(e).length) { document.querySelector<HTMLElement>('[aria-invalid="true"]')?.focus(); return; }

    const corpo: LancamentoRequest = {
      servicoId: s.servico!.id, clienteId: s.cliente!.id, data: s.data, valorBruto: Number(bruto!.toFixed(2)), percentual: Number(pct!.toString()),
      observacao: s.obs.trim() || undefined,
      descontos: s.temDesc ? s.descs.map((d) => ({ tipoDescontoId: d.tipo!.id, modo: d.modo, valor: Number(parseEntrada(d.valor)!.toString()), descricao: d.descricao.trim() || undefined })) : [],
      ...(editando ? { versao: inicial!.versao } : {}),
    };
    setEnv(true);
    try {
      const r = editando ? await api<Lancamento>(`/lancamentos/${inicial!.id}`, { method: 'PUT', body: corpo }) : await api<Lancamento>('/lancamentos', { method: 'POST', body: corpo });
      await Promise.all(['dashboard', 'lancamentos', 'ciclos'].map((k) => qc.invalidateQueries({ queryKey: [k] })));
      if (editando) { toast('Lançamento atualizado.'); router.back(); return; }
      sessionStorage.removeItem(RASCUNHO);
      toast(`Lançamento salvo: comissão ${fmtBRL(r.comissao)}`, 'ok', <Link href="/historico">Ver histórico</Link>);
      setS(vazio(s.data)); setMostrarObs(false); setErros({});
      refCliente.current?.focus({ preventScroll: false }); window.scrollTo({ top: 0, behavior: 'smooth' });
    } catch (err) {
      // Falha mantém tudo o que foi digitado.
      if (err instanceof ApiError && err.fields.length) setErros(Object.fromEntries(err.fields.map((f) => [f.campo === 'data' ? 'data' : f.campo, f.mensagem])));
      setErroGeral({ texto: mensagemDeErro(err), cicloId: err instanceof ApiError && err.code === 'CICLO_FECHADO' ? String(err.extra.cicloId ?? '') : undefined });
    } finally { setEnv(false); }
  }

  return (
    <div>
      <Cabecalho titulo={editando ? 'Editar lançamento' : 'Novo lançamento'} voltar={() => router.back()} />
      <form onSubmit={(e) => { e.preventDefault(); salvar(); }} noValidate className="space-y-4 md:grid md:grid-cols-2 md:gap-x-4 md:space-y-0 md:gap-y-4">
        {erroGeral && <div className="md:col-span-2"><Aviso tom="erro">{erroGeral.texto}{erroGeral.cicloId !== undefined && <> <Link href="/ciclos" className="font-bold underline">Ir para os ciclos</Link></>}</Aviso></div>}
        <Campo rotulo="Cliente" erro={erros.cliente}>{(p) => (
          <Combobox {...p} inputRef={refCliente} valor={s.cliente} onSelecionar={(c) => set({ cliente: c })} buscar={buscar<Cliente>('/clientes')} onCriar={criarCliente} placeholder="Buscar ou criar cliente" invalido={p['aria-invalid']} descricaoId={p['aria-describedby']} />)}</Campo>
        <Campo rotulo="Serviço" erro={erros.servico}>{(p) => (
          <Combobox {...p} valor={s.servico} onSelecionar={escolherServico} buscar={buscar<Servico>('/servicos')} onCriar={criar<Servico>('/servicos', { valorSugerido: null })} placeholder="Buscar ou criar serviço" invalido={p['aria-invalid']} descricaoId={p['aria-describedby']} />)}</Campo>
        <div className="grid grid-cols-[1.35fr_1fr] gap-3 md:col-span-2">
          <Campo rotulo="Valor bruto" erro={erros.bruto}>{(p) => <Input {...p} prefixo="R$" inputMode="decimal" placeholder="0,00" value={s.bruto} onChange={(e) => set({ bruto: e.target.value.replace(/[^\d.,]/g, '') })} />}</Campo>
          <Campo rotulo="Percentual" erro={erros.pct}>{(p) => <Input {...p} sufixo="%" inputMode="decimal" placeholder="0" value={s.pct} onChange={(e) => set({ pct: e.target.value.replace(/[^\d.,]/g, '') })} />}</Campo>
        </div>
        <Campo rotulo="Data" erro={erros.data} className="md:col-span-2">{(p) => (
          <div className="flex gap-2">
            <Input {...p} type="date" max={hoje} value={s.data} onChange={(e) => set({ data: e.target.value })} className="min-w-0 flex-1" />
            {([['Hoje', hoje], ['Ontem', ontemISO()]] as const).map(([t, d]) => (
              <button key={t} type="button" onClick={() => set({ data: d })} aria-pressed={s.data === d}
                className={cn('rounded-field border px-4 text-sm font-bold transition', s.data === d ? 'border-primary bg-primary-light text-primary-deep' : 'border-[#CBD5D2] bg-white text-muted hover:border-primary/50')}>{t}</button>))}
          </div>)}</Campo>

        <section className="card p-5 md:col-span-2" aria-label="Descontos">
          <label className="flex cursor-pointer items-center gap-3 text-base font-bold">
            <span className="relative grid h-7 w-7 place-items-center">
              <input type="checkbox" className="peer absolute inset-0 h-full w-full cursor-pointer opacity-0" checked={s.temDesc}
                onChange={(e) => set({ temDesc: e.target.checked, descs: e.target.checked && !s.descs.length ? [novaLinha()] : s.descs })} />
              <span className="h-7 w-7 rounded-lg border-2 border-[#CBD5D2] bg-white transition peer-checked:border-primary peer-checked:bg-primary peer-focus-visible:ring-4 peer-focus-visible:ring-primary/25" />
              <Check className="pointer-events-none absolute h-4 w-4 text-white opacity-0 peer-checked:opacity-100" strokeWidth={3.5} />
            </span>Houve desconto neste lançamento?</label>
          {s.temDesc && (
            <div className="mt-4 space-y-4">
              {s.descs.map((d, i) => (
                <div key={d.chave} className={cn('animate-rise space-y-2', i > 0 && 'border-t border-line pt-4')}>
                  <div className="flex items-end gap-2">
                    <Campo rotulo="Tipo" erro={erros[`t${d.chave}`]} className="min-w-0 flex-1">{(p) => (
                      <Combobox {...p} valor={d.tipo} onSelecionar={(t) => setDesc(d.chave, { tipo: t })} buscar={buscar<TipoDesconto>('/tipos-desconto')} onCriar={criar<TipoDesconto>('/tipos-desconto')} placeholder="Tipo" invalido={p['aria-invalid']} descricaoId={p['aria-describedby']} />)}</Campo>
                    {s.descs.length > 1 && <button type="button" aria-label={`Remover desconto ${i + 1}`} onClick={() => set({ descs: s.descs.filter((x) => x.chave !== d.chave) })} className="mb-1 grid h-12 w-12 place-items-center rounded-full text-danger hover:bg-danger-bg"><Trash2 className="h-5 w-5" /></button>}
                  </div>
                  <div className="flex items-end gap-2">
                    <Segmentado rotulo="Modo do desconto" valor={d.modo} onChange={(m) => setDesc(d.chave, { modo: m })} opcoes={[{ v: 'VALOR', t: 'R$' }, { v: 'PERCENTUAL', t: '%' }]} className="w-40 shrink-0" />
                    <Campo rotulo="Valor" erro={erros[`v${d.chave}`]} className="min-w-0 flex-1">{(p) => <Input {...p} className="h-14" inputMode="decimal" placeholder="0" value={d.valor} onChange={(e) => setDesc(d.chave, { valor: e.target.value.replace(/[^\d.,]/g, '') })} />}</Campo>
                  </div>
                </div>
              ))}
              {erros.desconto && <p role="alert" className="text-[13px] font-semibold text-danger">{erros.desconto}</p>}
              <Button type="button" variante="fantasma" className="h-11 px-3" onClick={() => set({ descs: [...s.descs, novaLinha()] })}><Plus className="h-4 w-4" />Adicionar desconto</Button>
            </div>
          )}
        </section>

        <div className="md:col-span-2">
          {mostrarObs ? <Campo rotulo="Observação">{(p) => <Input {...p} maxLength={500} value={s.obs} onChange={(e) => set({ obs: e.target.value })} placeholder="Opcional" />}</Campo>
            : <button type="button" onClick={() => setMostrarObs(true)} className="font-bold text-primary">+ Adicionar observação</button>}
        </div>
      </form>

      {/* Barra fixa: prévia do cálculo + ação principal */}
      <div className="fixed inset-x-0 bottom-0 z-40 border-t border-line bg-white/90 pb-[max(1rem,env(safe-area-inset-bottom))] backdrop-blur-xl md:left-60">
        <div className="mx-auto max-w-2xl px-5 pt-3 lg:max-w-4xl md:px-10">
          <dl className="mb-3 grid grid-cols-3 items-end gap-2" aria-live="polite">
            <div><dt className="text-[13px] text-muted">Comissão</dt><dd className="num text-[17px] font-bold">{fmtBRL(prev.comissao)}</dd></div>
            <div><dt className="text-[13px] text-muted">Descontos</dt><dd className="num text-[17px] font-bold">{prev.descontos.gt(0) ? fmtDesconto(prev.descontos) : fmtBRL(0)}</dd></div>
            <div className="text-right"><dt className="text-[13px] text-muted">Líquido</dt><dd className={cn('num text-[26px] font-extrabold leading-none', prev.excede ? 'text-danger' : 'text-primary')}>{fmtBRL(prev.liquido)}</dd></div>
          </dl>
          <Button bloco carregando={env} onClick={salvar}>{editando ? 'Salvar alterações' : 'Salvar lançamento'}</Button>
        </div>
      </div>
    </div>
  );
}
