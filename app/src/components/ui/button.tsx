'use client';
import { forwardRef, type ButtonHTMLAttributes } from 'react';
import { Loader2 } from 'lucide-react';
import { cn } from './cn';

type Props = ButtonHTMLAttributes<HTMLButtonElement> & {
  variante?: 'primario' | 'contorno' | 'fantasma' | 'perigo';
  carregando?: boolean;
  bloco?: boolean;
};

export const Button = forwardRef<HTMLButtonElement, Props>(function Button(
  { variante = 'primario', carregando, bloco, className, children, disabled, ...props },
  ref,
) {
  return (
    <button
      ref={ref}
      disabled={disabled || carregando}
      {...props}
      className={cn(
        'inline-flex h-14 items-center justify-center gap-2 rounded-btn px-6 text-base font-bold transition active:scale-[.98] disabled:cursor-not-allowed disabled:opacity-50',
        bloco && 'w-full',
        variante === 'primario' && 'bg-primary text-white shadow-fab hover:bg-primary-dark',
        variante === 'contorno' && 'border-[1.5px] border-primary bg-white text-primary hover:bg-primary-light/60',
        variante === 'fantasma' && 'text-primary hover:bg-primary-light/60',
        variante === 'perigo' && 'bg-danger text-white hover:opacity-90',
        className,
      )}
    >
      {carregando && <Loader2 className="h-5 w-5 animate-spin" aria-hidden />}
      {children}
    </button>
  );
});
