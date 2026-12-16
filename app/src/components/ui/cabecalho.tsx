import type { ReactNode } from 'react';

export function Cabecalho({ titulo, voltar, direita }: { titulo: string; voltar?: () => void; direita?: ReactNode }) {
  return (
    <header className="mb-5 flex items-center gap-3">
      {voltar && <button onClick={voltar} aria-label="Voltar" className="-ml-2 grid h-11 w-11 place-items-center rounded-full text-ink hover:bg-black/5">
        <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.4" strokeLinecap="round" strokeLinejoin="round"><path d="m15 18-6-6 6-6" /></svg>
      </button>}
      <h1 className="flex-1 text-[22px] font-bold tracking-tight">{titulo}</h1>{direita}
    </header>
  );
}
