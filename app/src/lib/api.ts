import { ApiError } from './erros';

const BASE = '/api/v1';
export const MOCK = process.env.NEXT_PUBLIC_MOCK === '1';

// Access token só em memória (nunca localStorage). O refresh vai no cookie httpOnly.
let accessToken: string | null = null;
let refreshing: Promise<boolean> | null = null;
export const setAccessToken = (t: string | null) => { accessToken = t; };
export const temToken = () => accessToken !== null;

type Query = Record<string, string | number | boolean | null | undefined | (string | number)[]>;
interface Opts { method?: string; body?: unknown; query?: Query; auth?: boolean }

function qs(query?: Query) {
  if (!query) return '';
  const p = new URLSearchParams();
  for (const [k, v] of Object.entries(query)) {
    if (v === undefined || v === null || v === '') continue;
    (Array.isArray(v) ? v : [v]).forEach((x) => p.append(k, String(x)));
  }
  const s = p.toString();
  return s ? `?${s}` : '';
}

async function lerErro(res: Response): Promise<ApiError> {
  let corpo: Record<string, unknown> = {};
  try { corpo = await res.json(); } catch { /* corpo vazio */ }
  const { code, detail, fields, ...extra } = corpo as { code?: string; detail?: string; fields?: { campo: string; mensagem: string }[] };
  return new ApiError(res.status, code ?? 'ERRO_INTERNO', detail, fields ?? [], extra);
}

export async function refreshSession(): Promise<boolean> {
  if (MOCK) { accessToken = 'mock'; return true; }
  refreshing ??= (async () => {
    try {
      const res = await fetch(`${BASE}/auth/refresh`, { method: 'POST', credentials: 'include' });
      if (!res.ok) { accessToken = null; return false; }
      accessToken = ((await res.json()) as { accessToken: string }).accessToken;
      return true;
    } catch { return false; } finally { refreshing = null; }
  })();
  return refreshing;
}

async function fetchComAuth(path: string, opts: Opts): Promise<Response> {
  const go = () => fetch(`${BASE}${path}${qs(opts.query)}`, {
    method: opts.method ?? 'GET',
    credentials: 'include',
    headers: {
      ...(opts.body !== undefined ? { 'Content-Type': 'application/json' } : {}),
      ...(accessToken && opts.auth !== false ? { Authorization: `Bearer ${accessToken}` } : {}),
    },
    body: opts.body !== undefined ? JSON.stringify(opts.body) : undefined,
  });
  let res: Response;
  try { res = await go(); } catch { throw new ApiError(0, 'REDE'); }
  // 401 em rota protegida: renova uma vez (requisições simultâneas compartilham o mesmo refresh).
  if (res.status === 401 && opts.auth !== false && !path.startsWith('/auth/') && (await refreshSession())) {
    try { res = await go(); } catch { throw new ApiError(0, 'REDE'); }
  }
  return res;
}

export async function api<T = unknown>(path: string, opts: Opts = {}): Promise<T> {
  if (MOCK) {
    const { mockRequest } = await import('./mocks/mock');
    return mockRequest(opts.method ?? 'GET', path, opts.query ?? {}, opts.body) as T;
  }
  const res = await fetchComAuth(path, opts);
  if (!res.ok) throw await lerErro(res);
  if (res.status === 204 || res.status === 202) return undefined as T;
  return (await res.json()) as T;
}

/** Exportação: confere status e Content-Type antes de baixar (erros chegam como problem+json). */
export async function baixar(path: string, query: Query) {
  if (MOCK) throw new ApiError(0, 'ERRO_INTERNO', 'A exportação não está disponível no modo demonstração.');
  const res = await fetchComAuth(path, { query });
  if (!res.ok) throw await lerErro(res);
  const tipo = res.headers.get('Content-Type') ?? '';
  if (tipo.includes('json')) throw await lerErro(res);
  const nome = /filename\*?=(?:UTF-8'')?"?([^";]+)"?/i.exec(res.headers.get('Content-Disposition') ?? '')?.[1];
  const url = URL.createObjectURL(await res.blob());
  const a = document.createElement('a');
  a.href = url;
  a.download = nome ? decodeURIComponent(nome) : 'relatorio';
  a.click();
  setTimeout(() => URL.revokeObjectURL(url), 5000);
}
