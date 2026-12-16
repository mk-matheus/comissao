'use client';
import { useEffect, useState } from 'react';
import Link from 'next/link';
import { useRouter } from 'next/navigation';
import { useAuth } from '@/providers/auth';
import { codigoDeErro, mensagemDeErro } from '@/lib/erros';
import { Aviso, Button, Campo, Input } from '@/components/ui';

export default function Login() {
  const { entrar, estado } = useAuth(); const router = useRouter();
  const [id, setId] = useState(''); const [senha, setSenha] = useState('');
  const [erro, setErro] = useState<string | null>(null); const [env, setEnv] = useState(false);
  useEffect(() => { if (estado.status === 'logado') router.replace('/dashboard'); }, [estado, router]);

  async function enviar(e: React.FormEvent) {
    e.preventDefault(); setErro(null); setEnv(true);
    try { await entrar(id.trim(), senha); router.replace('/dashboard'); }
    catch (err) {
      if (codigoDeErro(err) === 'EMAIL_NAO_VERIFICADO') router.push(`/cadastro?verificar=${encodeURIComponent(id.trim())}`);
      else setErro(mensagemDeErro(err));
    } finally { setEnv(false); }
  }
  return (
    <>
      <h1 className="text-[28px] font-extrabold leading-tight tracking-tight">Bem-vinda de volta</h1>
      <p className="mb-7 mt-1 text-muted">Entre para ver quanto você tem a receber.</p>
      <form onSubmit={enviar} className="card space-y-4 p-5">
        {erro && <Aviso tom="erro">{erro}</Aviso>}
        <Campo rotulo="E-mail ou usuário">{(p) => <Input {...p} autoComplete="username" autoCapitalize="none" value={id} onChange={(e) => setId(e.target.value)} required />}</Campo>
        <Campo rotulo="Senha">{(p) => <Input {...p} type="password" autoComplete="current-password" value={senha} onChange={(e) => setSenha(e.target.value)} required />}</Campo>
        <Button type="submit" bloco carregando={env}>Entrar</Button>
      </form>
      <p className="mt-6 text-center text-muted">Ainda não tem conta? <Link href="/cadastro" className="font-bold text-primary">Criar conta</Link></p>
    </>
  );
}
