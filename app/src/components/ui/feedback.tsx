import type { ReactNode } from 'react';
import { AlertCircle } from 'lucide-react';
import { cn } from './cn';

export function Aviso({ tom = 'aviso', children }: { tom?: 'aviso' | 'erro'; children: ReactNode }) {
  return (
    <div role={tom === 'erro' ? 'alert' : 'note'} className={cn('flex gap-3 rounded-card border p-4 text-[15px] font-medium leading-snug',
      tom === 'aviso' ? 'border-warn-line bg-warn-bg text-warn-ink' : 'border-danger/30 bg-danger-bg text-danger')}>
      <AlertCircle className="mt-0.5 h-5 w-5 shrink-0" aria-hidden /><div>{children}</div>
    </div>
  );
}

export function Vazio({ titulo, texto, acao }: { titulo: string; texto: string; acao?: ReactNode }) {
  return (
    <div className="card flex flex-col items-center gap-2 px-6 py-10 text-center">
      <p className="text-lg font-bold">{titulo}</p>
      <p className="max-w-xs text-muted">{texto}</p>
      {acao && <div className="mt-3">{acao}</div>}
    </div>
  );
}
