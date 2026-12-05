import {
  ChangeDetectionStrategy,
  Component,
  computed,
  inject,
  signal,
  viewChild,
} from '@angular/core';
import { carga } from '../../core/api/carga';
import { CoreApi } from '../../core/api/core-api.service';
import { AuthService } from '../../core/auth/auth.service';
import { ToastService } from '../../core/toast/toast.service';
import { ChartCard } from '../../shared/ui/chart-card';
import { Gaveta } from '../../shared/ui/gaveta';
import { TURNOS } from './escolas-turmas';

export interface DiaCalendario {
  id: number;
  dia: string;
  turno: { id: number; nome: string };
  tipo: TipoDia;
  cobra_presenca: boolean;
  descricao: string | null;
  horario_inicio: string | null;
  horario_fim: string | null;
}

export type TipoDia = 'letivo' | 'feriado' | 'recesso' | 'sabado_letivo' | 'evento' | 'suspenso';

export const TIPOS_DIA: { valor: TipoDia; rotulo: string }[] = [
  { valor: 'letivo', rotulo: 'Letivo' },
  { valor: 'sabado_letivo', rotulo: 'Sábado letivo' },
  { valor: 'feriado', rotulo: 'Feriado' },
  { valor: 'recesso', rotulo: 'Recesso' },
  { valor: 'evento', rotulo: 'Evento' },
  { valor: 'suspenso', rotulo: 'Aulas suspensas' },
];

const DIAS_SEMANA = [
  { valor: 1, rotulo: 'seg' },
  { valor: 2, rotulo: 'ter' },
  { valor: 3, rotulo: 'qua' },
  { valor: 4, rotulo: 'qui' },
  { valor: 5, rotulo: 'sex' },
  { valor: 6, rotulo: 'sáb' },
];

type Formulario = 'gerar' | 'dia' | 'horario';

/** Primeiro e último dia do mês de uma data `aaaa-mm-dd`. */
export function mesDe(data: string): { inicio: string; fim: string } {
  const [a, m] = data.split('-').map(Number);
  const ultimo = new Date(Date.UTC(a, m, 0)).getUTCDate();
  const mm = String(m).padStart(2, '0');
  return { inicio: `${a}-${mm}-01`, fim: `${a}-${mm}-${String(ultimo).padStart(2, '0')}` };
}

function hoje(): string {
  const d = new Date();
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
}

const nulo = (v: string) => (v.trim() === '' ? null : v.trim());

