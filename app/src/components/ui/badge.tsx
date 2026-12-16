import type { ReactNode } from 'react';
import { cn } from './cn';

export function Badge({ tom = 'verde', children }: { tom?: 'verde' | 'cinza' | 'aviso'; children: ReactNode }) {
  return (
    <span className={cn('inline-flex items-center gap-1.5 rounded-full px-3 py-1 text-[13px] font-bold',
      tom === 'verde' && 'bg-primary-light text-primary-deep',
      tom === 'cinza' && 'bg-[#EAEFED] text-muted',
      tom === 'aviso' && 'bg-warn-bg text-warn-ink')}>
      <span className={cn('h-1.5 w-1.5 rounded-full', tom === 'verde' ? 'bg-primary' : tom === 'aviso' ? 'bg-warn-ink' : 'bg-muted')} />
      {children}
    </span>
  );
}
