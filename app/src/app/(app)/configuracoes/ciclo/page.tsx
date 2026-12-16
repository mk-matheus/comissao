'use client';
import { Suspense, useEffect, useState } from 'react';
import { useRouter, useSearchParams } from 'next/navigation';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { api } from '@/lib/api';
import { useAuth } from '@/providers/auth';
import { mensagemDeErro } from '@/lib/erros';
import { fmtDMY, hojeISO, periodo } from '@/lib/datas';
import type { ConfigCiclo } from '@/lib/types';
import { Aviso, Button, Cabecalho, Campo, Card, Input, Segmentado, useToast } from '@/components/ui';

type Tipo = ConfigCiclo['tipo']; type Contagem = ConfigCiclo['contagem'];

function Form() {
  const primeiro = useSearchParams().get('primeiro') === '1'; const router = useRouter(); const { recarregar } = useAuth(); const toast = useToast(); const qc = useQueryClient();
  const [tipo, setTipo] = useState<Tipo>('QUINZENAL'); const [contagem, setContagem] = useState<Contagem>('CALENDARIO'); const [dataInicial, setData] = useState(hojeISO());
  const [env, setEnv] = useState(false); const [erro, setErro] = useState<string | null>(null);
  const atual = useQuery({ queryKey: ['ciclo-config'], queryFn: () => api<{ vigente: ConfigCiclo | null }>('/usuarios/me/ciclo-config'), enabled: !primeiro });
  useEffect(() => { const v = atual.data?.vigente; if (v) { setTipo(v.tipo); setContagem(v.contagem); if (v.dataInicial) setData(v.dataInicial); } }, [atual.data]);

  const query = { tipo, contagem, dataInicial: contagem === 'A_PARTIR_DE_DATA' ? dataInicial : undefined };
  const previa = useQuery({ queryKey: ['ciclo-previa', tipo, contagem, dataInicial], queryFn: () => api<{ vigenteAPartirDe: string; ciclos: { inicio: string; fim: string }[] }>('/usuarios/me/ciclo-config/previa', { query }) });

  async function salvar() {
    setEnv(true); setErro(null);
    try { await api('/usuarios/me/ciclo-config', { method: 'PUT', body: { tipo, contagem, dataInicial: query.dataInicial ?? null } }); await recarregar(); await qc.invalidateQueries(); toast('Ciclo configurado.'); router.replace('/dashboard'); }
    catch (e) { setErro(mensagemDeErro(e)); } finally { setEnv(false); }
  }
  return (
    <div>
      <Cabecalho titulo={primeiro ? 'Como funcionam seus ciclos?' : 'Configurar ciclo'} voltar={primeiro ? undefined : () => router.back()} />
      {primeiro && <p className="-mt-2 mb-5 text-muted">Defina o período de pagamento para organizar seus lançamentos. Dá para mudar depois.</p>}
      <div className="space-y-4">
        {erro && <Aviso tom="erro">{erro}</Aviso>}
        <Card className="space-y-4">
          <div><span className="label">Frequência</span><Segmentado rotulo="Frequência" valor={tipo} onChange={setTipo} opcoes={[{ v: 'SEMANAL', t: 'Semanal' }, { v: 'QUINZENAL', t: 'Quinzenal' }, { v: 'MENSAL', t: 'Mensal' }]} /></div>
          <div><span className="label">Contagem</span><Segmentado rotulo="Contagem" valor={contagem} onChange={setContagem} opcoes={[{ v: 'CALENDARIO', t: 'Calendário' }, { v: 'A_PARTIR_DE_DATA', t: 'A partir de uma data' }]} /></div>
          {contagem === 'A_PARTIR_DE_DATA' && <Campo rotulo="Data inicial">{(p) => <Input {...p} type="date" value={dataInicial} onChange={(e) => setData(e.target.value)} />}</Campo>}
        </Card>
        {previa.data && <Card><h2 className="mb-3 font-bold text-muted">Prévia dos próximos ciclos</h2>
          <ul className="space-y-2">{previa.data.ciclos.slice(0, 4).map((c) => <li key={c.inicio} className="num flex items-center gap-3 font-semibold"><span className="h-2 w-2 rounded-full bg-primary" />{periodo(c.inicio, c.fim)}</li>)}</ul>
          {!primeiro && <p className="mt-3 text-sm text-muted">A mudança vale a partir de {fmtDMY(previa.data.vigenteAPartirDe)}.</p>}</Card>}
        <Button bloco carregando={env} onClick={salvar}>{primeiro ? 'Começar' : 'Salvar'}</Button>
      </div>
    </div>
  );
}
export default function ConfigCicloPage() { return <Suspense><Form /></Suspense>; }
