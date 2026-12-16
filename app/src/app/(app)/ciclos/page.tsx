'use client';
import { useState } from 'react';
import Link from 'next/link';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { api } from '@/lib/api';
import { mensagemDeErro } from '@/lib/erros';
import { fmtBRL, fmtDesconto } from '@/lib/dinheiro';
import { periodo } from '@/lib/datas';
import type { CicloResumo, Pagina } from '@/lib/types';
import { Aviso, Badge, Button, Cabecalho, Card, Dialogo, Segmentado, Skeleton, Vazio, useToast } from '@/components/ui';

export default function Ciclos() {
  const [status, setStatus] = useState<'TODOS' | 'ABERTO' | 'FECHADO'>('TODOS');
  const [reabrir, setReabrir] = useState<CicloResumo | null>(null);
  const qc = useQueryClient(); const toast = useToast();
  const { data, error, isLoading } = useQuery({ queryKey: ['ciclos', status], queryFn: () => api<Pagina<CicloResumo>>('/ciclos', { query: { status: status === 'TODOS' ? undefined : status, size: 30 } }) });
  const reabrirMut = useMutation({
    mutationFn: (id: string) => api(`/ciclos/${id}/reabrir`, { method: 'POST' }),
    onSuccess: async () => { toast('Ciclo reaberto. Os lançamentos voltaram a ser editáveis.'); setReabrir(null); await Promise.all(['ciclos', 'dashboard'].map((k) => qc.invalidateQueries({ queryKey: [k] }))); },
    onError: (e) => { toast(mensagemDeErro(e), 'erro'); setReabrir(null); qc.invalidateQueries({ queryKey: ['ciclos'] }); },
  });
  return (
    <div>
      <Cabecalho titulo="Ciclos" />
      <Segmentado rotulo="Filtrar por status" valor={status} onChange={setStatus} className="mb-4" opcoes={[{ v: 'TODOS', t: 'Todos' }, { v: 'ABERTO', t: 'Abertos' }, { v: 'FECHADO', t: 'Fechados' }]} />
      {error && <Aviso tom="erro">{mensagemDeErro(error)}</Aviso>}
      {isLoading && <div className="space-y-3"><Skeleton className="h-36" /><Skeleton className="h-36" /></div>}
      {data && !data.conteudo.length && <Vazio titulo="Nenhum ciclo" texto="Os ciclos aparecem aqui conforme você lança atendimentos." />}
      <ul className="grid gap-3 md:grid-cols-2">
        {data?.conteudo.map((c, i) => (
          <li key={c.id}><Card className="animate-rise" style={{ animationDelay: `${i * 40}ms` }}>
            <div className="flex items-center justify-between"><h2 className="num text-lg font-bold">{periodo(c.inicio, c.fim)}</h2><Badge tom={c.status === 'ABERTO' ? 'verde' : 'cinza'}>{c.status === 'ABERTO' ? 'Aberto' : 'Fechado'}</Badge></div>
            <dl className="mt-3 grid grid-cols-3 gap-2 text-sm">
              <div><dt className="text-muted">Comissão</dt><dd className="num font-bold">{fmtBRL(c.totalComissao)}</dd></div>
              <div><dt className="text-muted">Descontos</dt><dd className="num font-bold">{fmtDesconto((Number(c.totalDescontosLancamentos) + Number(c.totalDescontosCiclo)).toFixed(2))}</dd></div>
              <div><dt className="text-muted">Líquido</dt><dd className="num font-bold text-primary">{fmtBRL(c.totalLiquido)}</dd></div></dl>
            <div className="mt-4 flex gap-2">
              {c.status === 'ABERTO' ? <Link href={`/ciclos/${c.id}/fechar`} className="flex-1"><Button bloco className="h-12">Fechar ciclo</Button></Link>
                : <Button bloco variante="contorno" className="h-12 flex-1" onClick={() => setReabrir(c)}>Reabrir</Button>}
              <Link href={`/historico?ciclo=${c.id}`}><Button variante="fantasma" className="h-12">Lançamentos</Button></Link>
            </div>
          </Card></li>))}
      </ul>
      <Dialogo aberto={!!reabrir} titulo="Reabrir ciclo?" onFechar={() => setReabrir(null)}>
        <p className="mb-5 text-muted">Os lançamentos de {reabrir && periodo(reabrir.inicio, reabrir.fim)} voltam a ser editáveis. Os totais serão recalculados quando você fechar de novo.</p>
        <div className="flex gap-3"><Button variante="contorno" className="flex-1" onClick={() => setReabrir(null)}>Cancelar</Button><Button className="flex-1" carregando={reabrirMut.isPending} onClick={() => reabrir && reabrirMut.mutate(reabrir.id)}>Reabrir</Button></div>
      </Dialogo>
    </div>
  );
}
