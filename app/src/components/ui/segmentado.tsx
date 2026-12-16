import { cn } from './cn';

export function Segmentado<T extends string>({ valor, opcoes, onChange, rotulo, className }: {
  valor: T;
  opcoes: { v: T; t: string }[];
  onChange: (valor: T) => void;
  rotulo: string;
  className?: string;
}) {
  return (
    <div role="radiogroup" aria-label={rotulo} className={cn('flex rounded-field bg-[#EAEFED] p-1', className)}>
      {opcoes.map((opcao) => (
        <button key={opcao.v} type="button" role="radio" aria-checked={valor === opcao.v} onClick={() => onChange(opcao.v)}
          className={cn('h-12 flex-1 rounded-[11px] px-3 text-[15px] font-bold transition',
            valor === opcao.v ? 'bg-white text-primary-deep shadow-card ring-1 ring-primary/30' : 'text-muted hover:text-ink')}>
          {opcao.t}
        </button>
      ))}
    </div>
  );
}
