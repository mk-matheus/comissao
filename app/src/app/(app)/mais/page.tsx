'use client';
import Link from 'next/link';
import { useRouter } from 'next/navigation';
import { CalendarCheck2, ChevronRight, LogOut, Settings2 } from 'lucide-react';
import { useAuth } from '@/providers/auth';
import { Button, Cabecalho, Card } from '@/components/ui';

export default function Mais() {
  const { estado, sair } = useAuth(); const router = useRouter();
  if (estado.status !== 'logado') return null;
  const u = estado.usuario;
  const itens = [{ href: '/ciclos', t: 'Ciclos', d: 'Fechar e reabrir períodos', I: CalendarCheck2 }, { href: '/configuracoes/ciclo', t: 'Configurar ciclo', d: 'Semanal, quinzenal ou mensal', I: Settings2 }];
  return (
    <div>
      <Cabecalho titulo="Mais" />
      <Card className="mb-4 flex items-center gap-4"><span className="grid h-14 w-14 place-items-center rounded-full bg-gradient-to-br from-primary to-primary-deep text-xl font-extrabold text-white">{u.nome.charAt(0).toUpperCase()}</span>
        <div className="min-w-0"><p className="truncate text-lg font-bold">{u.nome}</p><p className="truncate text-muted">@{u.username} · {u.email}</p></div></Card>
      <ul className="mb-6 overflow-hidden rounded-card border border-line bg-white shadow-card">
        {itens.map((i) => <li key={i.href} className="border-b border-line last:border-0"><Link href={i.href} className="flex items-center gap-4 p-4 transition hover:bg-canvas">
          <span className="grid h-11 w-11 place-items-center rounded-xl bg-primary-light text-primary"><i.I className="h-5 w-5" /></span>
          <span className="flex-1"><span className="block font-bold">{i.t}</span><span className="text-sm text-muted">{i.d}</span></span><ChevronRight className="h-5 w-5 text-muted" /></Link></li>)}
      </ul>
      <Button variante="contorno" bloco onClick={async () => { await sair(); router.replace('/login'); }}><LogOut className="h-5 w-5" />Sair</Button>
    </div>
  );
}
