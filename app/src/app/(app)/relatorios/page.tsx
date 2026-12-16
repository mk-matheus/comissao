'use client';
import { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { Download, FileText } from 'lucide-react';
import { api, baixar } from '@/lib/api';
import { mensagemDeErro } from '@/lib/erros';
import { fmtBRL, fmtNum, fmtPct } from '@/lib/dinheiro';
import { fmtDMY } from '@/lib/datas';
import type { Coluna, Relatorio } from '@/lib/types';
import { Aviso, Button, Cabecalho, Card, Skeleton, useToast, cn } from '@/components/ui';

const PRONTOS: { codigo: string; t: string }[] = [
  { codigo: 'servicos-comissao', t: 'Serviços por comissão' }, { codigo: 'servicos-quantidade', t: 'Serviços por quantidade' },
  { codigo: 'clientes-top-comissao', t: 'Clientes que mais geraram' }, { codigo: 'clientes-mais-atendidos', t: 'Clientes mais atendidos' },
  { codigo: 'clientes-sem-retorno', t: 'Clientes sem retorno' }, { codigo: 'clientes-novos', t: 'Clientes novos' },
  { codigo: 'evolucao', t: 'Evolução' }, { codigo: 'descontos-por-tipo', t: 'Descontos por tipo' }, { codigo: 'ciclos-fechados', t: 'Ciclos fechados' },
];
const celula = (v: string | number | null | undefined, c: Coluna) => {
  if (v === null || v === undefined || v === '') return '—';
  switch (c.tipo) { case 'MOEDA': return fmtBRL(String(v)); case 'INTEIRO': return fmtNum(v); case 'PERCENTUAL': return fmtPct(v); case 'DATA': return /^\d{4}-\d{2}-\d{2}$/.test(String(v)) ? fmtDMY(String(v)) : String(v); default: return String(v); }
};

export default function Relatorios() {
  const [codigo, setCodigo] = useState(PRONTOS[0]!.codigo); const [baixando, setBaixando] = useState<string | null>(null); const toast = useToast();
  const { data, error, isFetching } = useQuery({ queryKey: ['relatorio', codigo], queryFn: () => api<Relatorio>(`/relatorios/predefinidos/${codigo}`) });
  async function exportar(formato: 'csv' | 'pdf') {
    setBaixando(formato);
    try { await baixar(`/relatorios/predefinidos/${codigo}/exportar`, { formato }); } catch (e) { toast(mensagemDeErro(e), 'erro'); } finally { setBaixando(null); }
  }
  return (
    <div>
      <Cabecalho titulo="Relatórios" />
      <div className="-mx-5 mb-4 flex gap-2 overflow-x-auto px-5 pb-2 md:mx-0 md:flex-wrap md:px-0" role="tablist" aria-label="Relatórios prontos">
        {PRONTOS.map((r) => <button key={r.codigo} role="tab" aria-selected={codigo === r.codigo} onClick={() => setCodigo(r.codigo)}
          className={cn('shrink-0 rounded-full border px-4 py-2.5 text-sm font-bold transition', codigo === r.codigo ? 'border-primary bg-primary text-white shadow-fab' : 'border-line bg-white text-muted hover:border-primary/40')}>{r.t}</button>)}
      </div>
      {error && <Aviso tom="erro">{mensagemDeErro(error)}</Aviso>}
      {isFetching && !data && <Skeleton className="h-64" />}
      {data && (
        <Card className="animate-rise !p-0 overflow-hidden">
          <div className="flex flex-wrap items-center justify-between gap-3 p-5"><h2 className="text-lg font-bold">{data.titulo}</h2>
            <div className="flex gap-2"><Button variante="contorno" className="h-10 px-4 text-sm" carregando={baixando === 'pdf'} onClick={() => exportar('pdf')}><FileText className="h-4 w-4" />PDF</Button>
              <Button variante="contorno" className="h-10 px-4 text-sm" carregando={baixando === 'csv'} onClick={() => exportar('csv')}><Download className="h-4 w-4" />CSV</Button></div></div>
          {data.truncado && <div className="px-5 pb-3"><Aviso>Mostrando apenas parte das linhas. Refine os filtros.</Aviso></div>}
          <div className="overflow-x-auto"><table className="w-full text-left text-[15px]">
            <thead className="bg-canvas text-[13px] text-muted"><tr>{data.colunas.map((c) => <th key={c.codigo} scope="col" className={cn('px-5 py-3 font-semibold', c.tipo !== 'TEXTO' && 'text-right')}>{c.rotulo}</th>)}</tr></thead>
            <tbody>{data.linhas.map((l, i) => <tr key={i} className="border-t border-line">{data.colunas.map((c) => <td key={c.codigo} className={cn('px-5 py-3.5', c.tipo === 'TEXTO' ? 'font-semibold' : 'num text-right')}>{celula(l[c.codigo], c)}</td>)}</tr>)}
              {!data.linhas.length && <tr><td colSpan={data.colunas.length} className="px-5 py-10 text-center text-muted">Sem dados para este relatório.</td></tr>}</tbody>
            {data.totais && <tfoot><tr className="border-t-2 border-line bg-primary-light/50 font-bold">{data.colunas.map((c) => <td key={c.codigo} className={cn('px-5 py-3.5', c.tipo !== 'TEXTO' && 'num text-right')}>{celula(data.totais![c.codigo], c)}</td>)}</tr></tfoot>}
          </table></div>
        </Card>)}
      <p className="mt-4 text-sm text-muted">Descontos de ciclo só entram nos agrupamentos por ciclo e por tipo de desconto; nos demais, o líquido considera apenas os descontos dos lançamentos.</p>
    </div>
  );
}
