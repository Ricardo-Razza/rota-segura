import { ChangeDetectionStrategy, Component, inject, signal, viewChild } from '@angular/core';
import { carga } from '../../core/api/carga';
import { CoreApi } from '../../core/api/core-api.service';
import { ToastService } from '../../core/toast/toast.service';
import { dataHora } from '../../shared/formato';
import { ChartCard } from '../../shared/ui/chart-card';
import { Gaveta } from '../../shared/ui/gaveta';

export interface PerfilDoUsuario {
  codigo: string;
  nome: string;
  escola: { id: number; nome: string } | null;
}

export interface UsuarioCore {
  id: number;
  nome: string | null;
  email: string | null;
  ativo: boolean;
  senha_definida: boolean;
  ultimo_acesso_em: string | null;
  perfis: PerfilDoUsuario[];
}

export interface PerfilCore {
  codigo: string;
  nome: string;
  escopo: 'rede' | 'escola' | 'proprio';
  permissoes: string[];
}

interface Rascunho {
  id: number | null;
  nome: string;
  email: string;
  perfis: { perfil: string; escola_id: number | null }[];
}

const VAZIO: Rascunho = {
  id: null,
  nome: '',
  email: '',
  perfis: [{ perfil: '', escola_id: null }],
};

/** O que falta para o rascunho poder ir ao CORE (o CORE valida de novo e responde 422). */
export function pendencia(r: Rascunho, perfis: PerfilCore[]): string | null {
  if (r.nome.trim().length < 3) {
    return 'Informe o nome (mínimo 3 letras).';
  }
  if (!/^[^@\s]+@[^@\s]+\.[^@\s]+$/.test(r.email.trim())) {
    return 'Informe um e-mail válido.';
  }
  if (r.perfis.length === 0 || r.perfis.some((p) => !p.perfil)) {
    return 'Escolha o perfil.';
  }
  const porEscola = r.perfis.find(
    (p) => perfis.find((x) => x.codigo === p.perfil)?.escopo === 'escola' && !p.escola_id,
  );
  return porEscola ? 'Escolha a escola do perfil escolar.' : null;
}

