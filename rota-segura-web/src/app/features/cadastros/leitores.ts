import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { Observable } from 'rxjs';
import { carga, cargaPorChave } from '../../core/api/carga';
import { CoreApi } from '../../core/api/core-api.service';
import { ToastService } from '../../core/toast/toast.service';
import { Cadastro, CampoCadastro, ColunaCadastro, Registro } from '../../shared/ui/cadastro';
import { ChartCard } from '../../shared/ui/chart-card';

interface LeitorCore {
  id: number;
  descricao: string | null;
  tipo: 'veicular' | 'escolar';
  escola: { id: number; nome: string | null } | null;
  veiculo_id: number | null;
  alunos: { vinculados: number; enviados: number; pendentes: number; com_falha: number };
}

export interface PendenciaLeitor {
  vinculo_id: number;
  aluno: { id: number; nome: string; tem_foto: boolean };
  tentativas: number;
  ultimo_erro: string | null;
  ultima_tentativa_em: string | null;
}

const TIPOS = [
  { valor: 'veicular', rotulo: 'No ônibus (embarque)' },
  { valor: 'escolar', rotulo: 'Na escola (chegada)' },
];

/** Leitores faciais (Plane #52): cadastro, teste, vínculo de alunos, envio e pendências. Exige `leitores.gerenciar`. */
@Component({
  selector: 'rs-leitores',
  imports: [Cadastro, ChartCard],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="rs-pagina">
      <div class="rs-pagina__topo">
        <h1>Leitores faciais</h1>
      </div>

      <rs-cadastro
        titulo="Leitores"
        rotuloNovo="Novo leitor"
        recurso="leitores"
        [recursoDe]="leitorDe"
        [colunas]="colunas"
        [campos]="campos()"
        [comBusca]="false"
        permissaoEdicao="leitores.gerenciar"
      />

      <div class="rs-pagina__acoes">
        <label>
          Leitor
          <select class="rs-campo" (change)="escolhido.set(+$any($event.target).value || null)">
            <option value="">Escolha o leitor…</option>
            @for (l of leitores.dados()?.data ?? []; track l.id) {
              <option [value]="l.id">{{ l.descricao ?? 'Leitor ' + l.id }}</option>
            }
          </select>
        </label>
        @if (escolhido(); as id) {
          <button type="button" class="rs-botao" [disabled]="ocupado()" (click)="testar(id)">
            Testar conexão
          </button>
          <button type="button" class="rs-botao" [disabled]="ocupado()" (click)="vincular(id)">
            Vincular alunos ativos
          </button>
          <button
            type="button"
            class="rs-botao rs-botao--primario"
            [disabled]="ocupado()"
            (click)="enviar(id)"
          >
            Enviar pendentes
          </button>
        }
      </div>

      @if (teste(); as t) {
        <p class="rs-nota" role="status">
          {{ t.ok ? 'Conexão ok' : 'Falhou' }}: {{ t.etapas.join(' → ') }}
        </p>
      }

      @if (escolhido()) {
        <rs-chart-card
          titulo="Alunos ainda não enviados"
          [estado]="pendencias.estado()"
          [atualizadoEm]="pendencias.atualizadoEm()"
          mensagemVazio="Nenhuma pendência: todos os alunos vinculados já estão no leitor."
          (tentarDeNovo)="pendencias.recarregar()"
        >
          <div class="rolagem" tabindex="0" role="region" aria-label="Pendências do leitor">
            <table>
              <thead>
                <tr>
                  <th scope="col">Aluno</th>
                  <th scope="col">Foto</th>
                  <th scope="col">Tentativas</th>
                  <th scope="col">Último erro</th>
                </tr>
              </thead>
              <tbody>
                @for (p of pendencias.dados()?.data ?? []; track p.vinculo_id) {
                  <tr>
                    <td>{{ p.aluno.nome }}</td>
                    <td>{{ p.aluno.tem_foto ? 'Sim' : 'Sem foto (não dá para enviar)' }}</td>
                    <td>{{ p.tentativas }}</td>
                    <td>{{ p.ultimo_erro ?? '—' }}</td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
        </rs-chart-card>
      } @else {
        <p class="rs-nota">Escolha um leitor para testar, vincular, enviar e ver as pendências.</p>
      }
    </div>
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
  `,
})
export class Leitores {
  private readonly api = inject(CoreApi);
  private readonly toast = inject(ToastService);

  protected readonly escolhido = signal<number | null>(null);
  protected readonly ocupado = signal(false);
  protected readonly teste = signal<{ ok: boolean; etapas: string[] } | null>(null);

  protected readonly leitores = carga(() => this.api.listar<LeitorCore>('leitores'));
  private readonly escolas = carga(() =>
    this.api.listar<{ id: number; nome: string }>('escolas', { per_page: 100 }),
  );
  private readonly veiculos = carga(() =>
    this.api.listar<{ id: number; prefixo: string; placa: string }>('veiculos', { per_page: 100 }),
  );
  protected readonly pendencias = cargaPorChave(
    () => this.escolhido(),
    (id) => this.api.listar<PendenciaLeitor>(`leitores/${id}/pendencias`, { per_page: 100 }),
    { vazio: (l) => l.data.length === 0 },
  );

  protected readonly leitorDe = (id: number) => `leitores/${id}`;

  protected readonly colunas: ColunaCadastro[] = [
    { titulo: 'Leitor', valor: (r) => (r['descricao'] as string | null) ?? null },
    {
      titulo: 'Onde',
      valor: (r) => TIPOS.find((t) => t.valor === r['tipo'])?.rotulo ?? String(r['tipo']),
    },
    { titulo: 'Escola', valor: (r) => (r['escola'] as LeitorCore['escola'])?.nome ?? null },
    { titulo: 'Vinculados', valor: (r) => alunos(r).vinculados },
    { titulo: 'Enviados', valor: (r) => alunos(r).enviados },
    { titulo: 'Pendentes', valor: (r) => alunos(r).pendentes },
    { titulo: 'Com falha', valor: (r) => alunos(r).com_falha },
  ];

  protected readonly campos = computed<CampoCadastro[]>(() => [
    {
      chave: 'descricao',
      rotulo: 'Descrição',
      tipo: 'texto',
      obrigatorio: true,
      dica: 'Ex.: Ônibus 07 – porta.',
    },
    { chave: 'tipo', rotulo: 'Onde fica', tipo: 'selecao', obrigatorio: true, opcoes: TIPOS },
    {
      chave: 'escola_id',
      rotulo: 'Escola',
      tipo: 'selecao',
      opcoes: (this.escolas.dados()?.data ?? []).map((e) => ({ valor: e.id, rotulo: e.nome })),
      de: (r) => (r['escola'] as LeitorCore['escola'])?.id,
    },
    {
      chave: 'veiculo_id',
      rotulo: 'Veículo',
      tipo: 'selecao',
      opcoes: (this.veiculos.dados()?.data ?? []).map((v) => ({
        valor: v.id,
        rotulo: `${v.prefixo} · ${v.placa}`,
      })),
    },
    { chave: 'id_isup', rotulo: 'ID ISUP', tipo: 'texto' },
    { chave: 'mac', rotulo: 'MAC', tipo: 'texto' },
  ]);

  protected testar(id: number): void {
    this.teste.set(null);
    this.executar(this.api.obter<{ ok: boolean; etapas: string[] }>(`leitores/${id}/testar`), (t) =>
      this.teste.set(t),
    );
  }

  protected vincular(id: number): void {
    this.executar(
      this.api.acao<{ criados: number; ja_vinculados: number }>(`leitores/${id}/vincular-alunos`),
      (r) =>
        this.toast.mostrar(
          `${r.criados} alunos vinculados (${r.ja_vinculados} já estavam).`,
          'sucesso',
        ),
    );
  }

  protected enviar(id: number): void {
    this.executar(this.api.acao(`leitores/${id}/enviar`), () =>
      this.toast.mostrar('Envio dos pendentes colocado na fila.', 'sucesso'),
    );
  }

  private executar<T>(pedido: Observable<T>, depois: (r: T) => void): void {
    this.ocupado.set(true);
    pedido.subscribe({
      next: (r) => {
        this.ocupado.set(false);
        depois(r);
        this.pendencias.recarregar(true);
        this.leitores.recarregar(true);
      },
      // A mensagem do CORE vem no toast do interceptor.
      error: () => this.ocupado.set(false),
    });
  }
}

const alunos = (r: Registro) =>
  (r['alunos'] as LeitorCore['alunos'] | null) ?? {
    vinculados: 0,
    enviados: 0,
    pendentes: 0,
    com_falha: 0,
  };
