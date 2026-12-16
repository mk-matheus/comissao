'use client';
import { useId, type ReactNode } from 'react';
import { cn } from './cn';

export function Campo({ rotulo, erro, dica, children, className }: {
  rotulo: string;
  erro?: string | null;
  dica?: string;
  children: (props: { id: string; 'aria-invalid': boolean; 'aria-describedby'?: string }) => ReactNode;
  className?: string;
}) {
  const id = useId();
  const desc = erro || dica ? `${id}-d` : undefined;
  return (
    <div className={className}>
      <label htmlFor={id} className="label">{rotulo}</label>
      {children({ id, 'aria-invalid': !!erro, 'aria-describedby': desc })}
      {(erro || dica) && <p id={desc} className={cn('mt-1.5 text-[13px] font-medium', erro ? 'text-danger' : 'text-muted')}>{erro ?? dica}</p>}
    </div>
  );
}