/** Usuários da gestão e perfis (Plane #49): cadastro, edição, desativação e o que cada perfil pode. */
@Component({
  selector: 'rs-usuarios',
  imports: [ChartCard, Gaveta],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="rs-pagina">
      <div class="rs-pagina__topo">
        <h1>Usuários</h1>
      </div>

      <form class="rs-pagina__acoes" (submit)="$event.preventDefault(); buscar(campoBusca.value)">
        <label>
          <span class="rs-somente-leitor">Buscar por nome ou e-mail</span>
          <input #campoBusca class="rs-campo" type="search" placeholder="Nome ou e-mail" />
        </label>
        <button type="submit" class="rs-botao">Buscar</button>
        <button type="button" class="rs-botao rs-botao--primario" (click)="novo()">
          Novo usuário
        </button>
      </form>

      <rs-chart-card
        titulo="Usuários da gestão"
        [estado]="usuarios.estado()"
        [atualizadoEm]="usuarios.atualizadoEm()"
        mensagemVazio="Nenhum usuário encontrado."
        (tentarDeNovo)="usuarios.recarregar()"
      >
        @if (usuarios.dados(); as lista) {
          <div class="rolagem" tabindex="0" role="region" aria-label="Lista de usuários">
            <table>
              <thead>
                <tr>
                  <th scope="col">Nome</th>
                  <th scope="col">E-mail</th>
                  <th scope="col">Perfis</th>
                  <th scope="col">Último acesso</th>
                  <th scope="col">Situação</th>
                  <th scope="col"><span class="rs-somente-leitor">Ações</span></th>
                </tr>
              </thead>
              <tbody>
                @for (u of lista.data; track u.id) {
                  <tr [class.inativo]="!u.ativo">
                    <td>{{ u.nome ?? '—' }}</td>
                    <td>{{ u.email ?? '—' }}</td>
                    <td>{{ rotuloPerfis(u) }}</td>
                    <td>{{ u.ultimo_acesso_em ? dataHora(u.ultimo_acesso_em) : 'nunca' }}</td>
                    <td>
                      {{ u.ativo ? 'Ativo' : 'Desativado' }}
                      @if (u.ativo && !u.senha_definida) {
                        · aguardando senha
                      }
                    </td>
                    <td class="acoes">
                      <button type="button" class="rs-botao rs-botao--pequeno" (click)="editar(u)">
                        Editar
                      </button>
                      <button
                        type="button"
                        class="rs-botao rs-botao--pequeno"
                        [class.rs-botao--perigo]="u.ativo"
                        (click)="alternar(u)"
                      >
                        {{ u.ativo ? 'Desativar' : 'Reativar' }}
                      </button>
                    </td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
          @if (lista.meta; as m) {
            <nav class="paginas" aria-label="Páginas de usuários">
              <button
                type="button"
                class="rs-botao rs-botao--pequeno"
                [disabled]="m.page <= 1"
                (click)="pagina.set(m.page - 1)"
              >
                Anterior
              </button>
              <span>Página {{ m.page }} de {{ ultimaPagina(m) }} · {{ m.total }} usuários</span>
              <button
                type="button"
                class="rs-botao rs-botao--pequeno"
                [disabled]="m.page >= ultimaPagina(m)"
                (click)="pagina.set(m.page + 1)"
              >
                Próxima
              </button>
            </nav>
          }
        }
      </rs-chart-card>

      <rs-chart-card
        titulo="Perfis e o que cada um pode"
        [estado]="perfis.estado()"
        mensagemVazio="O CORE não devolveu perfis."
        (tentarDeNovo)="perfis.recarregar()"
      >
        <ul class="rs-lista">
          @for (p of perfis.dados()?.data ?? []; track p.codigo) {
            <li>
              <strong>{{ p.nome }}</strong>
              <span class="rs-nota">{{ rotuloEscopo[p.escopo] }}</span>
              <span class="permissoes">
                @for (perm of p.permissoes; track perm) {
                  <code>{{ perm }}</code>
                }
              </span>
            </li>
          }
        </ul>
      </rs-chart-card>
    </div>

    <rs-gaveta
      #gaveta
      [titulo]="rascunho().id ? 'Editar usuário' : 'Novo usuário'"
      (enviar)="salvar()"
    >
      <label>
        Nome
        <input
          class="rs-campo"
          required
          minlength="3"
          maxlength="150"
          [value]="rascunho().nome"
          (input)="mudar({ nome: $any($event.target).value })"
        />
      </label>
      <label>
        E-mail
        <input
          class="rs-campo"
          type="email"
          required
          maxlength="191"
          [value]="rascunho().email"
          (input)="mudar({ email: $any($event.target).value })"
        />
      </label>
      @for (p of rascunho().perfis; track $index; let i = $index) {
        <fieldset class="perfil">
          <legend>Perfil {{ rascunho().perfis.length > 1 ? i + 1 : '' }}</legend>
          <label>
            Perfil
            <select
              class="rs-campo"
              required
              (change)="mudarPerfil(i, { perfil: $any($event.target).value, escola_id: null })"
            >
              <option value="" [selected]="!p.perfil">Escolha…</option>
              @for (op of perfisAtribuiveis(); track op.codigo) {
                <option [value]="op.codigo" [selected]="p.perfil === op.codigo">
                  {{ op.nome }}
                </option>
              }
            </select>
          </label>
          @if (escopoDe(p.perfil) === 'escola') {
            <label>
              Escola
              <select
                class="rs-campo"
                required
                (change)="mudarPerfil(i, { escola_id: +$any($event.target).value || null })"
              >
                <option value="" [selected]="!p.escola_id">Escolha…</option>
                @for (e of escolas.dados()?.data ?? []; track e.id) {
                  <option [value]="e.id" [selected]="p.escola_id === e.id">{{ e.nome }}</option>
                }
              </select>
            </label>
          }
          @if (rascunho().perfis.length > 1) {
            <button type="button" class="rs-botao rs-botao--pequeno" (click)="removerPerfil(i)">
              Remover perfil
            </button>
          }
        </fieldset>
      }
      <button type="button" class="rs-botao rs-botao--pequeno" (click)="adicionarPerfil()">
        Adicionar outro perfil
      </button>
      <p class="rs-nota">Perfis novos valem a partir da próxima renovação do token do usuário.</p>
      @if (erroForm(); as erro) {
        <p class="rs-aviso" role="alert">{{ erro }}</p>
      }
      <div class="acoes">
        <button type="button" class="rs-botao" (click)="gaveta.fechar()">Cancelar</button>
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
    tr.inativo td {
      color: var(--texto-suave);
    }
    td.acoes {
      display: flex;
      gap: 6px;
      justify-content: flex-end;
    }
    .paginas {
      display: flex;
      gap: 12px;
      align-items: center;
      justify-content: flex-end;
      padding-top: 10px;
    }
    .rs-lista li {
      display: flex;
      flex-wrap: wrap;
      gap: 8px;
      align-items: baseline;
    }
    .permissoes {
      display: flex;
      flex-wrap: wrap;
      gap: 4px;
    }
    code {
      font-size: 11px;
      padding: 1px 6px;
      border-radius: 999px;
      background: var(--vidro);
      border: 1px solid var(--borda);
    }
    fieldset.perfil {
      border: 1px solid var(--borda);
      border-radius: var(--raio-sm);
      display: flex;
      flex-direction: column;
      gap: 8px;
    }
  `,
})
export class Usuarios {
  private readonly api = inject(CoreApi);
  private readonly toast = inject(ToastService);
  private readonly gaveta = viewChild.required(Gaveta);

  protected readonly dataHora = dataHora;
  protected readonly rotuloEscopo: Record<PerfilCore['escopo'], string> = {
    rede: 'Rede inteira',
    escola: 'Uma escola',
    proprio: 'Só os próprios dados',
  };

  protected readonly busca = signal('');
  protected readonly pagina = signal(1);
  protected readonly rascunho = signal<Rascunho>(VAZIO);
  protected readonly erroForm = signal<string | null>(null);
  protected readonly salvando = signal(false);

  protected readonly usuarios = carga(
    () =>
      this.api.listar<UsuarioCore>('usuarios', {
        page: this.pagina(),
        ...(this.busca() ? { busca: this.busca() } : {}),
      }),
    { vazio: (l) => l.data.length === 0 },
  );
  protected readonly perfis = carga(() => this.api.listar<PerfilCore>('perfis'), {
    vazio: (l) => l.data.length === 0,
  });
  protected readonly escolas = carga(() =>
    this.api.listar<{ id: number; nome: string }>('escolas', { per_page: 100 }),
  );

  protected buscar(termo: string): void {
    this.busca.set(termo.trim());
    this.pagina.set(1);
  }

  protected ultimaPagina(m: { per_page: number; total: number }): number {
    return Math.max(1, Math.ceil(m.total / Math.max(1, m.per_page)));
  }

  protected rotuloPerfis(u: UsuarioCore): string {
    return (
      u.perfis.map((p) => (p.escola ? `${p.nome} (${p.escola.nome})` : p.nome)).join(', ') || '—'
    );
  }

  protected perfisAtribuiveis(): PerfilCore[] {
    return (this.perfis.dados()?.data ?? []).filter((p) => p.escopo !== 'proprio');
  }

  protected escopoDe(codigo: string): PerfilCore['escopo'] | undefined {
    return this.perfis.dados()?.data.find((p) => p.codigo === codigo)?.escopo;
  }

  protected novo(): void {
    this.abrir({ ...VAZIO, perfis: [{ perfil: '', escola_id: null }] });
  }

  protected editar(u: UsuarioCore): void {
    this.abrir({
      id: u.id,
      nome: u.nome ?? '',
      email: u.email ?? '',
      perfis: u.perfis.map((p) => ({ perfil: p.codigo, escola_id: p.escola?.id ?? null })),
    });
  }

  protected mudar(parcial: Partial<Rascunho>): void {
    this.rascunho.update((r) => ({ ...r, ...parcial }));
  }

  protected mudarPerfil(i: number, parcial: Partial<Rascunho['perfis'][number]>): void {
    this.rascunho.update((r) => ({
      ...r,
      perfis: r.perfis.map((p, j) => (j === i ? { ...p, ...parcial } : p)),
    }));
  }

  protected adicionarPerfil(): void {
    this.rascunho.update((r) => ({ ...r, perfis: [...r.perfis, { perfil: '', escola_id: null }] }));
  }

  protected removerPerfil(i: number): void {
    this.rascunho.update((r) => ({ ...r, perfis: r.perfis.filter((_, j) => j !== i) }));
  }

  protected salvar(): void {
    const r = this.rascunho();
    const erro = pendencia(r, this.perfis.dados()?.data ?? []);
    this.erroForm.set(erro);
    if (erro) {
      return;
    }
    const corpo = {
      nome: r.nome.trim(),
      email: r.email.trim(),
      perfis: r.perfis.map((p) =>
        this.escopoDe(p.perfil) === 'escola' ? p : { perfil: p.perfil, escola_id: null },
      ),
    };
    this.salvando.set(true);
    const pedido = r.id
      ? this.api.alterar<UsuarioCore>(`usuarios/${r.id}`, corpo)
      : this.api.criar<UsuarioCore>('usuarios', corpo);
    pedido.subscribe({
      next: () => {
        this.salvando.set(false);
        this.gaveta().fechar();
        this.toast.mostrar(r.id ? 'Usuário alterado.' : 'Usuário cadastrado.', 'sucesso');
        this.usuarios.recarregar(true);
      },
      // A mensagem do CORE (ex.: e-mail já usado) vem no toast do interceptor.
      error: () => this.salvando.set(false),
    });
  }

  protected alternar(u: UsuarioCore): void {
    const acao = u.ativo ? 'desativar' : 'reativar';
    if (
      u.ativo &&
      !confirm(`Desativar ${u.nome ?? 'este usuário'}? As sessões dele terminam na hora.`)
    ) {
      return;
    }
    this.api.acao<UsuarioCore>(`usuarios/${u.id}/${acao}`).subscribe(() => {
      this.toast.mostrar(u.ativo ? 'Usuário desativado.' : 'Usuário reativado.', 'sucesso');
      this.usuarios.recarregar(true);
    });
  }

  private abrir(r: Rascunho): void {
    this.rascunho.set(r);
    this.erroForm.set(null);
    this.gaveta().abrir();
  }
}
