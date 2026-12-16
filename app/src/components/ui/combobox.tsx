'use client';
import { useEffect, useId, useRef, useState } from 'react';
import { Plus } from 'lucide-react';
import { cn } from '@/components/ui';

export interface Item { id: string; nome: string }
interface Props<T extends Item> {
  id?: string; valor: T | null; onSelecionar: (i: T | null) => void; buscar: (texto: string) => Promise<T[]>;
  onCriar?: (nome: string) => Promise<T>; placeholder?: string; invalido?: boolean; descricaoId?: string; inputRef?: React.Ref<HTMLInputElement>;
}

const sem = (s: string) => s.normalize('NFD').replace(/\p{M}/gu, '').toLowerCase();

export function Combobox<T extends Item>({ id, valor, onSelecionar, buscar, onCriar, placeholder, invalido, descricaoId, inputRef }: Props<T>) {
  const lid = useId();
  const [texto, setTexto] = useState(valor?.nome ?? '');
  const [aberto, setAberto] = useState(false);
  const [itens, setItens] = useState<T[]>([]);
  const [ativo, setAtivo] = useState(0);
  const [criando, setCriando] = useState(false);
  const caixa = useRef<HTMLDivElement>(null);

  useEffect(() => { setTexto(valor?.nome ?? ''); }, [valor]);
  useEffect(() => {
    if (!aberto) return;
    let vivo = true;
    const t = setTimeout(() => buscar(valor && texto === valor.nome ? '' : texto).then((r) => vivo && (setItens(r.slice(0, 20)), setAtivo(0))).catch(() => vivo && setItens([])), 250);
    return () => { vivo = false; clearTimeout(t); };
  }, [texto, aberto]); // eslint-disable-line react-hooks/exhaustive-deps
  useEffect(() => {
    const fora = (e: MouseEvent) => { if (!caixa.current?.contains(e.target as Node)) setAberto(false); };
    document.addEventListener('mousedown', fora); return () => document.removeEventListener('mousedown', fora);
  }, []);

  const termo = texto.trim();
  const podeCriar = !!onCriar && termo.length > 1 && !(valor && termo === valor.nome) && !itens.some((i) => sem(i.nome) === sem(termo));
  const total = itens.length + (podeCriar ? 1 : 0);

  const escolher = (i: T) => { onSelecionar(i); setAberto(false); };
  const criar = async () => { if (!onCriar || criando) return; setCriando(true); try { escolher(await onCriar(termo)); } finally { setCriando(false); } };

  const realce = (nome: string) => {
    const i = sem(nome).indexOf(sem(termo));
    if (!termo || i < 0) return nome;
    return <>{nome.slice(0, i)}<mark className="rounded bg-primary-light px-0.5 text-primary-deep">{nome.slice(i, i + termo.length)}</mark>{nome.slice(i + termo.length)}</>;
  };

  return (
    <div ref={caixa} className="relative">
      <input id={id} ref={inputRef} role="combobox" aria-expanded={aberto} aria-controls={lid} aria-autocomplete="list" aria-invalid={invalido} aria-describedby={descricaoId}
        aria-activedescendant={aberto ? `${lid}-${ativo}` : undefined} autoComplete="off" className="field" placeholder={placeholder} value={texto}
        onFocus={(e) => { setAberto(true); e.currentTarget.select(); }}
        onChange={(e) => { setTexto(e.target.value); if (valor) onSelecionar(null); setAberto(true); }}
        onKeyDown={(e) => {
          if (e.key === 'ArrowDown') { e.preventDefault(); setAberto(true); setAtivo((a) => Math.min(a + 1, total - 1)); }
          else if (e.key === 'ArrowUp') { e.preventDefault(); setAtivo((a) => Math.max(a - 1, 0)); }
          else if (e.key === 'Enter' && aberto && total) { e.preventDefault(); ativo < itens.length ? escolher(itens[ativo]!) : criar(); }
          else if (e.key === 'Escape') setAberto(false);
        }} />
      {aberto && (
        <ul id={lid} role="listbox" className="absolute z-30 mt-2 max-h-64 w-full min-w-[220px] animate-rise overflow-auto rounded-2xl border border-line bg-white p-1.5 shadow-2xl">
          {itens.map((i, n) => (
            <li key={i.id} id={`${lid}-${n}`} role="option" aria-selected={valor?.id === i.id} onMouseEnter={() => setAtivo(n)} onMouseDown={(e) => { e.preventDefault(); escolher(i); }}
              className={cn('cursor-pointer rounded-xl px-3.5 py-3 text-base font-medium', n === ativo && 'bg-primary-light/70')}>{realce(i.nome)}</li>
          ))}
          {podeCriar && (
            <li id={`${lid}-${itens.length}`} role="option" aria-selected={false} onMouseEnter={() => setAtivo(itens.length)} onMouseDown={(e) => { e.preventDefault(); criar(); }}
              className={cn('flex cursor-pointer items-center gap-2 rounded-xl px-3.5 py-3 text-base font-bold text-primary', ativo === itens.length && 'bg-primary-light/70')}>
              <Plus className="h-4 w-4" />{criando ? 'Criando…' : `Criar “${termo}”`}</li>
          )}
          {!total && <li className="px-3.5 py-3 text-muted">Nenhum resultado</li>}
        </ul>
      )}
    </div>
  );
}
