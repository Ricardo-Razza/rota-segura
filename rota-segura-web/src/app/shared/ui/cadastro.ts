import {
  ChangeDetectionStrategy,
  Component,
  computed,
  inject,
  input,
  signal,
  viewChild,
} from '@angular/core';
import { carga } from '../../core/api/carga';
import { CoreApi } from '../../core/api/core-api.service';
import { AuthService } from '../../core/auth/auth.service';
import { ToastService } from '../../core/toast/toast.service';
import { ChartCard } from './chart-card';
import { Gaveta } from './gaveta';

/** Registro do CORE (sempre tem id; o resto depende do recurso). */
export type Registro = { id: number } & Record<string, unknown>;

export interface CampoCadastro {
  chave: string;
  rotulo: string;
  tipo: 'texto' | 'numero' | 'hora' | 'selecao';
  obrigatorio?: boolean;
  opcoes?: { valor: string | number; rotulo: string }[];
  /** Dica curta abaixo do campo. */
  dica?: string;
  /** Valor do campo a partir do registro, quando o nome difere (ex.: turno_id vem de turno.id). */
  de?: (r: Registro) => unknown;
  /** Valor inicial num cadastro novo. */
  padrao?: string | number;
  /** O CORE não aceita null neste campo: vazio não vai no corpo. */
  semNulo?: boolean;
}

export interface ColunaCadastro {
  titulo: string;
  valor: (r: Registro) => string | number | null | undefined;
}

/** Valor do formulário pronto para o CORE: texto vazio vira null; número e seleção numérica viram número. */
export function corpoDoFormulario(
  campos: CampoCadastro[],
  valores: Record<string, string>,
): Record<string, unknown> {
  const corpo: Record<string, unknown> = {};
  for (const c of campos) {
    const bruto = (valores[c.chave] ?? '').trim();
    const numerico =
      c.tipo === 'numero' || (c.tipo === 'selecao' && typeof c.opcoes?.[0]?.valor === 'number');
    if (bruto === '' && c.semNulo) {
      continue;
    }
    corpo[c.chave] = bruto === '' ? null : numerico ? Number(bruto) : bruto;
  }
  return corpo;
}

/**
 * Cadastro simples sobre o CORE (lista com busca e páginas + gaveta de criar/editar). Usado por telas de
 * campos planos (escolas, turmas). Quem não tem a permissão de edição vê a lista sem os botões; o CORE confere
 * de novo e responde 403.
 */
