'use client';
import { createContext, useCallback, useContext, useState, type ReactNode } from 'react';
import { AlertCircle, CheckCircle2, X } from 'lucide-react';

interface ToastItem { id: number; texto: string; tom: 'ok' | 'erro'; acao?: ReactNode }
const ToastContext = createContext<(texto: string, tom?: 'ok' | 'erro', acao?: ReactNode) => void>(() => {});
export const useToast = () => useContext(ToastContext);

export function ToastProvider({ children }: { children: ReactNode }) {
  const [itens, setItens] = useState<ToastItem[]>([]);
  const mostrar = useCallback((texto: string, tom: 'ok' | 'erro' = 'ok', acao?: ReactNode) => {
    const id = Date.now() + Math.random();
    setItens((lista) => [...lista, { id, texto, tom, acao }]);
    setTimeout(() => setItens((lista) => lista.filter((item) => item.id !== id)), 6000);
  }, []);
  return (
    <ToastContext.Provider value={mostrar}>
      {children}
      <div aria-live="polite" className="pointer-events-none fixed inset-x-0 top-3 z-[60] mx-auto flex max-w-md flex-col gap-2 px-4">
        {itens.map((item) => (
          <div key={item.id} className="pointer-events-auto flex animate-rise items-start gap-3 rounded-2xl bg-ink p-4 text-[15px] font-medium text-white shadow-2xl">
            {item.tom === 'ok' ? <CheckCircle2 className="mt-0.5 h-5 w-5 shrink-0 text-[#6EE7B7]" /> : <AlertCircle className="mt-0.5 h-5 w-5 shrink-0 text-[#FCA5A5]" />}
            <div className="flex-1">{item.texto}{item.acao && <div className="mt-2 flex gap-4 font-bold text-[#6EE7B7]">{item.acao}</div>}</div>
            <button aria-label="Fechar" onClick={() => setItens((lista) => lista.filter((existing) => existing.id !== item.id))}><X className="h-4 w-4 opacity-70" /></button>
          </div>
        ))}
      </div>
    </ToastContext.Provider>
  );
}
