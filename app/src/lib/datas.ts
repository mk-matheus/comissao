import { format, parseISO, isAfter, startOfDay, subDays } from 'date-fns';

// Datas de calendário viajam como YYYY-MM-DD; parseISO lê como data local (sem fuso).
export const hojeISO = () => format(new Date(), 'yyyy-MM-dd');
export const ontemISO = () => format(subDays(new Date(), 1), 'yyyy-MM-dd');
export const fmtDM = (iso: string) => format(parseISO(iso), 'dd/MM');
export const fmtDMY = (iso: string) => format(parseISO(iso), 'dd/MM/yyyy');
export const periodo = (inicio: string, fim: string) => `${fmtDM(inicio)} a ${fmtDM(fim)}`;
/** O ciclo ainda não terminou se a data final é hoje ou depois. */
export const cicloEmAndamento = (fim: string) => !isAfter(startOfDay(new Date()), parseISO(fim));