@Component({
  selector: 'rs-cadastro',
  imports: [ChartCard, Gaveta],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="rs-pagina__acoes">
      @if (comBusca()) {
        <form (submit)="$event.preventDefault(); buscar(campoBusca.value)">
          <label>
            <span class="rs-somente-leitor">Buscar {{ titulo().toLocaleLowerCase('pt-BR') }}</span>
            <input
              #campoBusca
              class="rs-campo"
              type="search"
              [placeholder]="'Buscar ' + titulo().toLocaleLowerCase('pt-BR')"
            />
          </label>
          <button type="submit" class="rs-botao">Buscar</button>
        </form>
      }
      @if (podeEditar()) {
        <button type="button" class="rs-botao rs-botao--primario" (click)="abrir(null)">
          {{ rotuloNovo() }}
        </button>
      }
    </div>

    <rs-chart-card
      [titulo]="titulo()"
      [estado]="lista.estado()"
      [atualizadoEm]="lista.atualizadoEm()"
      [mensagemVazio]="'Nenhum registro em ' + titulo().toLocaleLowerCase('pt-BR') + '.'"
      (tentarDeNovo)="lista.recarregar()"
    >
      @if (lista.dados(); as l) {
        <div class="rolagem" tabindex="0" role="region" [attr.aria-label]="'Lista: ' + titulo()">
          <table>
            <thead>
              <tr>
                @for (c of colunas(); track c.titulo) {
                  <th scope="col">{{ c.titulo }}</th>
                }
                @if (podeEditar()) {
                  <th scope="col"><span class="rs-somente-leitor">Ações</span></th>
                }
              </tr>
            </thead>
            <tbody>
              @for (r of l.data; track r.id) {
                <tr>
                  @for (c of colunas(); track c.titulo) {
                    <td>{{ c.valor(r) ?? '—' }}</td>
                  }
                  @if (podeEditar()) {
                    <td class="acoes">
                      <button type="button" class="rs-botao rs-botao--pequeno" (click)="abrir(r)">
                        Editar
                      </button>
                    </td>
                  }
                </tr>
              }
            </tbody>
          </table>
        </div>
        @if (l.meta; as m) {
          @if (m.total > m.per_page) {
            <nav class="paginas" [attr.aria-label]="'Páginas: ' + titulo()">
              <button
                type="button"
                class="rs-botao rs-botao--pequeno"
                [disabled]="m.page <= 1"
                (click)="pagina.set(m.page - 1)"
              >
                Anterior
              </button>
              <span>Página {{ m.page }} · {{ m.total }} registros</span>
              <button
                type="button"
                class="rs-botao rs-botao--pequeno"
                [disabled]="m.page * m.per_page >= m.total"
                (click)="pagina.set(m.page + 1)"
              >
                Próxima
              </button>
            </nav>
          }
        }
      }
    </rs-chart-card>

    <rs-gaveta [titulo]="editando() ? 'Editar' : rotuloNovo()" (enviar)="salvar()">
      @for (c of campos(); track c.chave) {
        <label>
          {{ c.rotulo }}{{ c.obrigatorio ? '' : ' (opcional)' }}
          @if (c.tipo === 'selecao') {
            <select
              class="rs-campo"
              [required]="!!c.obrigatorio"
              (change)="mudar(c.chave, $any($event.target).value)"
            >
              <option value="" [selected]="!valores()[c.chave]">Escolha…</option>
              @for (o of c.opcoes ?? []; track o.valor) {
                <option [value]="o.valor" [selected]="valores()[c.chave] === '' + o.valor">
                  {{ o.rotulo }}
                </option>
              }
            </select>
          } @else {
            <input
              class="rs-campo"
              [type]="c.tipo === 'numero' ? 'number' : c.tipo === 'hora' ? 'time' : 'text'"
              [attr.step]="c.tipo === 'numero' ? 'any' : null"
              [required]="!!c.obrigatorio"
              [value]="valores()[c.chave] ?? ''"
              (input)="mudar(c.chave, $any($event.target).value)"
            />
          }
          @if (c.dica) {
            <span class="rs-nota">{{ c.dica }}</span>
          }
        </label>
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
    :host {
      display: flex;
      flex-direction: column;
      gap: 12px;
    }
    form {
      display: flex;
      gap: 8px;
    }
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
      text-align: right;
    }
    .paginas {
      display: flex;
      gap: 12px;
      align-items: center;
      justify-content: flex-end;
      padding-top: 10px;
    }
  `,
})
export class Cadastro {
  /** Ex.: "Escolas". */
  readonly titulo = input.required<string>();
  readonly rotuloNovo = input.required<string>();
  /** Caminho da lista e do POST (ex.: `escolas`, `escolas/3/turmas`); nulo = ainda sem contexto. */
  readonly recurso = input.required<string | null>();
  /** Caminho do PATCH de um registro (ex.: `escolas/7`, `turmas/7`). */
  readonly recursoDe = input.required<(id: number) => string>();
  readonly colunas = input.required<ColunaCadastro[]>();
  readonly campos = input.required<CampoCadastro[]>();
  /** Permissão do CORE que libera criar e editar. */
  readonly permissaoEdicao = input.required<string>();
  readonly comBusca = input(true);
  /** Filtros fixos da lista (ex.: `ano_letivo`). */
  readonly filtros = input<Record<string, string | number>>({});

  private readonly api = inject(CoreApi);
  private readonly auth = inject(AuthService);
  private readonly toast = inject(ToastService);
  protected readonly gaveta = viewChild.required(Gaveta);

  protected readonly busca = signal('');
  protected readonly pagina = signal(1);
  protected readonly editando = signal<Registro | null>(null);
  protected readonly valores = signal<Record<string, string>>({});
  protected readonly erro = signal<string | null>(null);
  protected readonly salvando = signal(false);
  protected readonly podeEditar = computed(() => this.auth.pode(this.permissaoEdicao()));

  protected readonly lista = carga(
    () => {
      const recurso = this.recurso();
      return recurso === null
        ? null
        : this.api.listar<Registro>(recurso, {
            ...this.filtros(),
            page: this.pagina(),
            ...(this.busca() ? { busca: this.busca() } : {}),
          });
    },
    { vazio: (l) => l.data.length === 0 },
  );

  protected buscar(termo: string): void {
    this.busca.set(termo.trim());
    this.pagina.set(1);
  }

  protected abrir(registro: Registro | null): void {
    const valores: Record<string, string> = {};
    for (const c of this.campos()) {
      const v = registro ? (c.de ? c.de(registro) : registro[c.chave]) : c.padrao;
      valores[c.chave] =
        v === null || v === undefined ? '' : String(v).slice(0, c.tipo === 'hora' ? 5 : undefined);
    }
    this.editando.set(registro);
    this.valores.set(valores);
    this.erro.set(null);
    this.gaveta().abrir();
  }

  protected mudar(chave: string, valor: string): void {
    this.valores.update((v) => ({ ...v, [chave]: valor }));
  }

  protected salvar(): void {
    const faltando = this.campos().find(
      (c) => c.obrigatorio && !(this.valores()[c.chave] ?? '').trim(),
    );
    this.erro.set(faltando ? `Preencha: ${faltando.rotulo}.` : null);
    const recurso = this.recurso();
    if (faltando || recurso === null) {
      return;
    }
    const corpo = corpoDoFormulario(this.campos(), this.valores());
    const registro = this.editando();
    this.salvando.set(true);
    (registro
      ? this.api.alterar<Registro>(this.recursoDe()(registro.id), corpo)
      : this.api.criar<Registro>(recurso, corpo)
    ).subscribe({
      next: () => {
        this.salvando.set(false);
        this.gaveta().fechar();
        this.toast.mostrar(registro ? 'Alteração salva.' : 'Cadastro feito.', 'sucesso');
        this.lista.recarregar(true);
      },
      // A mensagem do CORE (422 com os campos) vem no toast do interceptor.
      error: () => this.salvando.set(false),
    });
  }
}
