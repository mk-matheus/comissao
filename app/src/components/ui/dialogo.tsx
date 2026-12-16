import type { ReactNode } from 'react';

export function Dialogo({ aberto, titulo, onFechar, children }: {
  aberto: boolean;
  titulo: string;
  onFechar: () => void;
  children: ReactNode;
}) {
  if (!aberto) return null;
  return (
    <div className="fixed inset-0 z-50 flex items-end justify-center bg-ink/50 p-0 backdrop-blur-sm md:items-center md:p-4" onClick={onFechar}>
      <div role="dialog" aria-modal="true" aria-label={titulo} onClick={(event) => event.stopPropagation()} className="w-full max-w-md animate-rise rounded-t-[28px] bg-white p-6 shadow-2xl md:rounded-[28px]">
        <h2 className="mb-3 text-xl font-bold">{titulo}</h2>{children}
      </div>
    </div>
  );
}
