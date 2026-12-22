import { JornadaDoDia } from '../../core/api/modelos';
import { isoLocal } from '../../shared/formato';

/** Janelas de até 31 dias (limite do endpoint de histórico) cobrindo o período, da mais recente para trás. */
export function janelasDeHistorico(
  fim: Date,
  diasCorridos: number,
  maximo = 31,
): { inicio: string; fim: string }[] {
  const janelas: { inicio: string; fim: string }[] = [];
  const limite = new Date(fim.getFullYear(), fim.getMonth(), fim.getDate() - diasCorridos + 1);
  let cursorFim = new Date(fim.getFullYear(), fim.getMonth(), fim.getDate());
  while (cursorFim >= limite) {
    const inicio = new Date(
      cursorFim.getFullYear(),
      cursorFim.getMonth(),
      cursorFim.getDate() - maximo + 1,
    );
    const inicioReal = inicio < limite ? limite : inicio;
    janelas.push({ inicio: isoLocal(inicioReal), fim: isoLocal(cursorFim) });
    cursorFim = new Date(inicioReal.getFullYear(), inicioReal.getMonth(), inicioReal.getDate() - 1);
  }
  return janelas;
}

/** Une as janelas, sem repetir dia, e fica com os N dias letivos mais recentes (ordem cronológica). */
export function ultimosDias(jornadas: JornadaDoDia[], quantidade: number): JornadaDoDia[] {
  const porDia = new Map<string, JornadaDoDia>();
  for (const j of jornadas) {
    porDia.set(j.data, j);
  }
  return [...porDia.values()].sort((a, b) => a.data.localeCompare(b.data)).slice(-quantidade);
}

export interface Risco {
  nivel: 'baixo' | 'medio' | 'alto';
  faltasSeguidas: number;
  frequenciaRecente: number | null;
  frequenciaAnterior: number | null;
  motivos: string[];
}

/** O que o risco lê de cada dia: a data e se o aluno esteve na escola. */
export type DiaDoRisco = Pick<JornadaDoDia, 'data' | 'estado'>;

function frequencia(dias: DiaDoRisco[]): number | null {
  if (dias.length === 0) {
    return null;
  }
  const presentes = dias.filter((d) => d.estado === 'NA_ESCOLA').length;
  return Math.round((presentes / dias.length) * 1000) / 10;
}

/**
 * Frequência mínima da LDB, em %: 75 no fundamental e médio (art. 24, VI) e 60 na pré-escola (art. 31, IV).
 * O cadastro não informa a etapa: a pré-escola é reconhecida pelo nome do ano escolar; na dúvida, vale 75.
 */
export function frequenciaMinima(anoEscolar: string | null | undefined): number {
  const ano = (anoEscolar ?? '')
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .toLowerCase();
  return /\bpre\b|pre-?escola|infantil|jardim/.test(ano) ? 60 : 75;
}

/** Parte das faltas permitidas que, passada, leva a escola a avisar o Conselho Tutelar (LDB, art. 12, VIII). */
const PARTE_DAS_FALTAS_PARA_AVISO = 0.3;

const pct = (n: number) => `${n.toLocaleString('pt-BR')}%`;

/**
 * Alerta antecipado a partir do histórico (cronológico), não o cálculo oficial do ano. Vale o sinal mais grave:
 * frequência das últimas 20 aulas contra os limites da LDB, faltas seguidas mais recentes e queda contra as 20
 * aulas anteriores. Hoje (ainda em curso) não conta.
 */
export function avaliarRisco(historico: DiaDoRisco[], hoje: string, minimo = 75): Risco {
  const encerrados = historico.filter((d) => d.data < hoje);
  let faltasSeguidas = 0;
  for (let i = encerrados.length - 1; i >= 0 && encerrados[i].estado !== 'NA_ESCOLA'; i--) {
    faltasSeguidas++;
  }
  const recente = frequencia(encerrados.slice(-20));
  const anterior = frequencia(encerrados.slice(-40, -20));
  const motivos: string[] = [];
  let alto = faltasSeguidas >= 5;
  if (faltasSeguidas >= 3) {
    motivos.push(`${faltasSeguidas} faltas seguidas`);
  }
  if (recente !== null && anterior !== null && anterior - recente >= 15) {
    motivos.push(`frequência caiu de ${pct(anterior)} para ${pct(recente)}`);
  }
  const atencao = 100 - (100 - minimo) * PARTE_DAS_FALTAS_PARA_AVISO;
  if (recente !== null && recente < minimo) {
    alto = true;
    motivos.push(`frequência recente de ${pct(recente)} (mínimo: ${pct(minimo)})`);
  } else if (recente !== null && recente < atencao) {
    motivos.push(`frequência recente de ${pct(recente)} (atenção abaixo de ${pct(atencao)})`);
  }
  return {
    nivel: alto ? 'alto' : motivos.length ? 'medio' : 'baixo',
    faltasSeguidas,
    frequenciaRecente: recente,
    frequenciaAnterior: anterior,
    motivos,
  };
}
