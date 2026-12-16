'use client';
import { useEffect } from 'react';
import { usePathname, useRouter } from 'next/navigation';
import { useAuth } from '@/providers/auth';
import { NavInferior, NavLateral } from '@/components/layout/nav';
import { Skeleton } from '@/components/ui';

// Telas de ação (formulário/assistente) têm barra de ações própria no rodapé: escondem a navegação inferior no celular.
const TELA_CHEIA = [/^\/lancamentos\/(novo|[^/]+\/editar)$/, /^\/ciclos\/[^/]+\/fechar$/, /^\/configuracoes\/ciclo$/];

export default function AppLayout({ children }: { children: React.ReactNode }) {
  const { estado } = useAuth();
  const router = useRouter();
  const p = usePathname();

  useEffect(() => {
    if (estado.status === 'anonimo') router.replace('/login');
    else if (estado.status === 'logado' && !estado.usuario.cicloConfigurado && p !== '/configuracoes/ciclo') router.replace('/configuracoes/ciclo?primeiro=1');
  }, [estado, p, router]);

  if (estado.status !== 'logado') return <div className="mx-auto max-w-md space-y-4 p-5 pt-10"><Skeleton className="h-8 w-32" /><Skeleton className="h-64" /><Skeleton className="h-40" /></div>;
  const cheia = TELA_CHEIA.some((r) => r.test(p));
  return (
    <>
      <NavLateral />
      <main className={`mx-auto w-full max-w-5xl px-5 pt-[max(1.25rem,env(safe-area-inset-top))] md:ml-60 md:px-10 md:pt-10 ${cheia ? 'pb-48 md:pb-32' : 'pb-32 md:pb-12'}`}>
        <div className="mx-auto max-w-2xl lg:max-w-4xl">{children}</div>
      </main>
      {!cheia && <NavInferior />}
    </>
  );
}
