'use client';
import { useState } from 'react';
import { dec, fmtBRL } from '@/lib/dinheiro';
import { fmtDM, periodo } from '@/lib/datas';
import { cn } from '@/components/ui';

export interface PontoCiclo { inicio: string; fim: string; comissao: string; liquido: string; atual: boolean }

/** Barras de comissão por ciclo. Leve (sem lib), com tooltip por foco/hover e tabela alternativa para leitor de tela. */
export function GraficoCiclos({ pontos }: { pontos: PontoCiclo[] }) {
  const [foco, setFoco] = useState<number | null>(null);
  const max = Math.max(1, ...pontos.map((p) => Number(dec(p.comissao))));
  return (
    <div>
      <div className="relative flex h-44 items-end gap-2.5 border-b border-line pt-8 sm:gap-4" role="img" aria-label="Comissão por ciclo">
        {[0.5, 1].map((g) => <div key={g} aria-hidden className="absolute inset-x-0 border-t border-dashed border-line" style={{ bottom: `${g * 100 * 0.78 + 0}%`, display: g === 1 ? 'none' : undefined }} />)}
        {pontos.map((p, i) => {
          const h = Math.max(6, (Number(dec(p.comissao)) / max) * 100);
          return (
            <div key={p.inicio} className="relative flex h-full flex-1 flex-col justify-end">
              {foco === i && (
                <div className="absolute -top-1 left-1/2 z-10 -translate-x-1/2 whitespace-nowrap rounded-lg bg-ink px-2.5 py-1.5 text-xs font-bold text-white shadow-lg">
                  {fmtBRL(p.comissao)}<span className="block font-medium opacity-70">Líq. {fmtBRL(p.liquido)}</span></div>
              )}
              <button type="button" onMouseEnter={() => setFoco(i)} onMouseLeave={() => setFoco(null)} onFocus={() => setFoco(i)} onBlur={() => setFoco(null)}
                aria-label={`${periodo(p.inicio, p.fim)}: comissão ${fmtBRL(p.comissao)}`}
                style={{ height: `${h * 0.78}%`, transitionDelay: `${i * 50}ms` }}
                className={cn('w-full origin-bottom animate-rise rounded-t-[10px] transition-all duration-300', p.atual ? 'bg-gradient-to-t from-primary-dark to-primary' : 'bg-primary-soft hover:bg-primary/60')} />
            </div>
          );
        })}
      </div>
      <div className="mt-2 flex gap-2.5 sm:gap-4" aria-hidden>
        {pontos.map((p) => <span key={p.inicio} className={cn('flex-1 text-center text-xs font-semibold', p.atual ? 'text-primary-deep' : 'text-muted')}>{fmtDM(p.inicio)}</span>)}
      </div>
      <table className="sr-only"><caption>Comissão e líquido por ciclo</caption>
        <thead><tr><th>Ciclo</th><th>Comissão</th><th>Líquido</th></tr></thead>
        <tbody>{pontos.map((p) => <tr key={p.inicio}><td>{periodo(p.inicio, p.fim)}</td><td>{fmtBRL(p.comissao)}</td><td>{fmtBRL(p.liquido)}</td></tr>)}</tbody></table>
    </div>
  );
}