/** Calendário escolar (Plane #50): gerar o ano, incluir e ajustar dias, horário de exceção. */
@Component({
  selector: 'rs-calendario',
  imports: [ChartCard, Gaveta],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="rs-pagina">
      <div class="rs-pagina__topo">
        <h1>Calendário escolar</h1>
      </div>

      <div class="rs-pagina__acoes">
        <label>
          Escola
          <select class="rs-campo" (change)="escola.set(+$any($event.target).value || null)">
            <option value="">Escolha…</option>
            @for (e of escolas.dados()?.data ?? []; track e.id) {
              <option [value]="e.id">{{ e.nome }}</option>
            }
          </select>
        </label>
        <label>
          Mês
          <input
            class="rs-campo"
            type="month"
            [value]="mes().slice(0, 7)"
            (change)="mudarMes($any($event.target).value)"
          />
        </label>
        <label>
          Turno
          <select class="rs-campo" (change)="turno.set(+$any($event.target).value || null)">
            <option value="">Todos</option>
            @for (t of turnos; track t.valor) {
              @if (t.valor !== 4) {
                <option [value]="t.valor">{{ t.rotulo }}</option>
              }
            }
          </select>
        </label>
        @if (podeEditar() && escola()) {
          <button type="button" class="rs-botao rs-botao--primario" (click)="abrir('gerar')">
            Gerar ano letivo
          </button>
          <button type="button" class="rs-botao" (click)="abrir('dia')">Incluir dia</button>
          <button type="button" class="rs-botao" (click)="abrir('horario')">
            Horário de exceção
          </button>
        }
      </div>

      @if (escola()) {
        <rs-chart-card
          titulo="Dias do mês"
          [estado]="dias.estado()"
          [atualizadoEm]="dias.atualizadoEm()"
          mensagemVazio="Nenhum dia neste mês. Gere o ano letivo ou inclua os dias."
          (tentarDeNovo)="dias.recarregar()"
        >
          <div class="rolagem" tabindex="0" role="region" aria-label="Dias do calendário">
            <table>
              <thead>
                <tr>
                  <th scope="col">Dia</th>
                  <th scope="col">Turno</th>
                  <th scope="col">Tipo</th>
                  <th scope="col">Cobra presença</th>
                  <th scope="col">Horário</th>
                  <th scope="col">Descrição</th>
                  @if (podeEditar()) {
                    <th scope="col"><span class="rs-somente-leitor">Ações</span></th>
                  }
                </tr>
              </thead>
              <tbody>
                @for (d of dias.dados()?.data ?? []; track d.id) {
                  <tr>
                    <td>{{ dataCurta(d.dia) }}</td>
                    <td>{{ rotuloTurno(d.turno.id) }}</td>
                    <td>{{ rotuloTipo(d.tipo) }}</td>
                    <td>{{ d.cobra_presenca ? 'Sim' : 'Não' }}</td>
                    <td>
                      {{
                        d.horario_inicio
                          ? d.horario_inicio.slice(0, 5) + '–' + (d.horario_fim ?? '').slice(0, 5)
                          : 'da turma'
                      }}
                    </td>
                    <td>{{ d.descricao ?? '—' }}</td>
                    @if (podeEditar()) {
                      <td class="acoes">
                        <button
                          type="button"
                          class="rs-botao rs-botao--pequeno"
                          (click)="ajustar(d)"
                        >
                          Ajustar
                        </button>
                        <button
                          type="button"
                          class="rs-botao rs-botao--pequeno rs-botao--perigo"
                          (click)="excluir(d)"
                        >
                          Excluir
                        </button>
                      </td>
                    }
                  </tr>
                }
              </tbody>
            </table>
          </div>
        </rs-chart-card>
      } @else {
        <p class="rs-nota">Escolha uma escola para ver o calendário.</p>
      }
    </div>

    <rs-gaveta [titulo]="tituloForm()" (enviar)="salvar()">
      @switch (formulario()) {
        @case ('gerar') {
          <label
            >Início
            <input
              class="rs-campo"
              type="date"
              required
              [value]="f()['inicio']"
              (input)="campo('inicio', $event)"
          /></label>
          <label
            >Fim
            <input
              class="rs-campo"
              type="date"
              required
              [value]="f()['fim']"
              (input)="campo('fim', $event)"
          /></label>
          <fieldset>
            <legend>Turnos</legend>
            @for (t of turnos; track t.valor) {
              <label class="linha">
                <input
                  type="checkbox"
                  [checked]="turnosEscolhidos().includes(t.valor)"
                  (change)="alternarTurno(t.valor)"
                />
                {{ t.rotulo }}
              </label>
            }
          </fieldset>
          <label class="linha">
            <input
              type="checkbox"
              [checked]="marcarFeriados()"
              (change)="marcarFeriados.set(!marcarFeriados())"
            />
            Marcar os feriados nacionais
          </label>
          <p class="rs-nota">
            Dias de segunda a sexta do período viram letivos. Dias já existentes não mudam.
          </p>
        }
        @case ('dia') {
          <label
            >Dia
            <input
              class="rs-campo"
              type="date"
              required
              [value]="f()['dia']"
              (input)="campo('dia', $event)"
          /></label>
          <label>
            Turno
            <select class="rs-campo" required (change)="campo('turno_id', $event)">
              <option value="">Escolha…</option>
              @for (t of turnos; track t.valor) {
                @if (t.valor !== 4) {
                  <option [value]="t.valor" [selected]="f()['turno_id'] === '' + t.valor">
                    {{ t.rotulo }}
                  </option>
                }
              }
            </select>
          </label>
          <label>
            Tipo
            <select class="rs-campo" (change)="campo('tipo', $event)">
              @for (t of tipos; track t.valor) {
                <option [value]="t.valor" [selected]="f()['tipo'] === t.valor">
                  {{ t.rotulo }}
                </option>
              }
            </select>
          </label>
          <label
            >Descrição (opcional)
            <input class="rs-campo" [value]="f()['descricao']" (input)="campo('descricao', $event)"
          /></label>
          <label
            >Entrada (opcional)
            <input
              class="rs-campo"
              type="time"
              [value]="f()['horario_inicio']"
              (input)="campo('horario_inicio', $event)"
          /></label>
          <label
            >Saída (opcional)
            <input
              class="rs-campo"
              type="time"
              [value]="f()['horario_fim']"
              (input)="campo('horario_fim', $event)"
          /></label>
          <p class="rs-nota">Sem horário, vale o horário da turma.</p>
        }
        @case ('horario') {
          <label
            >Início
            <input
              class="rs-campo"
              type="date"
              required
              [value]="f()['inicio']"
              (input)="campo('inicio', $event)"
          /></label>
          <label
            >Fim
            <input
              class="rs-campo"
              type="date"
              required
              [value]="f()['fim']"
              (input)="campo('fim', $event)"
          /></label>
          <label>
            Turno
            <select class="rs-campo" required (change)="campo('turno_id', $event)">
              <option value="">Escolha…</option>
              @for (t of turnos; track t.valor) {
                @if (t.valor !== 4) {
                  <option [value]="t.valor">{{ t.rotulo }}</option>
                }
              }
            </select>
          </label>
          <fieldset>
            <legend>Dias da semana (nenhum = todos)</legend>
            @for (d of diasSemana; track d.valor) {
              <label class="linha">
                <input
                  type="checkbox"
                  [checked]="diasEscolhidos().includes(d.valor)"
                  (change)="alternarDia(d.valor)"
                />
                {{ d.rotulo }}
              </label>
            }
          </fieldset>
          <label
            >Entrada
            <input
              class="rs-campo"
              type="time"
              [value]="f()['horario_inicio']"
              (input)="campo('horario_inicio', $event)"
          /></label>
          <label
            >Saída
            <input
              class="rs-campo"
              type="time"
              [value]="f()['horario_fim']"
              (input)="campo('horario_fim', $event)"
          /></label>
          <p class="rs-nota">Só muda dias já gerados. Sem horário, volta a valer o da turma.</p>
        }
      }
      @if (erro(); as e) {
        <p class="rs-aviso" role="alert">{{ e }}</p>
      }
      <div class="acoes">
        <button type="button" class="rs-botao" (click)="gaveta().fechar()">Cancelar</button>
        <button type="submit" class="rs-botao rs-botao--primario" [disabled]="salvando()">
          Salvar
        </button>
      </div>
    </rs-gaveta>
  `,
  styles: `
    .rolagem {
      overflow-x: auto;
    }
    table {
      width: 100%;
      border-collapse: collapse;
    }
    th,
    td {
      padding: 8px 10px;
      text-align: left;
      border-bottom: 1px solid var(--borda);
    }
    td.acoes {
      display: flex;
      gap: 6px;
      justify-content: flex-end;
    }
    label.linha {
      flex-direction: row !important;
      align-items: center;
      gap: 6px;
    }
    fieldset {
      border: 1px solid var(--borda);
      border-radius: var(--raio-sm);
      display: flex;
      flex-wrap: wrap;
      gap: 10px;
    }
  `,
})
export class Calendario {
  private readonly api = inject(CoreApi);
  private readonly auth = inject(AuthService);
  private readonly toast = inject(ToastService);
  protected readonly gaveta = viewChild.required(Gaveta);

  protected readonly turnos = TURNOS;
  protected readonly tipos = TIPOS_DIA;
  protected readonly diasSemana = DIAS_SEMANA;
  protected readonly podeEditar = computed(() => this.auth.pode('escolas.editar'));

  protected readonly escola = signal<number | null>(null);
  protected readonly mes = signal(hoje());
  protected readonly turno = signal<number | null>(null);

  protected readonly formulario = signal<Formulario>('dia');
  protected readonly ajustando = signal<DiaCalendario | null>(null);
  protected readonly f = signal<Record<string, string>>({});
  protected readonly turnosEscolhidos = signal<number[]>([1, 2]);
  protected readonly diasEscolhidos = signal<number[]>([]);
  protected readonly marcarFeriados = signal(true);
  protected readonly erro = signal<string | null>(null);
  protected readonly salvando = signal(false);

  protected readonly escolas = carga(() =>
    this.api.listar<{ id: number; nome: string }>('escolas', { per_page: 100 }),
  );
  protected readonly dias = carga(
    () => {
      const escola = this.escola();
      if (escola === null) {
        return null;
      }
      const { inicio, fim } = mesDe(this.mes());
      return this.api.listar<DiaCalendario>(`escolas/${escola}/calendario`, {
        inicio,
        fim,
        ...(this.turno() ? { turno_id: this.turno()! } : {}),
      });
    },
    { vazio: (l) => l.data.length === 0 },
  );

  protected readonly tituloForm = computed(() =>
    this.formulario() === 'gerar'
      ? 'Gerar ano letivo'
      : this.formulario() === 'horario'
        ? 'Horário de exceção'
        : this.ajustando()
          ? 'Ajustar dia'
          : 'Incluir dia',
  );

  protected mudarMes(valor: string): void {
    if (valor) {
      this.mes.set(`${valor}-01`);
    }
  }

  protected rotuloTurno(id: number): string {
    return TURNOS.find((t) => t.valor === id)?.rotulo ?? String(id);
  }

  protected rotuloTipo(tipo: string): string {
    return TIPOS_DIA.find((t) => t.valor === tipo)?.rotulo ?? tipo;
  }

  protected dataCurta(dia: string): string {
    const [a, m, d] = dia.slice(0, 10).split('-').map(Number);
    return new Date(a, m - 1, d).toLocaleDateString('pt-BR', {
      weekday: 'short',
      day: '2-digit',
      month: '2-digit',
    });
  }

  protected campo(chave: string, evento: Event): void {
    const valor = (evento.target as HTMLInputElement).value;
    this.f.update((f) => ({ ...f, [chave]: valor }));
  }

  protected alternarTurno(t: number): void {
    this.turnosEscolhidos.update((l) => (l.includes(t) ? l.filter((x) => x !== t) : [...l, t]));
  }

  protected alternarDia(d: number): void {
    this.diasEscolhidos.update((l) => (l.includes(d) ? l.filter((x) => x !== d) : [...l, d]));
  }

  protected abrir(formulario: Formulario): void {
    const ano = this.mes().slice(0, 4);
    this.formulario.set(formulario);
    this.ajustando.set(null);
    this.f.set(
      formulario === 'gerar'
        ? { inicio: `${ano}-02-01`, fim: `${ano}-12-20` }
        : formulario === 'dia'
          ? {
              dia: '',
              turno_id: '',
              tipo: 'sabado_letivo',
              descricao: '',
              horario_inicio: '',
              horario_fim: '',
            }
          : { inicio: '', fim: '', turno_id: '', horario_inicio: '', horario_fim: '' },
    );
    this.diasEscolhidos.set([]);
    this.erro.set(null);
    this.gaveta().abrir();
  }

  protected ajustar(d: DiaCalendario): void {
    this.abrir('dia');
    this.ajustando.set(d);
    this.f.set({
      dia: d.dia.slice(0, 10),
      turno_id: String(d.turno.id),
      tipo: d.tipo,
      descricao: d.descricao ?? '',
      horario_inicio: (d.horario_inicio ?? '').slice(0, 5),
      horario_fim: (d.horario_fim ?? '').slice(0, 5),
    });
  }

  protected excluir(d: DiaCalendario): void {
    if (
      !confirm(
        `Excluir ${this.dataCurta(d.dia)} (${this.rotuloTurno(d.turno.id)})? A escola não cobra presença nele.`,
      )
    ) {
      return;
    }
    this.api.remover(`calendario/${d.id}`).subscribe(() => {
      this.toast.mostrar('Dia excluído do calendário.', 'sucesso');
      this.dias.recarregar(true);
    });
  }

  protected salvar(): void {
    const escola = this.escola();
    const f = this.f();
    const obrigatorios =
      this.formulario() === 'gerar'
        ? ['inicio', 'fim']
        : this.formulario() === 'dia'
          ? ['dia', 'turno_id']
          : ['inicio', 'fim', 'turno_id'];
    const faltando = obrigatorios.find((c) => !f[c]);
    this.erro.set(faltando ? 'Preencha as datas e o turno.' : null);
    if (faltando || escola === null) {
      return;
    }
    let pedido;
    if (this.formulario() === 'gerar') {
      pedido = this.api.acao(`escolas/${escola}/calendario/gerar`, {
        inicio: f['inicio'],
        fim: f['fim'],
        turnos: this.turnosEscolhidos(),
        marcar_feriados: this.marcarFeriados(),
      });
    } else if (this.formulario() === 'horario') {
      pedido = this.api.acao(`escolas/${escola}/calendario/horario`, {
        inicio: f['inicio'],
        fim: f['fim'],
        turno_id: Number(f['turno_id']),
        horario_inicio: nulo(f['horario_inicio']),
        horario_fim: nulo(f['horario_fim']),
        ...(this.diasEscolhidos().length ? { dias_semana: this.diasEscolhidos() } : {}),
      });
    } else {
      const corpo = {
        dia: f['dia'],
        turno_id: Number(f['turno_id']),
        tipo: f['tipo'],
        descricao: nulo(f['descricao']),
        horario_inicio: nulo(f['horario_inicio']),
        horario_fim: nulo(f['horario_fim']),
      };
      const ajustando = this.ajustando();
      pedido = ajustando
        ? this.api.alterar(`calendario/${ajustando.id}`, corpo)
        : this.api.criar(`escolas/${escola}/calendario`, corpo);
    }
    this.salvando.set(true);
    pedido.subscribe({
      next: () => {
        this.salvando.set(false);
        this.gaveta().fechar();
        this.toast.mostrar('Calendário atualizado.', 'sucesso');
        this.dias.recarregar(true);
      },
      error: () => this.salvando.set(false),
    });
  }
}
