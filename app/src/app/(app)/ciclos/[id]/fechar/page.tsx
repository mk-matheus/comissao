'use client';
import { useMemo, useState } from 'react';
import Link from 'next/link';
import { useParams, useRouter } from 'next/navigation';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { CheckCircle2, Plus, Trash2 } from 'lucide-react';
import { api } from '@/lib/api';
import { ApiError, mensagemDeErro } from '@/lib/erros';
import { calcularDesconto, dec, fmtBRL, fmtDesconto, parseEntrada, ZERO } from '@/lib/dinheiro';
import { cicloEmAndamento, fmtDM, periodo } from '@/lib/datas';
import type { CicloResumo, ModoDesconto, Pagina, TipoDesconto } from '@/lib/types';
import { Aviso, Button, Cabecalho, Campo, Card, Input, Segmentado, Skeleton, cn } from '@/components/ui';
import { Combobox } from '@/components/ui/combobox';

interface Linha { chave: number; tipo: TipoDesconto | null; modo: ModoDesconto; valor: string; descricao: string }
let seq = 1;
const nova = (): Linha => ({ chave: seq++, tipo: null, modo: 'PERCENTUAL', valor: '', descricao: '' });
const TITULOS = ['Resumo do período', 'Descontos do ciclo', 'Confirmação'];

function Linhas({ itens }: { itens: [string, React.ReactNode, boolean?][] }) {
  return <dl className="space-y-2.5">{itens.map(([r, v, forte], i) => (
    <div key={i} className={cn('flex items-baseline justify-between gap-4', forte && 'mt-3 border-t border-line pt-3')}>
      <dt className={forte ? 'font-semibold text-muted' : 'text-muted'}>{r}</dt><dd className={cn('num whitespace-nowrap font-bold', forte && 'text-lg')}>{v}</dd></div>))}</dl>;
}

