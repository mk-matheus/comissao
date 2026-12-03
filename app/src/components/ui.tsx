'use client';
import { createContext, forwardRef, useCallback, useContext, useId, useState, type ButtonHTMLAttributes, type InputHTMLAttributes, type ReactNode } from 'react';
import clsx from 'clsx';
import { AlertCircle, CheckCircle2, Loader2, X } from 'lucide-react';

export const cn = clsx;

type BtnProps = ButtonHTMLAttributes<HTMLButtonElement> & { variante?: 'primario' | 'contorno' | 'fantasma' | 'perigo'; carregando?: boolean; bloco?: boolean };
export const Button = forwardRef<HTMLButtonElement, BtnProps>(function Button({ variante = 'primario', carregando, bloco, className, children, disabled, ...p }, ref) {
  return (
    <button ref={ref} disabled={disabled || carregando} {...p}
      className={cn('inline-flex h-14 items-center justify-center gap-2 rounded-btn px-6 text-base font-bold transition active:scale-[.98] disabled:cursor-not-allowed disabled:opacity-50',
        bloco && 'w-full',
        variante === 'primario' && 'bg-primary text-white shadow-fab hover:bg-primary-dark',
        variante === 'contorno' && 'border-[1.5px] border-primary bg-white text-primary hover:bg-primary-light/60',
        variante === 'fantasma' && 'text-primary hover:bg-primary-light/60',
        variante === 'perigo' && 'bg-danger text-white hover:opacity-90', className)}>
      {carregando && <Loader2 className="h-5 w-5 animate-spin" aria-hidden />}{children}
    </button>
  );
});

export function Card({ className, children, ...p }: { className?: string; children: ReactNode } & React.HTMLAttributes<HTMLDivElement>) {
  return <div {...p} className={cn('card p-5', className)}>{children}</div>;
}

export function Badge({ tom = 'verde', children }: { tom?: 'verde' | 'cinza' | 'aviso'; children: ReactNode }) {
  return <span className={cn('inline-flex items-center gap-1.5 rounded-full px-3 py-1 text-[13px] font-bold',
    tom === 'verde' && 'bg-primary-light text-primary-deep', tom === 'cinza' && 'bg-[#EAEFED] text-muted', tom === 'aviso' && 'bg-warn-bg text-warn-ink')}>
    <span className={cn('h-1.5 w-1.5 rounded-full', tom === 'verde' ? 'bg-primary' : tom === 'aviso' ? 'bg-warn-ink' : 'bg-muted')} />{children}</span>;
}

export const Skeleton = ({ className }: { className?: string }) => <div aria-hidden className={cn('skeleton', className)} />;

export function Campo({ rotulo, erro, dica, children, className }: { rotulo: string; erro?: string | null; dica?: string; children: (p: { id: string; 'aria-invalid': boolean; 'aria-describedby'?: string }) => ReactNode; className?: string }) {
  const id = useId(); const desc = erro || dica ? `${id}-d` : undefined;
  return (
    <div className={className}>
      <label htmlFor={id} className="label">{rotulo}</label>
      {children({ id, 'aria-invalid': !!erro, 'aria-describedby': desc })}
      {(erro || dica) && <p id={desc} className={cn('mt-1.5 text-[13px] font-medium', erro ? 'text-danger' : 'text-muted')}>{erro ?? dica}</p>}
    </div>
  );
}

export const Input = forwardRef<HTMLInputElement, InputHTMLAttributes<HTMLInputElement> & { sufixo?: string; prefixo?: string }>(function Input({ sufixo, prefixo, className, ...p }, ref) {
  if (!sufixo && !prefixo) return <input ref={ref} {...p} className={cn('field', className)} />;
  return (
    <div className="relative">
      {prefixo && <span className="pointer-events-none absolute left-4 top-1/2 -translate-y-1/2 font-medium text-muted">{prefixo}</span>}
      <input ref={ref} {...p} className={cn('field', prefixo && 'pl-11', sufixo && 'pr-10', className)} />
      {sufixo && <span className="pointer-events-none absolute right-4 top-1/2 -translate-y-1/2 font-medium text-muted">{sufixo}</span>}
    </div>
  );
});

export function Segmentado<T extends string>({ valor, opcoes, onChange, rotulo, className }: { valor: T; opcoes: { v: T; t: string }[]; onChange: (v: T) => void; rotulo: string; className?: string }) {
  return (
    <div role="radiogroup" aria-label={rotulo} className={cn('flex rounded-field bg-[#EAEFED] p-1', className)}>
      {opcoes.map((o) => (
        <button key={o.v} type="button" role="radio" aria-checked={valor === o.v} onClick={() => onChange(o.v)}
          className={cn('h-12 flex-1 rounded-[11px] px-3 text-[15px] font-bold transition', valor === o.v ? 'bg-white text-primary-deep shadow-card ring-1 ring-primary/30' : 'text-muted hover:text-ink')}>{o.t}</button>
      ))}
    </div>
  );
}

