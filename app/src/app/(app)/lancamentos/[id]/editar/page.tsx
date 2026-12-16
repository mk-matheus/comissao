'use client';
import { useParams } from 'next/navigation';
import { useQuery } from '@tanstack/react-query';
import { api } from '@/lib/api';
import type { Lancamento } from '@/lib/types';
import { LancamentoForm } from '@/components/lancamentos/lancamento-form';
import { Aviso, Skeleton } from '@/components/ui';
import { mensagemDeErro } from '@/lib/erros';

export default function EditarLancamento() {
  const { id } = useParams<{ id: string }>();
  const { data, error } = useQuery({ queryKey: ['lancamento', id], queryFn: () => api<Lancamento>(`/lancamentos/${id}`), staleTime: 0 });
  if (error) return <Aviso tom="erro">{mensagemDeErro(error)}</Aviso>;
  if (!data) return <div className="space-y-4"><Skeleton className="h-10" /><Skeleton className="h-14" /><Skeleton className="h-14" /></div>;
  return <LancamentoForm inicial={data} />;
}
