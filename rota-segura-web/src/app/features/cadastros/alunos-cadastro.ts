import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  computed,
  effect,
  inject,
  signal,
  viewChild,
} from '@angular/core';
import { Observable, forkJoin } from 'rxjs';
import { carga, cargaPorChave } from '../../core/api/carga';
import { CoreApi } from '../../core/api/core-api.service';
import { AuthService } from '../../core/auth/auth.service';
import { ToastService } from '../../core/toast/toast.service';
import { ChartCard } from '../../shared/ui/chart-card';
import { Gaveta } from '../../shared/ui/gaveta';

interface TurmaResumo {
  id: number;
  escola?: { id: number; nome: string };
  serie: string | null;
  descricao: string | null;
  turno: { id: number; nome: string } | null;
  ano_letivo: number | null;
}

export interface MatriculaCore {
  id: number;
  turma: TurmaResumo | null;
  data_inicio: string | null;
  data_fim: string | null;
  vigente: boolean;
}

export interface VinculoCore {
  responsavel_id: number;
  nome: string;
  parentesco: string | null;
  principal: boolean;
  autorizado_retirar: boolean;
  tem_telefone: boolean;
  cpf?: string | null;
  telefone?: string | null;
  email?: string | null;
}

export interface AlunoCadastro {
  id: number;
  nome: string;
  situacao: 'ativo' | 'inativo';
  identificador: string | null;
  tem_foto: boolean;
  cpf?: string | null;
  data_nascimento?: string | null;
  foto_url?: string | null;
  matricula_vigente: MatriculaCore | null;
  matriculas?: MatriculaCore[];
  responsaveis?: VinculoCore[];
}

type Formulario = 'aluno' | 'matricula' | 'encerrar' | 'responsavel';

/** "5º ANO 51 · matutino · Escola X". */
export function rotuloTurma(t: TurmaResumo | null | undefined): string {
  if (!t) {
    return '—';
  }
  const partes = [[t.serie, t.descricao].filter(Boolean).join(' '), t.turno?.nome, t.escola?.nome];
  return partes.filter(Boolean).join(' · ');
}

const nulo = (v: string | undefined) => (v === undefined || v.trim() === '' ? null : v.trim());

