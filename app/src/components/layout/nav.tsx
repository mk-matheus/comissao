'use client';
import Link from 'next/link';
import { usePathname } from 'next/navigation';
import { BarChart3, CalendarCheck2, Clock, Home, MoreHorizontal, Plus } from 'lucide-react';
import { cn } from '@/components/ui';

const ITENS = [
  { href: '/dashboard', t: 'Início', I: Home }, { href: '/historico', t: 'Histórico', I: Clock },
  { href: '/relatorios', t: 'Relatórios', I: BarChart3 }, { href: '/mais', t: 'Mais', I: MoreHorizontal },
];
const ativoEm = (p: string, h: string) => p === h || p.startsWith(h + '/');

export function NavInferior() {
  const p = usePathname();
  const L = (x: (typeof ITENS)[number]) => (
    <Link key={x.href} href={x.href} aria-current={ativoEm(p, x.href) ? 'page' : undefined}
      className={cn('flex flex-1 flex-col items-center gap-1 py-1 text-xs font-semibold transition', ativoEm(p, x.href) ? 'text-primary' : 'text-muted')}>
      <span className={cn('grid h-8 w-14 place-items-center rounded-full transition', ativoEm(p, x.href) && 'bg-primary-light')}><x.I className="h-[22px] w-[22px]" strokeWidth={2.2} /></span>{x.t}</Link>
  );
  return (
    <nav aria-label="Principal" className="fixed inset-x-0 bottom-0 z-40 border-t border-line bg-white/85 pb-[env(safe-area-inset-bottom)] backdrop-blur-xl md:hidden">
      <div className="mx-auto flex max-w-md items-end px-2 pb-1.5 pt-2">
        {L(ITENS[0]!)}{L(ITENS[1]!)}
        <div className="flex flex-1 justify-center">
          <Link href="/lancamentos/novo" aria-label="Novo lançamento" className="-mt-8 grid h-16 w-16 place-items-center rounded-full bg-gradient-to-br from-primary to-primary-dark text-white shadow-fab ring-4 ring-canvas transition active:scale-95">
            <Plus className="h-8 w-8" strokeWidth={2.6} /></Link>
        </div>
        {L(ITENS[2]!)}{L(ITENS[3]!)}
      </div>
    </nav>
  );
}

export function NavLateral() {
  const p = usePathname();
  const todos = [...ITENS.slice(0, 2), { href: '/ciclos', t: 'Ciclos', I: CalendarCheck2 }, ...ITENS.slice(2)];
  return (
    <aside className="fixed inset-y-0 left-0 z-40 hidden w-60 flex-col border-r border-line bg-white/70 p-5 backdrop-blur-xl md:flex">
      <div className="mb-8 flex items-center gap-2.5 px-2 text-xl font-extrabold tracking-tight text-primary-deep">
        <span className="grid h-9 w-9 place-items-center rounded-xl bg-primary text-sm text-white">R$</span>Comissão</div>
      <Link href="/lancamentos/novo" className="mb-6 flex h-12 items-center justify-center gap-2 rounded-btn bg-primary font-bold text-white shadow-fab transition hover:bg-primary-dark"><Plus className="h-5 w-5" strokeWidth={2.6} />Novo lançamento</Link>
      <nav aria-label="Principal" className="flex flex-col gap-1">
        {todos.map((x) => (
          <Link key={x.href} href={x.href} aria-current={ativoEm(p, x.href) ? 'page' : undefined}
            className={cn('flex items-center gap-3 rounded-xl px-3 py-3 text-[15px] font-semibold transition', ativoEm(p, x.href) ? 'bg-primary-light text-primary-deep' : 'text-muted hover:bg-black/5')}>
            <x.I className="h-5 w-5" strokeWidth={2.2} />{x.t}</Link>
        ))}
      </nav>
    </aside>
  );
}