export default function FecharCiclo() {
  const { id } = useParams<{ id: string }>(); const router = useRouter(); const qc = useQueryClient();
  const { data: ciclo, error } = useQuery({ queryKey: ['ciclo', id], queryFn: () => api<CicloResumo>(`/ciclos/${id}`), staleTime: 0 });
  const [etapa, setEtapa] = useState(1);
  const [linhas, setLinhas] = useState<Linha[] | null>(null);
  const [env, setEnv] = useState(false); const [erro, setErro] = useState<string | null>(null);
  const [fechado, setFechado] = useState<CicloResumo | null>(null);

  // Descontos de uma reabertura vêm pré-preenchidos.
  const ls = linhas ?? (ciclo ? (ciclo.descontos.length ? ciclo.descontos.map((d) => ({ chave: seq++, tipo: { id: d.tipoDescontoId, nome: d.tipoDescontoNome } as TipoDesconto, modo: d.modo, valor: d.valorInformado.replace('.', ','), descricao: d.descricao ?? '' })) : [nova()]) : []);
  const parcial = ciclo ? dec(ciclo.totalComissao).minus(ciclo.totalDescontosLancamentos) : ZERO;

  const calc = useMemo(() => {
    const itens = ls.map((l) => { const v = parseEntrada(l.valor); return { l, v, calculado: v ? calcularDesconto(parcial, l.modo, v) : ZERO }; });
    const total = itens.reduce((t, i) => t.plus(i.calculado), ZERO);
    return { itens, total, final: parcial.minus(total), excede: total.gt(parcial), incompleto: itens.some((i) => i.v && !i.l.tipo) };
  }, [ls, parcial]);

  if (error) return <Aviso tom="erro">{mensagemDeErro(error)}</Aviso>;
  if (!ciclo) return <div className="space-y-4"><Skeleton className="h-10 w-48" /><Skeleton className="h-40" /><Skeleton className="h-56" /></div>;
  if (ciclo.status === 'FECHADO' && !fechado) return <div className="space-y-4"><Cabecalho titulo="Fechar ciclo" voltar={() => router.back()} /><Aviso>Este ciclo já está fechado. Para alterá-lo, reabra pela lista de ciclos.</Aviso></div>;

  const set = (chave: number, p: Partial<Linha>) => setLinhas(ls.map((l) => (l.chave === chave ? { ...l, ...p } : l)));
  const validas = calc.itens.filter((i) => i.v && i.v.gt(0));
  const buscarTipos = async (busca: string) => (await api<Pagina<TipoDesconto>>('/tipos-desconto', { query: { ativo: true, busca, size: 20 } })).conteudo;

  async function fechar() {
    setEnv(true); setErro(null);
    try {
      const r = await api<CicloResumo>(`/ciclos/${id}/fechar`, { method: 'POST', body: { descontos: validas.map((i) => ({ tipoDescontoId: i.l.tipo!.id, modo: i.l.modo, valor: Number(i.v!.toString()), descricao: i.l.descricao.trim() || undefined })) } });
      await Promise.all(['dashboard', 'ciclos', 'ciclo', 'lancamentos'].map((k) => qc.invalidateQueries({ queryKey: [k] })));
      setFechado(r);
    } catch (e) {
      setErro(mensagemDeErro(e));
      if (e instanceof ApiError && (e.code === 'CICLO_JA_FECHADO')) qc.invalidateQueries({ queryKey: ['ciclo', id] });
    } finally { setEnv(false); }
  }

  if (fechado) return (
    <div className="flex min-h-[70dvh] animate-rise flex-col items-center justify-center text-center">
      <span className="grid h-20 w-20 place-items-center rounded-full bg-primary-light text-primary"><CheckCircle2 className="h-11 w-11" strokeWidth={2} /></span>
      <h1 className="mt-5 text-2xl font-extrabold">Ciclo fechado</h1><p className="text-muted">{periodo(fechado.inicio, fechado.fim)}</p>
      <div className="mt-6 w-full max-w-sm rounded-card bg-gradient-to-br from-primary to-primary-deep p-6 text-white shadow-hero">
        <p className="text-white/80">Líquido a receber</p><p className="num text-5xl font-extrabold">{fmtBRL(fechado.totalLiquido)}</p></div>
      <div className="mt-6 flex w-full max-w-sm flex-col gap-3">
        <Link href="/relatorios"><Button bloco>Ver relatórios</Button></Link>
        <Link href="/dashboard"><Button bloco variante="contorno">Voltar ao início</Button></Link></div>
    </div>
  );

  const andamento = cicloEmAndamento(ciclo.fim);
  const bloqueado = calc.excede || calc.incompleto;
  return (
    <div>
      <Cabecalho titulo="Fechar ciclo" voltar={() => (etapa > 1 ? setEtapa(etapa - 1) : router.back())} />
      <div className="mb-1 flex gap-2" role="progressbar" aria-valuemin={1} aria-valuemax={3} aria-valuenow={etapa} aria-label="Etapas do fechamento">
        {[1, 2, 3].map((n) => <span key={n} className={cn('h-1.5 flex-1 rounded-full transition-colors duration-500', n <= etapa ? 'bg-primary' : 'bg-[#CBD5D2]')} />)}</div>
      <p className="mb-4 text-sm font-medium text-muted">Etapa {etapa} de 3 · {TITULOS[etapa - 1]}</p>

      <div className="space-y-4">
        {erro && <Aviso tom="erro">{erro}</Aviso>}
        {etapa === 1 && <Card className="animate-rise"><h2 className="mb-4 font-bold">Ciclo {periodo(ciclo.inicio, ciclo.fim)}</h2>
          <Linhas itens={[['Valor bruto', fmtBRL(ciclo.totalBruto)], ['Comissão', fmtBRL(ciclo.totalComissao)], ['Descontos dos lançamentos', fmtDesconto(ciclo.totalDescontosLancamentos)], ['Líquido parcial', fmtBRL(parcial), true]]} /></Card>}

        {etapa === 2 && <>
          <Card className="animate-rise"><h2 className="mb-3 font-bold">Ciclo {periodo(ciclo.inicio, ciclo.fim)}</h2>
            <Linhas itens={[['Comissão', fmtBRL(ciclo.totalComissao)], ['Descontos dos lançamentos', fmtDesconto(ciclo.totalDescontosLancamentos)], ['Líquido parcial', fmtBRL(parcial), true]]} /></Card>
          <Card className="animate-rise space-y-4">
            <h2 className="font-bold">Desconto do ciclo</h2>
            {calc.itens.map(({ l, v, calculado }, i) => (
              <div key={l.chave} className={cn('space-y-3', i > 0 && 'border-t border-line pt-4')}>
                <div className="flex items-end gap-2">
                  <Campo rotulo="Tipo" className="min-w-0 flex-1">{(p) => <Combobox {...p} valor={l.tipo} onSelecionar={(t) => set(l.chave, { tipo: t })} buscar={buscarTipos}
                    onCriar={(nome) => api<TipoDesconto>('/tipos-desconto', { method: 'POST', body: { nome } })} placeholder="Tipo" invalido={!!v && !l.tipo} />}</Campo>
                  {ls.length > 1 && <button aria-label="Remover desconto" onClick={() => setLinhas(ls.filter((x) => x.chave !== l.chave))} className="mb-1 grid h-12 w-12 place-items-center rounded-full text-danger hover:bg-danger-bg"><Trash2 className="h-5 w-5" /></button>}
                </div>
                <div className="flex items-end gap-2">
                  <Segmentado rotulo="Modo" className="w-40 shrink-0" valor={l.modo} onChange={(m) => set(l.chave, { modo: m })} opcoes={[{ v: 'VALOR', t: 'R$' }, { v: 'PERCENTUAL', t: '%' }]} />
                  <Campo rotulo="Valor" className="min-w-0 flex-1">{(p) => <Input {...p} inputMode="decimal" placeholder="0" value={l.valor} onChange={(e) => set(l.chave, { valor: e.target.value.replace(/[^\d.,]/g, '') })} />}</Campo>
                </div>
                {v && <p className="num text-sm text-muted">{fmtDesconto(calculado)}{l.modo === 'PERCENTUAL' && ` (${l.valor}% do líquido parcial)`}</p>}
              </div>))}
            <Button variante="contorno" bloco onClick={() => setLinhas([...ls, nova()])}><Plus className="h-5 w-5" />Adicionar desconto</Button>
          </Card>
          {andamento && <Aviso>Este ciclo termina em {fmtDM(ciclo.fim)}. Fechar agora impede novos lançamentos nele, inclusive nos dias que restam.</Aviso>}
          {calc.excede && <Aviso tom="erro">Os descontos não podem passar do líquido parcial.</Aviso>}
          <div className="rounded-card border border-primary/30 bg-primary-light p-5"><p className="text-primary-deep">Líquido final a receber</p><p className="num text-[38px] font-extrabold leading-tight text-primary-deep">{fmtBRL(calc.final)}</p></div>
        </>}

        {etapa === 3 && <>
          <Card className="animate-rise"><h2 className="mb-4 font-bold">Confirmar fechamento</h2>
            <Linhas itens={[['Líquido parcial', fmtBRL(parcial)], ['Descontos do ciclo', fmtDesconto(calc.total)], ['Líquido final', fmtBRL(calc.final), true]]} /></Card>
          <Card className="animate-rise space-y-2 text-[15px] text-muted"><p className="font-bold text-ink">O que acontece ao fechar</p>
            <p>• Os lançamentos de {periodo(ciclo.inicio, ciclo.fim)} ficam travados.</p><p>• Você pode reabrir o ciclo depois; os totais serão recalculados no próximo fechamento.</p></Card>
          {andamento && <Aviso>Este ciclo termina em {fmtDM(ciclo.fim)}. Fechar agora impede novos lançamentos nele.</Aviso>}
        </>}
      </div>

      <div className="fixed inset-x-0 bottom-0 z-40 border-t border-line bg-white/90 pb-[max(1rem,env(safe-area-inset-bottom))] backdrop-blur-xl md:left-60">
        <div className="mx-auto flex max-w-2xl gap-3 px-5 pt-3 md:px-10 lg:max-w-4xl">
          <Button variante="contorno" className="flex-1" onClick={() => (etapa > 1 ? setEtapa(etapa - 1) : router.back())}>Voltar</Button>
          {etapa < 3 ? <Button className="flex-[1.3]" disabled={etapa === 2 && bloqueado} onClick={() => setEtapa(etapa + 1)}>Continuar</Button>
            : <Button className="flex-[1.3]" carregando={env} onClick={fechar}>Fechar ciclo</Button>}
        </div>
      </div>
    </div>
  );
}
