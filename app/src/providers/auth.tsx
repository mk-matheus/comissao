'use client';
import { createContext, useCallback, useContext, useEffect, useState, type ReactNode } from 'react';
import { useQueryClient } from '@tanstack/react-query';
import { api, refreshSession, setAccessToken } from '@/lib/api';
import type { Usuario } from '@/lib/types';

type Estado = { status: 'carregando' } | { status: 'anonimo' } | { status: 'logado'; usuario: Usuario };
interface Ctx { estado: Estado; entrar: (identificador: string, senha: string) => Promise<void>; sessaoIniciada: (accessToken?: string) => Promise<void>; sair: () => Promise<void>; recarregar: () => Promise<void> }
const AuthCtx = createContext<Ctx | null>(null);

export function AuthProvider({ children }: { children: ReactNode }) {
  const [estado, setEstado] = useState<Estado>({ status: 'carregando' });
  const qc = useQueryClient();

  const carregarUsuario = useCallback(async () => {
    try { setEstado({ status: 'logado', usuario: await api<Usuario>('/usuarios/me') }); }
    catch { setEstado({ status: 'anonimo' }); }
  }, []);

  useEffect(() => {
    (async () => ((await refreshSession()) ? carregarUsuario() : setEstado({ status: 'anonimo' })))();
  }, [carregarUsuario]);

  const sessaoIniciada = useCallback(async (token?: string) => { if (token) setAccessToken(token); await carregarUsuario(); }, [carregarUsuario]);
  const entrar = useCallback(async (identificador: string, senha: string) => {
    const r = await api<{ accessToken: string }>('/auth/login', { method: 'POST', body: { identificador, senha }, auth: false });
    await sessaoIniciada(r.accessToken);
  }, [sessaoIniciada]);
  const sair = useCallback(async () => {
    try { await api('/auth/logout', { method: 'POST' }); } catch { /* segue */ }
    setAccessToken(null); qc.clear(); setEstado({ status: 'anonimo' });
  }, [qc]);

  return <AuthCtx.Provider value={{ estado, entrar, sessaoIniciada, sair, recarregar: carregarUsuario }}>{children}</AuthCtx.Provider>;
}
export const useAuth = () => { const c = useContext(AuthCtx); if (!c) throw new Error('AuthProvider ausente'); return c; };
