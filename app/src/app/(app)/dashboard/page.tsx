'use client';
import Link from 'next/link';
import { useQuery } from '@tanstack/react-query';
import { ArrowDownRight, ArrowRight, ArrowUpRight, Minus, Plus, Sparkles } from 'lucide-react';
import { api } from '@/lib/api';
import { fmtBRL, fmtDesconto, fmtNum, fmtVariacao } from '@/lib/dinheiro';
import { periodo } from '@/lib/datas';
import type { Dashboard } from '@/lib/types';
import { Aviso, Button, Card, Skeleton, Vazio, cn } from '@/components/ui';
import { GraficoCiclos } from '@/components/lancamentos/grafico-ciclos';
import { mensagemDeErro } from '@/lib/erros';

function Stat({ rotulo, children, escuro }: { rotulo: string; children: React.ReactNode; escuro?: boolean }) {
  return <div><p className={cn('text-sm', escuro ? 'text-white/70' : 'text-muted')}>{rotulo}</p><p className="num mt-0.5 text-[19px] font-bold leading-tight">{children}</p></div>;
}

export default function DashboardPage() {
  const { data, error, isLoading, refetch } = useQuery({ queryKey: ['dashboard'], queryFn: () => api<Dashboard>('/dashboard', { query: { ciclos: 6 } }) });

  if (isLoading) return <div className="space-y-4"><Skeleton className="h-9 w-28" /><Skeleton className="h-80" /><Skeleton className="h-60" /><Skeleton className="h-48" /></div>;
  if (error || !data) return <div className="space-y-4"><h1 className="text-[22px] font-bold">Início</h1><Aviso tom="erro">{mensagemDeErro(error)}</Aviso><Button variante="contorno" onClick={() => refetch()}>Tentar de novo</Button></div>;

  const a = data.cicloAtual, ac = data.acumulado;
  const v = fmtVariacao(data.variacao?.liquidoPercentual);
  const pontos = (() => {
    const l = data.evolucao.map((e) => ({ ...e, atual: a ? e.inicio === a.inicio : false }));
    if (a && !l.some((e) => e.atual)) l.push({ inicio: a.inicio, fim: a.fim, status: a.status, comissao: a.comissao, liquido: a.liquido, atual: true });
    return l.slice(-6);
  })();

  return (
    <div>
      <h1 className="mb-5 text-[22px] font-bold tracking-tight">Início</h1>
      {!a || a.quantidade === 0 && ac.totalLancamentos === 0 ? (
        <Vazio titulo="Nenhum lançamento ainda" texto="Registre seu primeiro atendimento e acompanhe quanto vai receber no ciclo."
          acao={<Link href="/lancamentos/novo"><Button><Plus className="h-5 w-5" />Novo lançamento</Button></Link>} />
      ) : (
        <div className="grid gap-4 lg:grid-cols-2">
          {a && (
            <section aria-labelledby="ciclo-atual" className="relative animate-rise overflow-hidden rounded-card bg-gradient-to-br from-primary via-primary to-primary-deep p-6 text-white shadow-hero lg:col-span-2">
              <div aria-hidden className="pointer-events-none absolute -right-16 -top-20 h-64 w-64 rounded-full bg-white/10 blur-2xl" />
              <div aria-hidden className="pointer-events-none absolute -bottom-24 left-10 h-56 w-56 rounded-full bg-[#34D3C2]/20 blur-3xl" />
              <div className="relative flex items-start justify-between">
                <div><h2 id="ciclo-atual" className="font-semibold">Ciclo atual</h2><p className="num text-sm text-white/75">{periodo(a.inicio, a.fim)}</p></div>
                <span className="inline-flex items-center gap-1.5 rounded-full bg-white/15 px-3 py-1 text-[13px] font-bold ring-1 ring-white/25 backdrop-blur">
                  <span className={cn('h-1.5 w-1.5 rounded-full', a.status === 'ABERTO' ? 'bg-[#6EE7B7]' : 'bg-white/60')} />{a.status === 'ABERTO' ? 'Aberto' : 'Fechado'}</span>
              </div>
              <p className="relative mt-5 text-white/80">Líquido a receber</p>
              <p className="num relative text-[44px] font-extrabold leading-none sm:text-5xl">{fmtBRL(a.liquido)}</p>
              {v && (
                <p className="relative mt-3 inline-flex items-center gap-1 rounded-full bg-white/15 py-1 pl-2 pr-3 text-sm font-bold ring-1 ring-white/20">
                  {v.sinal === 'up' ? <ArrowUpRight className="h-4 w-4" /> : v.sinal === 'down' ? <ArrowDownRight className="h-4 w-4" /> : <Minus className="h-4 w-4" />}
                  {v.texto} <span className="font-medium text-white/80">em relação ao ciclo anterior</span></p>
              )}
              <div className="relative mt-6 grid grid-cols-2 gap-x-4 gap-y-4 border-t border-white/20 pt-5 sm:grid-cols-4">
                <Stat escuro rotulo="Comissão">{fmtBRL(a.comissao)}</Stat>
                <Stat escuro rotulo="Descontos">{fmtDesconto(a.descontos)}</Stat>
                <Stat escuro rotulo="Lançamentos">{fmtNum(a.quantidade)}</Stat>
                <Stat escuro rotulo="Ticket médio">{a.ticketMedio ? fmtBRL(a.ticketMedio) : '—'}</Stat>
              </div>
              {a.servicoMaisRentavel && <div className="relative mt-5"><p className="text-sm text-white/75">Serviço mais rentável</p><p className="text-lg font-bold">{a.servicoMaisRentavel.nome}</p></div>}
              {a.status === 'ABERTO' && <Link href={`/ciclos/${a.id}/fechar`} className="relative mt-5 inline-flex items-center gap-1.5 text-sm font-bold text-white underline-offset-4 hover:underline">Fechar ciclo <ArrowRight className="h-4 w-4" /></Link>}
            </section>
          )}
          <Card className="animate-rise [animation-delay:80ms]" aria-labelledby="evolucao">
            <h2 id="evolucao" className="mb-1 font-bold text-muted">Comissão por ciclo</h2>
            <GraficoCiclos pontos={pontos} />
          </Card>
          <Card className="animate-rise [animation-delay:140ms]" aria-labelledby="geral">
            <h2 id="geral" className="mb-4 flex items-center gap-2 font-bold text-muted"><Sparkles className="h-4 w-4 text-primary" />Visão geral</h2>
            <div className="grid grid-cols-2 gap-x-4 gap-y-5">
              <Stat rotulo="Total de comissões">{fmtBRL(ac.totalComissoes)}</Stat>
              <Stat rotulo="Lançamentos">{fmtNum(ac.totalLancamentos)}</Stat>
              <Stat rotulo="Clientes ativos">{fmtNum(ac.clientesAtivos)}</Stat>
              <Stat rotulo="Ciclos fechados">{fmtNum(ac.ciclosFechados)}</Stat>
            </div>
            {ac.clienteTop && <div className="mt-5 rounded-2xl bg-primary-light/60 p-4"><p className="text-sm text-muted">Cliente que mais gerou comissão</p>
              <p className="mt-0.5 text-lg font-bold">{ac.clienteTop.nome} <span className="num text-primary-deep">· {fmtBRL(ac.clienteTop.comissao)}</span></p></div>}
          </Card>
        </div>
      )}
    </div>
  );
}
