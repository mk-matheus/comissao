'use client';
import { Suspense, useState } from 'react';
import Link from 'next/link';
import { useSearchParams } from 'next/navigation';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Pencil, Trash2 } from 'lucide-react';
import { api } from '@/lib/api';
import { codigoDeErro, mensagemDeErro } from '@/lib/erros';
import { fmtBRL, fmtDesconto } from '@/lib/dinheiro';
import { fmtDMY, periodo } from '@/lib/datas';
import type { CicloResumo, Lancamento, PaginaLancamentos } from '@/lib/types';
import { Aviso, Button, Cabecalho, Card, Dialogo, Segmentado, Skeleton, Vazio, useToast } from '@/components/ui';

function Lista() {
  const params = useSearchParams(); const qc = useQueryClient(); const toast = useToast();
  const [escopo, setEscopo] = useState<'ciclo' | 'tudo'>(params.get('ciclo') ? 'ciclo' : 'ciclo');
  const [pagina, setPagina] = useState(0);
  const [excluir, setExcluir] = useState<Lancamento | null>(null);
  const cicloParam = params.get('ciclo');
  const atual = useQuery({ queryKey: ['ciclos', 'atual'], queryFn: () => api<CicloResumo>('/ciclos/atual'), enabled: !cicloParam });
  const cicloId = cicloParam ?? atual.data?.id;
  const pronto = escopo === 'tudo' || !!cicloId;
  const { data, error, isLoading } = useQuery({
    queryKey: ['lancamentos', escopo, cicloId, pagina], enabled: pronto,
    queryFn: () => api<PaginaLancamentos>('/lancamentos', { query: { cicloId: escopo === 'ciclo' ? cicloId : undefined, page: pagina, size: 20 } }),
  });
  const del = useMutation({
    mutationFn: (id: string) => api(`/lancamentos/${id}`, { method: 'DELETE' }),
    onSuccess: async () => { toast('Lançamento excluído.'); setExcluir(null); await Promise.all(['lancamentos', 'dashboard', 'ciclos'].map((k) => qc.invalidateQueries({ queryKey: [k] }))); },
    onError: (e) => { toast(codigoDeErro(e) === 'CICLO_FECHADO' ? 'Este ciclo está fechado. Reabra em Ciclos para excluir.' : mensagemDeErro(e), 'erro'); setExcluir(null); },
  });
  return (
    <div>
      <Cabecalho titulo="Histórico" />
      <Segmentado rotulo="Período" valor={escopo} onChange={(v) => { setEscopo(v); setPagina(0); }} className="mb-4" opcoes={[{ v: 'ciclo', t: cicloParam ? 'Ciclo escolhido' : 'Ciclo atual' }, { v: 'tudo', t: 'Tudo' }]} />
      {data && escopo === 'ciclo' && data.conteudo[0] && <p className="mb-3 text-sm font-medium text-muted">Ciclo {periodo(data.conteudo[0].ciclo.inicio, data.conteudo[0].ciclo.fim)}</p>}
      {data && <div className="mb-4 grid grid-cols-3 gap-2 rounded-card bg-primary-light/70 p-4 text-sm">
        <div><p className="text-muted">Lançamentos</p><p className="num text-lg font-bold">{data.resumo.quantidade}</p></div>
        <div><p className="text-muted">Comissão</p><p className="num text-lg font-bold">{fmtBRL(data.resumo.comissao)}</p></div>
        <div><p className="text-muted">Líquido</p><p className="num text-lg font-bold text-primary-deep">{fmtBRL(data.resumo.liquido)}</p></div></div>}
      {error && <Aviso tom="erro">{mensagemDeErro(error)}</Aviso>}
      {isLoading && <div className="space-y-3">{[0, 1, 2].map((i) => <Skeleton key={i} className="h-24" />)}</div>}
      {data && !data.conteudo.length && <Vazio titulo="Nada por aqui" texto="Nenhum lançamento neste período." acao={<Link href="/lancamentos/novo"><Button>Novo lançamento</Button></Link>} />}
      <ul className="space-y-3">
        {data?.conteudo.map((l) => (
          <li key={l.id}><Card className="animate-rise !p-4">
            <div className="flex items-start justify-between gap-3">
              <div className="min-w-0"><p className="truncate text-[17px] font-bold">{l.cliente.nome}</p><p className="truncate text-muted">{l.servico.nome} · {fmtDMY(l.data)}</p></div>
              <div className="text-right"><p className="num text-lg font-extrabold text-primary">{fmtBRL(l.liquido)}</p>
                {Number(l.totalDescontos) > 0 && <p className="num text-xs text-muted">{fmtDesconto(l.totalDescontos)}</p>}</div></div>
            <div className="mt-2 flex items-center justify-between border-t border-line pt-2 text-sm text-muted">
              <span className="num">{fmtBRL(l.valorBruto)} × {Number(l.percentual)}% = {fmtBRL(l.comissao)}</span>
              <span className="flex"><Link aria-label={`Editar lançamento de ${l.cliente.nome}`} href={`/lancamentos/${l.id}/editar`} className="grid h-10 w-10 place-items-center rounded-full hover:bg-black/5"><Pencil className="h-[18px] w-[18px]" /></Link>
                <button aria-label={`Excluir lançamento de ${l.cliente.nome}`} onClick={() => setExcluir(l)} className="grid h-10 w-10 place-items-center rounded-full text-danger hover:bg-danger-bg"><Trash2 className="h-[18px] w-[18px]" /></button></span></div>
          </Card></li>))}
      </ul>
      {data && data.totalPaginas > 1 && <div className="mt-5 flex items-center justify-between"><Button variante="contorno" className="h-11" disabled={pagina === 0} onClick={() => setPagina(pagina - 1)}>Anterior</Button>
        <span className="text-sm text-muted">{pagina + 1} de {data.totalPaginas}</span><Button variante="contorno" className="h-11" disabled={pagina + 1 >= data.totalPaginas} onClick={() => setPagina(pagina + 1)}>Próxima</Button></div>}
      <Dialogo aberto={!!excluir} titulo="Excluir lançamento?" onFechar={() => setExcluir(null)}>
        <p className="mb-5 text-muted">{excluir?.cliente.nome} · {excluir?.servico.nome}, {excluir && fmtBRL(excluir.comissao)} de comissão. Isso altera os totais do ciclo.</p>
        <div className="flex gap-3"><Button variante="contorno" className="flex-1" onClick={() => setExcluir(null)}>Cancelar</Button><Button variante="perigo" className="flex-1" carregando={del.isPending} onClick={() => excluir && del.mutate(excluir.id)}>Excluir</Button></div>
      </Dialogo>
    </div>
  );
}
export default function Historico() { return <Suspense><Lista /></Suspense>; }
