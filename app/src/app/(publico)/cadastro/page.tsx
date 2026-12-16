'use client';
import { Suspense, useEffect, useRef, useState } from 'react';
import Link from 'next/link';
import { useRouter, useSearchParams } from 'next/navigation';
import { api } from '@/lib/api';
import { useAuth } from '@/providers/auth';
import { ApiError, mensagemDeErro } from '@/lib/erros';
import { Aviso, Button, Campo, Input, useToast } from '@/components/ui';

function Fluxo() {
  const params = useSearchParams(); const router = useRouter(); const { sessaoIniciada } = useAuth(); const toast = useToast();
  const [email, setEmail] = useState(params.get('verificar') ?? '');
  const [etapa, setEtapa] = useState<'dados' | 'codigo'>(params.get('verificar') ? 'codigo' : 'dados');
  const [f, setF] = useState({ nome: '', username: '', senha: '' });
  const [erro, setErro] = useState<string | null>(null); const [campos, setCampos] = useState<Record<string, string>>({}); const [env, setEnv] = useState(false);
  const [codigo, setCodigo] = useState(''); const [espera, setEspera] = useState(0);
  const refCodigo = useRef<HTMLInputElement>(null);

  useEffect(() => { if (espera <= 0) return; const t = setTimeout(() => setEspera((e) => e - 1), 1000); return () => clearTimeout(t); }, [espera]);
  useEffect(() => { if (etapa === 'codigo') refCodigo.current?.focus(); }, [etapa]);

  const tratar = (e: unknown) => { setErro(mensagemDeErro(e)); if (e instanceof ApiError) setCampos(Object.fromEntries(e.fields.map((x) => [x.campo, x.mensagem]))); };

  async function cadastrar(e: React.FormEvent) {
    e.preventDefault(); setErro(null); setCampos({}); setEnv(true);
    try { await api('/auth/register', { method: 'POST', auth: false, body: { ...f, email: email.trim() } }); setEtapa('codigo'); setEspera(60); }
    catch (err) { tratar(err); } finally { setEnv(false); }
  }
  async function verificar(cod: string) {
    setErro(null); setEnv(true);
    try { const r = await api<{ accessToken: string }>('/auth/verify-email', { method: 'POST', auth: false, body: { email: email.trim(), codigo: cod } }); await sessaoIniciada(r.accessToken); router.replace('/dashboard'); }
    catch (err) { tratar(err); setCodigo(''); } finally { setEnv(false); }
  }
  async function reenviar() {
    try { await api('/auth/resend-code', { method: 'POST', auth: false, body: { email: email.trim() } }); setEspera(60); toast('Enviamos um novo código.'); } catch (err) { tratar(err); }
  }

  if (etapa === 'codigo') return (
    <>
      <h1 className="text-[28px] font-extrabold tracking-tight">Confirme seu e-mail</h1>
      <p className="mb-7 mt-1 text-muted">Enviamos um código de 6 dígitos para <b className="text-ink">{email}</b>.</p>
      <div className="card space-y-4 p-5">
        {erro && <Aviso tom="erro">{erro}</Aviso>}
        <Campo rotulo="Código">{(p) => (
          <Input {...p} ref={refCodigo} inputMode="numeric" autoComplete="one-time-code" maxLength={6} placeholder="000000" className="text-center text-2xl font-bold tracking-[.5em]"
            value={codigo} onChange={(e) => { const v = e.target.value.replace(/\D/g, '').slice(0, 6); setCodigo(v); if (v.length === 6) verificar(v); }} />)}</Campo>
        <Button bloco carregando={env} disabled={codigo.length < 6} onClick={() => verificar(codigo)}>Confirmar</Button>
        <Button variante="fantasma" bloco disabled={espera > 0} onClick={reenviar}>{espera > 0 ? `Reenviar em ${espera}s` : 'Reenviar código'}</Button>
      </div>
    </>
  );
  return (
    <>
      <h1 className="text-[28px] font-extrabold tracking-tight">Criar conta</h1>
      <p className="mb-7 mt-1 text-muted">Leva menos de um minuto.</p>
      <form onSubmit={cadastrar} className="card space-y-4 p-5">
        {erro && <Aviso tom="erro">{erro}</Aviso>}
        <Campo rotulo="Nome" erro={campos.nome}>{(p) => <Input {...p} autoComplete="name" value={f.nome} onChange={(e) => setF({ ...f, nome: e.target.value })} required minLength={2} maxLength={120} />}</Campo>
        <Campo rotulo="Nome de usuário" erro={campos.username} dica="Letras minúsculas, números, ponto e sublinhado.">{(p) => <Input {...p} autoCapitalize="none" value={f.username} onChange={(e) => setF({ ...f, username: e.target.value.toLowerCase() })} required minLength={3} maxLength={30} pattern="[a-z0-9._]+" />}</Campo>
        <Campo rotulo="E-mail" erro={campos.email}>{(p) => <Input {...p} type="email" autoComplete="email" value={email} onChange={(e) => setEmail(e.target.value)} required />}</Campo>
        <Campo rotulo="Senha" erro={campos.senha} dica="De 8 a 72 caracteres.">{(p) => <Input {...p} type="password" autoComplete="new-password" value={f.senha} onChange={(e) => setF({ ...f, senha: e.target.value })} required minLength={8} maxLength={72} />}</Campo>
        <Button type="submit" bloco carregando={env}>Criar conta</Button>
      </form>
      <p className="mt-6 text-center text-muted">Já tem conta? <Link href="/login" className="font-bold text-primary">Entrar</Link></p>
    </>
  );
}
export default function Cadastro() { return <Suspense><Fluxo /></Suspense>; }