/** Cadastro de alunos (Plane #50): dados, foto, matrículas com vigência e responsáveis. */
@Component({
  selector: 'rs-alunos-cadastro',
  imports: [ChartCard, Gaveta],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="rs-pagina">
      <div class="rs-pagina__topo">
        <h1>Cadastro de alunos</h1>
      </div>

      <form class="rs-pagina__acoes" (submit)="$event.preventDefault(); buscar(campoBusca.value)">
        <label>
          <span class="rs-somente-leitor">Buscar por nome, CPF ou identificador</span>
          <input
            #campoBusca
            class="rs-campo"
            type="search"
            placeholder="Nome, CPF ou identificador"
          />
        </label>
        <label>
          <span class="rs-somente-leitor">Situação</span>
          <select
            class="rs-campo"
            aria-label="Situação"
            (change)="situacao.set($any($event.target).value); pagina.set(1)"
          >
            <option value="ativo">Ativos</option>
            <option value="inativo">Inativos</option>
          </select>
        </label>
        <button type="submit" class="rs-botao">Buscar</button>
        @if (podeEditar()) {
          <button type="button" class="rs-botao rs-botao--primario" (click)="abrirAluno(null)">
            Novo aluno
          </button>
        }
      </form>

      <rs-chart-card
        titulo="Alunos"
        [estado]="lista.estado()"
        [atualizadoEm]="lista.atualizadoEm()"
        mensagemVazio="Nenhum aluno encontrado."
        (tentarDeNovo)="lista.recarregar()"
      >
        @if (lista.dados(); as l) {
          <div class="rolagem" tabindex="0" role="region" aria-label="Lista de alunos">
            <table>
              <thead>
                <tr>
                  <th scope="col">Nome</th>
                  <th scope="col">Turma vigente</th>
                  <th scope="col">Foto</th>
                  <th scope="col"><span class="rs-somente-leitor">Ações</span></th>
                </tr>
              </thead>
              <tbody>
                @for (a of l.data; track a.id) {
                  <tr [class.escolhido]="a.id === escolhido()">
                    <td>{{ a.nome }}</td>
                    <td>{{ rotuloTurma(a.matricula_vigente?.turma) }}</td>
                    <td>{{ a.tem_foto ? 'Sim' : 'Sem foto' }}</td>
                    <td class="acoes">
                      <button
                        type="button"
                        class="rs-botao rs-botao--pequeno"
                        [attr.aria-expanded]="a.id === escolhido()"
                        [attr.aria-controls]="'ficha-aluno-' + a.id"
                        (click)="alternarFicha(a.id)"
                      >
                        {{ a.id === escolhido() ? 'Fechar' : 'Abrir' }}
                      </button>
                    </td>
                  </tr>
                  @if (a.id === escolhido()) {
                    <tr class="ficha">
                      <td colspan="4">
                        <div class="ramo" [id]="'ficha-aluno-' + a.id">
                          <rs-chart-card
                            [titulo]="detalhe.dados()?.nome ?? 'Aluno'"
                            [estado]="detalhe.estado()"
                            (tentarDeNovo)="detalhe.recarregar()"
                          >
                            @if (detalhe.dados(); as a) {
                              <div class="detalhe">
                                <section>
                                  <h3>Dados</h3>
                                  <div class="foto">
                                    @if (fotoLocal()) {
                                      <img
                                        [src]="fotoLocal()"
                                        alt="Foto de cadastro do aluno"
                                        width="96"
                                        height="96"
                                      />
                                    } @else {
                                      <span class="rs-nota">{{
                                        a.tem_foto ? 'Foto restrita' : 'Sem foto'
                                      }}</span>
                                    }
                                    @if (podeEditar()) {
                                      <label class="rs-botao rs-botao--pequeno">
                                        Enviar foto
                                        <input
                                          class="rs-somente-leitor"
                                          type="file"
                                          accept="image/jpeg,image/png"
                                          (change)="enviarFoto(a, $event)"
                                        />
                                      </label>
                                    }
                                  </div>
                                  <dl>
                                    <dt>Situação</dt>
                                    <dd>{{ a.situacao === 'ativo' ? 'Ativo' : 'Inativo' }}</dd>
                                    <dt>Identificador</dt>
                                    <dd>{{ a.identificador ?? '—' }}</dd>
                                    <dt>Nascimento</dt>
                                    <dd>
                                      {{ a.data_nascimento ? dataBr(a.data_nascimento) : '—' }}
                                    </dd>
                                    <dt>CPF</dt>
                                    <dd>{{ a.cpf ?? '—' }}</dd>
                                  </dl>
                                  @if (podeEditar()) {
                                    <div class="botoes">
                                      <button
                                        type="button"
                                        class="rs-botao rs-botao--pequeno"
                                        (click)="abrirAluno(a)"
                                      >
                                        Editar dados
                                      </button>
                                      <button
                                        type="button"
                                        class="rs-botao rs-botao--pequeno"
                                        [class.rs-botao--perigo]="a.situacao === 'ativo'"
                                        (click)="alternarSituacao(a)"
                                      >
                                        {{ a.situacao === 'ativo' ? 'Inativar' : 'Reativar' }}
                                      </button>
                                    </div>
                                  }
                                </section>

                                <section>
                                  <h3>Matrículas</h3>
                                  <ul class="rs-lista">
                                    @for (m of a.matriculas ?? []; track m.id) {
                                      <li>
                                        <span>
                                          {{ rotuloTurma(m.turma) }}
                                          <span class="rs-nota">
                                            desde {{ m.data_inicio ? dataBr(m.data_inicio) : '—' }}
                                            @if (m.data_fim) {
                                              até {{ dataBr(m.data_fim) }}
                                            }
                                            {{ m.vigente ? '· vigente' : '' }}
                                          </span>
                                        </span>
                                        @if (podeEditar() && !m.data_fim) {
                                          <button
                                            type="button"
                                            class="rs-botao rs-botao--pequeno"
                                            (click)="abrirEncerrar(m)"
                                          >
                                            Encerrar
                                          </button>
                                        }
                                      </li>
                                    } @empty {
                                      <li class="rs-nota">Sem matrícula.</li>
                                    }
                                  </ul>
                                  @if (podeEditar()) {
                                    <button
                                      type="button"
                                      class="rs-botao rs-botao--pequeno"
                                      (click)="abrirMatricula()"
                                    >
                                      Matricular / trocar de turma
                                    </button>
                                  }
                                </section>

                                <section>
                                  <h3>Responsáveis</h3>
                                  <ul class="rs-lista">
                                    @for (r of a.responsaveis ?? []; track r.responsavel_id) {
                                      <li>
                                        <span>
                                          {{ r.nome }}
                                          <span class="rs-nota">
                                            {{ r.parentesco ?? '' }}
                                            {{ r.principal ? '· principal' : '' }}
                                            {{ r.autorizado_retirar ? '· pode retirar' : '' }}
                                            {{
                                              r.tem_telefone ? '' : '· sem telefone para o WhatsApp'
                                            }}
                                          </span>
                                        </span>
                                        @if (podeEditar()) {
                                          <span class="botoes">
                                            <button
                                              type="button"
                                              class="rs-botao rs-botao--pequeno"
                                              (click)="abrirResponsavel(r)"
                                            >
                                              Editar
                                            </button>
                                            <button
                                              type="button"
                                              class="rs-botao rs-botao--pequeno rs-botao--perigo"
                                              (click)="desvincular(a, r)"
                                            >
                                              Remover
                                            </button>
                                          </span>
                                        }
                                      </li>
                                    } @empty {
                                      <li class="rs-nota">Sem responsável.</li>
                                    }
                                  </ul>
                                  @if (podeEditar()) {
                                    <button
                                      type="button"
                                      class="rs-botao rs-botao--pequeno"
                                      (click)="abrirResponsavel(null)"
                                    >
                                      Vincular responsável
                                    </button>
                                  }
                                </section>
                              </div>
                            }
                          </rs-chart-card>
                        </div>
                      </td>
                    </tr>
                  }
                }
              </tbody>
            </table>
          </div>
          @if (l.meta; as m) {
            @if (m.total > m.per_page) {
              <nav class="paginas" aria-label="Páginas de alunos">
                <button
                  type="button"
                  class="rs-botao rs-botao--pequeno"
                  [disabled]="m.page <= 1"
                  (click)="pagina.set(m.page - 1)"
                >
                  Anterior
                </button>
                <span>Página {{ m.page }} · {{ m.total }} alunos</span>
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
    </div>

    <rs-gaveta [titulo]="tituloForm()" (enviar)="salvar()">
      @switch (formulario()) {
        @case ('aluno') {
          <label
            >Nome
            <input class="rs-campo" required [value]="f()['nome']" (input)="campo('nome', $event)"
          /></label>
          <label
            >CPF (opcional)
            <input
              class="rs-campo"
              inputmode="numeric"
              [value]="f()['cpf']"
              (input)="campo('cpf', $event)"
          /></label>
          <label>
            Nascimento (opcional)
            <input
              class="rs-campo"
              type="date"
              [value]="f()['data_nascimento']"
              (input)="campo('data_nascimento', $event)"
            />
          </label>
        }
        @case ('matricula') {
          <label>
            Escola
            <select
              class="rs-campo"
              required
              (change)="
                escolaDaMatricula.set(+$any($event.target).value || null); campo('turma_id', '')
              "
            >
              <option value="">Escolha…</option>
              @for (e of escolas.dados()?.data ?? []; track e.id) {
                <option [value]="e.id">{{ e.nome }}</option>
              }
            </select>
          </label>
          <label>
            Turma
            <select class="rs-campo" required (change)="campo('turma_id', $event)">
              <option value="">Escolha…</option>
              @for (t of turmas.dados()?.data ?? []; track t.id) {
                <option [value]="t.id">{{ rotuloTurma(t) }}</option>
              }
            </select>
          </label>
          <label
            >Início
            <input
              class="rs-campo"
              type="date"
              required
              [value]="f()['data_inicio']"
              (input)="campo('data_inicio', $event)"
          /></label>
          <label class="linha">
            <input
              type="checkbox"
              [checked]="f()['encerrar_anterior'] === 'sim'"
              (change)="alternar('encerrar_anterior')"
            />
            Encerrar a matrícula atual na véspera (troca de turma)
          </label>
        }
        @case ('encerrar') {
          <label
            >Último dia
            <input
              class="rs-campo"
              type="date"
              required
              [value]="f()['data_fim']"
              (input)="campo('data_fim', $event)"
          /></label>
        }
        @case ('responsavel') {
          <label
            >Nome
            <input class="rs-campo" required [value]="f()['nome']" (input)="campo('nome', $event)"
          /></label>
          <label
            >CPF (opcional)
            <input
              class="rs-campo"
              inputmode="numeric"
              [value]="f()['cpf']"
              (input)="campo('cpf', $event)"
          /></label>
          <label>
            Telefone do WhatsApp (opcional)
            <input
              class="rs-campo"
              type="tel"
              [value]="f()['telefone']"
              (input)="campo('telefone', $event)"
            />
          </label>
          <label
            >E-mail (opcional)
            <input
              class="rs-campo"
              type="email"
              [value]="f()['email']"
              (input)="campo('email', $event)"
          /></label>
          <label
            >Parentesco (opcional)
            <input
              class="rs-campo"
              [value]="f()['parentesco']"
              (input)="campo('parentesco', $event)"
          /></label>
          <label class="linha">
            <input
              type="checkbox"
              [checked]="f()['principal'] === 'sim'"
              (change)="alternar('principal')"
            />
            Responsável principal (recebe os avisos)
          </label>
          <label class="linha">
            <input
              type="checkbox"
              [checked]="f()['autorizado_retirar'] === 'sim'"
              (change)="alternar('autorizado_retirar')"
            />
            Autorizado a retirar o aluno
          </label>
          <p class="rs-nota">Com CPF, o sistema reaproveita a pessoa já cadastrada na rede.</p>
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
    tr.escolhido td {
      background: var(--vidro);
      border-bottom-color: transparent;
    }
    /* Ficha do aluno aberta logo abaixo da linha, como um ramo que se desdobra. */
    tr.ficha > td {
      padding: 0 10px 14px 18px;
      background: var(--vidro);
    }
    .ramo {
      position: relative;
      padding-left: 16px;
      border-left: 2px solid var(--marca);
      animation: desdobrar 0.22s ease-out;
      transform-origin: top;
    }
    .ramo::before {
      content: '';
      position: absolute;
      left: -2px;
      top: 0;
      width: 12px;
      height: 18px;
      border-bottom: 2px solid var(--marca);
      border-left: 2px solid var(--marca);
      border-bottom-left-radius: 8px;
    }
    @keyframes desdobrar {
      from {
        opacity: 0;
        transform: scaleY(0.92) translateY(-6px);
      }
    }
    @media (prefers-reduced-motion: reduce) {
      .ramo {
        animation: none;
      }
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
    .detalhe {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(260px, 1fr));
      gap: 20px;
    }
    h3 {
      margin: 0 0 8px;
      font-size: 14px;
    }
    .foto {
      display: flex;
      gap: 12px;
      align-items: center;
      margin-bottom: 8px;
    }
    .foto img {
      border-radius: var(--raio-sm);
      object-fit: cover;
    }
    dl {
      display: grid;
      grid-template-columns: auto 1fr;
      gap: 4px 12px;
      margin: 0 0 8px;
    }
    dt {
      color: var(--texto-suave);
    }
    dd {
      margin: 0;
    }
    .botoes {
      display: flex;
      gap: 6px;
    }
    .rs-lista li {
      display: flex;
      justify-content: space-between;
      gap: 8px;
      align-items: center;
    }
    label.linha {
      flex-direction: row !important;
      align-items: center;
      gap: 6px;
    }
  `,
})
export class AlunosCadastro {
  private readonly api = inject(CoreApi);
  private readonly auth = inject(AuthService);
  private readonly toast = inject(ToastService);
  protected readonly gaveta = viewChild.required(Gaveta);

  protected readonly rotuloTurma = rotuloTurma;
  protected readonly podeEditar = computed(() => this.auth.pode('alunos.editar'));

  protected readonly busca = signal('');
  protected readonly situacao = signal<'ativo' | 'inativo'>('ativo');
  protected readonly pagina = signal(1);
  protected readonly escolhido = signal<number | null>(null);

  /** Abre a ficha do aluno embaixo da linha; tocar de novo recolhe. */
  protected alternarFicha(id: number): void {
    this.escolhido.update((atual) => (atual === id ? null : id));
  }
  protected readonly fotoLocal = signal<string | null>(null);

  protected readonly formulario = signal<Formulario>('aluno');
  protected readonly f = signal<Record<string, string>>({});
  protected readonly editandoAluno = signal<AlunoCadastro | null>(null);
  protected readonly encerrando = signal<MatriculaCore | null>(null);
  protected readonly editandoVinculo = signal<VinculoCore | null>(null);
  protected readonly escolaDaMatricula = signal<number | null>(null);
  protected readonly erro = signal<string | null>(null);
  protected readonly salvando = signal(false);

  protected readonly lista = carga(
    () =>
      this.api.listar<AlunoCadastro>('alunos', {
        page: this.pagina(),
        situacao: this.situacao(),
        ...(this.busca() ? { busca: this.busca() } : {}),
      }),
    { vazio: (l) => l.data.length === 0 },
  );
  protected readonly detalhe = cargaPorChave(
    () => this.escolhido(),
    (id) => this.api.obter<AlunoCadastro>(`alunos/${id}`),
  );
  protected readonly escolas = carga(() =>
    this.api.listar<{ id: number; nome: string }>('escolas', { per_page: 100 }),
  );
  protected readonly turmas = carga(() => {
    const escola = this.escolaDaMatricula();
    return escola === null ? null : this.api.listar<TurmaResumo>(`escolas/${escola}/turmas`);
  });

  protected readonly tituloForm = computed(
    () =>
      ({
        aluno: this.editandoAluno() ? 'Editar aluno' : 'Novo aluno',
        matricula: 'Matricular',
        encerrar: 'Encerrar matrícula',
        responsavel: this.editandoVinculo() ? 'Editar responsável' : 'Vincular responsável',
      })[this.formulario()],
  );

  constructor() {
    let atual: string | null = null;
    const liberar = () => {
      if (atual) {
        URL.revokeObjectURL(atual);
        atual = null;
      }
    };
    inject(DestroyRef).onDestroy(liberar);
    // A foto vem por link temporário: busca a cada link novo e libera o blob anterior.
    effect((aoLimpar) => {
      const link = this.detalhe.dados()?.foto_url ?? null;
      liberar();
      this.fotoLocal.set(null);
      if (!link) {
        return;
      }
      const assinatura = this.api.foto(link).subscribe({
        next: (blob) => {
          atual = URL.createObjectURL(blob);
          this.fotoLocal.set(atual);
        },
        error: () => this.fotoLocal.set(null),
      });
      aoLimpar(() => assinatura.unsubscribe());
    });
  }

  protected dataBr(data: string): string {
    const [a, m, d] = data.slice(0, 10).split('-');
    return `${d}/${m}/${a}`;
  }

  protected buscar(termo: string): void {
    this.busca.set(termo.trim());
    this.pagina.set(1);
  }

  protected campo(chave: string, evento: Event | string): void {
    const valor = typeof evento === 'string' ? evento : (evento.target as HTMLInputElement).value;
    this.f.update((f) => ({ ...f, [chave]: valor }));
  }

  protected alternar(chave: string): void {
    this.f.update((f) => ({ ...f, [chave]: f[chave] === 'sim' ? '' : 'sim' }));
  }

  protected abrirAluno(a: AlunoCadastro | null): void {
    this.abrir('aluno', {
      nome: a?.nome ?? '',
      cpf: a?.cpf ?? '',
      data_nascimento: (a?.data_nascimento ?? '').slice(0, 10),
    });
    this.editandoAluno.set(a);
  }

  protected abrirMatricula(): void {
    this.escolaDaMatricula.set(null);
    this.abrir('matricula', { turma_id: '', data_inicio: hoje(), encerrar_anterior: 'sim' });
  }

  protected abrirEncerrar(m: MatriculaCore): void {
    this.abrir('encerrar', { data_fim: hoje() });
    this.encerrando.set(m);
  }

  protected abrirResponsavel(r: VinculoCore | null): void {
    this.abrir('responsavel', {
      nome: r?.nome ?? '',
      cpf: r?.cpf ?? '',
      telefone: r?.telefone ?? '',
      email: r?.email ?? '',
      parentesco: r?.parentesco ?? '',
      principal: r?.principal ? 'sim' : '',
      autorizado_retirar: r?.autorizado_retirar ? 'sim' : '',
    });
    this.editandoVinculo.set(r);
  }

  protected alternarSituacao(a: AlunoCadastro): void {
    const inativar = a.situacao === 'ativo';
    if (inativar && !confirm(`Inativar ${a.nome}? O leitor passa a recusar o aluno.`)) {
      return;
    }
    this.executar(
      this.api.acao(`alunos/${a.id}/${inativar ? 'inativar' : 'reativar'}`),
      inativar ? 'Aluno inativado.' : 'Aluno reativado.',
    );
  }

  protected desvincular(a: AlunoCadastro, r: VinculoCore): void {
    if (!confirm(`Remover ${r.nome} dos responsáveis de ${a.nome}?`)) {
      return;
    }
    this.executar(
      this.api.remover(`alunos/${a.id}/responsaveis/${r.responsavel_id}`),
      'Responsável removido.',
    );
  }

  protected enviarFoto(a: AlunoCadastro, evento: Event): void {
    const arquivo = (evento.target as HTMLInputElement).files?.[0];
    if (!arquivo) {
      return;
    }
    if (arquivo.size > 5 * 1024 * 1024) {
      this.toast.erro('A foto pode ter no máximo 5 MB.');
      return;
    }
    const dados = new FormData();
    dados.append('foto', arquivo);
    this.executar(this.api.acao(`alunos/${a.id}/foto`, dados), 'Foto enviada.');
  }

  protected salvar(): void {
    const f = this.f();
    const aluno = this.detalhe.dados();
    let pedido: Observable<unknown> | null = null;
    let erro: string | null = null;
    switch (this.formulario()) {
      case 'aluno': {
        erro = f['nome'].trim().length < 3 ? 'Informe o nome do aluno.' : null;
        const corpo = {
          nome: f['nome'].trim(),
          cpf: nulo(f['cpf']),
          data_nascimento: nulo(f['data_nascimento']),
        };
        const editando = this.editandoAluno();
        pedido = editando
          ? this.api.alterar(`alunos/${editando.id}`, corpo)
          : this.api.criar('alunos', corpo);
        break;
      }
      case 'matricula':
        erro = !f['turma_id'] || !f['data_inicio'] ? 'Escolha a turma e o início.' : null;
        pedido = aluno
          ? this.api.criar(`alunos/${aluno.id}/matriculas`, {
              turma_id: Number(f['turma_id']),
              data_inicio: f['data_inicio'],
              encerrar_anterior: f['encerrar_anterior'] === 'sim',
            })
          : null;
        break;
      case 'encerrar':
        erro = !f['data_fim'] ? 'Informe o último dia.' : null;
        pedido = this.api.acao(`matriculas/${this.encerrando()?.id}/encerrar`, {
          data_fim: f['data_fim'],
        });
        break;
      case 'responsavel': {
        erro = f['nome'].trim().length < 3 ? 'Informe o nome do responsável.' : null;
        const vinculo = {
          parentesco: nulo(f['parentesco']),
          principal: f['principal'] === 'sim',
          autorizado_retirar: f['autorizado_retirar'] === 'sim',
        };
        const pessoa = {
          nome: f['nome'].trim(),
          cpf: nulo(f['cpf']),
          telefone: nulo(f['telefone']),
          email: nulo(f['email']),
        };
        const editando = this.editandoVinculo();
        pedido = !aluno
          ? null
          : editando
            ? forkJoin([
                this.api.alterar(
                  `alunos/${aluno.id}/responsaveis/${editando.responsavel_id}`,
                  vinculo,
                ),
                this.api.alterar(`responsaveis/${editando.responsavel_id}`, pessoa),
              ])
            : this.api.criar(`alunos/${aluno.id}/responsaveis`, { ...pessoa, ...vinculo });
        break;
      }
    }
    this.erro.set(erro);
    if (erro || !pedido) {
      return;
    }
    this.salvando.set(true);
    this.executar(pedido, 'Cadastro salvo.', () => this.gaveta().fechar());
  }

  private abrir(formulario: Formulario, valores: Record<string, string>): void {
    this.formulario.set(formulario);
    this.f.set(valores);
    this.editandoAluno.set(null);
    this.editandoVinculo.set(null);
    this.encerrando.set(null);
    this.erro.set(null);
    this.gaveta().abrir();
  }

  private executar(pedido: Observable<unknown>, mensagem: string, depois?: () => void): void {
    pedido.subscribe({
      next: () => {
        this.salvando.set(false);
        depois?.();
        this.toast.mostrar(mensagem, 'sucesso');
        this.lista.recarregar(true);
        this.detalhe.recarregar(true);
      },
      // O erro do CORE (422, 403...) aparece no toast do interceptor.
      error: () => this.salvando.set(false),
    });
  }
}

function hoje(): string {
  const d = new Date();
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
}
