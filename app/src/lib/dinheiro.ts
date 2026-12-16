import Big from 'big.js';

// Dinheiro nunca é `number`: big.js com HALF_UP, como no back-end.
Big.RM = Big.roundHalfUp;
Big.DP = 20;

export type Decimal = Big;
export const ZERO = new Big(0);

/** Lê string da API ("1234.50"). */
export function dec(v: string | number | null | undefined): Big {
  if (v === null || v === undefined || v === '') return ZERO;
  try { return new Big(v); } catch { return ZERO; }
}

/** Lê o que a pessoa digitou ("1.234,50", "180,5", "180.50"). Retorna null se inválido. */
export function parseEntrada(texto: string): Big | null {
  const limpo = texto.replace(/[R$\s%]/g, '');
  if (!limpo) return null;
  const normal = limpo.includes(',') ? limpo.replace(/\./g, '').replace(',', '.') : limpo;
  if (!/^\d*\.?\d+$|^\d+\.$/.test(normal)) return null;
  try { return new Big(normal); } catch { return null; }
}

export const arred = (v: Big) => v.round(2, Big.roundHalfUp);

/** Espelha CalculadoraComissao do back: bruto × % ÷ 100, 2 casas, HALF_UP. */
export function calcularComissao(bruto: Big, percentual: Big): Big {
  return arred(bruto.times(percentual).div(100));
}

/** Espelha CalculadoraDesconto: VALOR é o próprio valor; PERCENTUAL incide sobre a base. */
export function calcularDesconto(base: Big, modo: 'VALOR' | 'PERCENTUAL', valor: Big): Big {
  return modo === 'VALOR' ? arred(valor) : arred(base.times(valor).div(100));
}

const brl = new Intl.NumberFormat('pt-BR', { style: 'currency', currency: 'BRL' });
const num = new Intl.NumberFormat('pt-BR');
const pct = new Intl.NumberFormat('pt-BR', { maximumFractionDigits: 1 });

// Intl só formata para exibição; a conta já foi feita em Big.
export const fmtBRL = (v: Big | string | number | null | undefined) => brl.format(Number(dec(v as string).toFixed(2)));
export const fmtNum = (v: number | string) => num.format(Number(v));
/** "−" tipográfico para descontos: "– R$ 103,40". */
export const fmtDesconto = (v: Big | string) => `–\u00A0${fmtBRL(v)}`;
export function fmtVariacao(v: string | null | undefined): { texto: string; sinal: 'up' | 'down' | 'flat' } | null {
  if (v === null || v === undefined) return null;
  const n = Number(v);
  if (n === 0) return { texto: '0%', sinal: 'flat' };
  return { texto: `${n > 0 ? '+' : '−'}${pct.format(Math.abs(n))}%`, sinal: n > 0 ? 'up' : 'down' };
}
export const fmtPct = (v: string | number) => `${pct.format(Number(v))}%`;