export function Cabecalho({ titulo, voltar, direita }: { titulo: string; voltar?: () => void; direita?: ReactNode }) {
  return (
    <header className="mb-5 flex items-center gap-3">
      {voltar && <button onClick={voltar} aria-label="Voltar" className="-ml-2 grid h-11 w-11 place-items-center rounded-full text-ink hover:bg-black/5">
        <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.4" strokeLinecap="round" strokeLinejoin="round"><path d="m15 18-6-6 6-6" /></svg></button>}
      <h1 className="flex-1 text-[22px] font-bold tracking-tight">{titulo}</h1>{direita}
    </header>
  );
}

export function Aviso({ tom = 'aviso', children }: { tom?: 'aviso' | 'erro'; children: ReactNode }) {
  return <div role={tom === 'erro' ? 'alert' : 'note'} className={cn('flex gap-3 rounded-card border p-4 text-[15px] font-medium leading-snug', tom === 'aviso' ? 'border-warn-line bg-warn-bg text-warn-ink' : 'border-danger/30 bg-danger-bg text-danger')}>
    <AlertCircle className="mt-0.5 h-5 w-5 shrink-0" aria-hidden /><div>{children}</div></div>;
}

export function Vazio({ titulo, texto, acao }: { titulo: string; texto: string; acao?: ReactNode }) {
  return <div className="card flex flex-col items-center gap-2 px-6 py-10 text-center"><p className="text-lg font-bold">{titulo}</p><p className="max-w-xs text-muted">{texto}</p>{acao && <div className="mt-3">{acao}</div>}</div>;
}

// Toasts
interface T { id: number; texto: string; tom: 'ok' | 'erro'; acao?: ReactNode }
const ToastCtx = createContext<(texto: string, tom?: 'ok' | 'erro', acao?: ReactNode) => void>(() => {});
export const useToast = () => useContext(ToastCtx);
export function ToastProvider({ children }: { children: ReactNode }) {
  const [itens, setItens] = useState<T[]>([]);
  const mostrar = useCallback((texto: string, tom: 'ok' | 'erro' = 'ok', acao?: ReactNode) => {
    const id = Date.now() + Math.random();
    setItens((l) => [...l, { id, texto, tom, acao }]);
    setTimeout(() => setItens((l) => l.filter((x) => x.id !== id)), 6000);
  }, []);
  return (
    <ToastCtx.Provider value={mostrar}>
      {children}
      <div aria-live="polite" className="pointer-events-none fixed inset-x-0 top-3 z-[60] mx-auto flex max-w-md flex-col gap-2 px-4">
        {itens.map((t) => (
          <div key={t.id} className="pointer-events-auto flex animate-rise items-start gap-3 rounded-2xl bg-ink p-4 text-[15px] font-medium text-white shadow-2xl">
            {t.tom === 'ok' ? <CheckCircle2 className="mt-0.5 h-5 w-5 shrink-0 text-[#6EE7B7]" /> : <AlertCircle className="mt-0.5 h-5 w-5 shrink-0 text-[#FCA5A5]" />}
            <div className="flex-1">{t.texto}{t.acao && <div className="mt-2 flex gap-4 font-bold text-[#6EE7B7]">{t.acao}</div>}</div>
            <button aria-label="Fechar" onClick={() => setItens((l) => l.filter((x) => x.id !== t.id))}><X className="h-4 w-4 opacity-70" /></button>
          </div>
        ))}
      </div>
    </ToastCtx.Provider>
  );
}

export function Dialogo({ aberto, titulo, onFechar, children }: { aberto: boolean; titulo: string; onFechar: () => void; children: ReactNode }) {
  if (!aberto) return null;
  return (
    <div className="fixed inset-0 z-50 flex items-end justify-center bg-ink/50 p-0 backdrop-blur-sm md:items-center md:p-4" onClick={onFechar}>
      <div role="dialog" aria-modal="true" aria-label={titulo} onClick={(e) => e.stopPropagation()} className="w-full max-w-md animate-rise rounded-t-[28px] bg-white p-6 shadow-2xl md:rounded-[28px]">
        <h2 className="mb-3 text-xl font-bold">{titulo}</h2>{children}
      </div>
    </div>
  );
}
