import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { carga } from '../../core/api/carga';
import { CoreApi } from '../../core/api/core-api.service';
import { Cadastro, CampoCadastro, ColunaCadastro, Registro } from '../../shared/ui/cadastro';

/** Turnos do CORE (`turno_id`). */
export const TURNOS = [
  { valor: 1, rotulo: 'Matutino' },
  { valor: 2, rotulo: 'Vespertino' },
  { valor: 3, rotulo: 'Noturno' },
  { valor: 4, rotulo: 'Integral' },
];

const SITUACOES_TURMA = [
  { valor: 'iniciada', rotulo: 'Iniciada' },
  { valor: 'em_andamento', rotulo: 'Em andamento' },
  { valor: 'concluida', rotulo: 'Concluída' },
];

const texto = (r: Registro, chave: string) => (r[chave] as string | null) ?? null;
const turno = (r: Registro) => (r['turno'] as { id: number; nome: string } | null) ?? null;
const capitalizar = (s: string | null | undefined) =>
  s ? s.charAt(0).toLocaleUpperCase('pt-BR') + s.slice(1) : null;

/** Cadastro de escolas e das turmas de cada escola (Plane #50). Edição exige `escolas.editar`. */
@Component({
  selector: 'rs-escolas-turmas',
  imports: [Cadastro],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="rs-pagina">
      <div class="rs-pagina__topo">
        <h1>Escolas e turmas</h1>
      </div>

      <rs-cadastro
        titulo="Escolas"
        rotuloNovo="Nova escola"
        recurso="escolas"
        [recursoDe]="escolaDe"
        [colunas]="colunasEscola"
        [campos]="camposEscola"
        permissaoEdicao="escolas.editar"
      />

      <div class="rs-pagina__acoes">
        <label>
          Turmas da escola
          <select class="rs-campo" (change)="escola.set(+$any($event.target).value || null)">
            <option value="">Escolha a escola…</option>
            @for (e of escolas.dados()?.data ?? []; track e.id) {
              <option [value]="e.id">{{ e.nome }}</option>
            }
          </select>
        </label>
        <label>
          Ano letivo
          <input
            class="rs-campo"
            type="number"
            min="2000"
            max="2100"
            [value]="ano()"
            (change)="ano.set(+$any($event.target).value || anoAtual)"
          />
        </label>
      </div>

      @if (escola()) {
        <rs-cadastro
          titulo="Turmas"
          rotuloNovo="Nova turma"
          [recurso]="'escolas/' + escola() + '/turmas'"
          [recursoDe]="turmaDe"
          [colunas]="colunasTurma"
          [campos]="camposTurma()"
          [filtros]="{ ano_letivo: ano() }"
          [comBusca]="false"
          permissaoEdicao="escolas.editar"
        />
      } @else {
        <p class="rs-nota">Escolha uma escola para ver e cadastrar as turmas.</p>
      }
    </div>
  `,
})
export class EscolasTurmas {
  private readonly api = inject(CoreApi);

  protected readonly anoAtual = new Date().getFullYear();
  protected readonly escola = signal<number | null>(null);
  protected readonly ano = signal(this.anoAtual);
  protected readonly escolas = carga(() =>
    this.api.listar<{ id: number; nome: string }>('escolas', { per_page: 100 }),
  );

  protected readonly escolaDe = (id: number) => `escolas/${id}`;
  protected readonly turmaDe = (id: number) => `turmas/${id}`;

  protected readonly colunasEscola: ColunaCadastro[] = [
    { titulo: 'Nome', valor: (r) => texto(r, 'nome') },
    { titulo: 'INEP', valor: (r) => texto(r, 'codigo_inep') },
    { titulo: 'Bairro', valor: (r) => texto(r, 'bairro') },
    {
      titulo: 'No mapa',
      valor: (r) => (r['latitude'] !== null && r['longitude'] !== null ? 'Sim' : 'Sem coordenadas'),
    },
  ];
  protected readonly camposEscola: CampoCadastro[] = [
    { chave: 'nome', rotulo: 'Nome', tipo: 'texto', obrigatorio: true },
    { chave: 'codigo_inep', rotulo: 'Código INEP', tipo: 'texto' },
    { chave: 'endereco', rotulo: 'Endereço', tipo: 'texto' },
    { chave: 'bairro', rotulo: 'Bairro', tipo: 'texto' },
    {
      chave: 'latitude',
      rotulo: 'Latitude',
      tipo: 'numero',
      dica: 'Ex.: -29.97 (posição da escola no mapa).',
    },
    { chave: 'longitude', rotulo: 'Longitude', tipo: 'numero', dica: 'Ex.: -50.13.' },
  ];

  protected readonly colunasTurma: ColunaCadastro[] = [
    { titulo: 'Série', valor: (r) => texto(r, 'serie') },
    { titulo: 'Turma', valor: (r) => texto(r, 'descricao') },
    { titulo: 'Turno', valor: (r) => capitalizar(turno(r)?.nome) },
    {
      titulo: 'Situação',
      valor: (r) =>
        SITUACOES_TURMA.find((s) => s.valor === r['situacao'])?.rotulo ?? texto(r, 'situacao'),
    },
    {
      titulo: 'Horário',
      valor: (r) =>
        r['horario_inicio']
          ? `${String(r['horario_inicio']).slice(0, 5)}–${String(r['horario_fim'] ?? '').slice(0, 5)}`
          : null,
    },
    { titulo: 'Alunos', valor: (r) => (r['alunos_vigentes'] as number | null) ?? null },
  ];
  protected readonly camposTurma = computed<CampoCadastro[]>(() => [
    { chave: 'serie', rotulo: 'Série', tipo: 'texto', obrigatorio: true, dica: 'Ex.: 5º ANO.' },
    { chave: 'descricao', rotulo: 'Turma', tipo: 'texto', dica: 'Ex.: 51.' },
    {
      chave: 'turno_id',
      rotulo: 'Turno',
      tipo: 'selecao',
      obrigatorio: true,
      opcoes: TURNOS,
      de: (r) => turno(r)?.id,
    },
    {
      chave: 'ano_letivo',
      rotulo: 'Ano letivo',
      tipo: 'numero',
      obrigatorio: true,
      padrao: this.ano(),
    },
    {
      chave: 'situacao',
      rotulo: 'Situação',
      tipo: 'selecao',
      opcoes: SITUACOES_TURMA,
      semNulo: true,
    },
    { chave: 'horario_inicio', rotulo: 'Entrada', tipo: 'hora' },
    { chave: 'horario_fim', rotulo: 'Saída', tipo: 'hora' },
    {
      chave: 'tolerancia_atraso_minutos',
      rotulo: 'Tolerância de atraso (min)',
      tipo: 'numero',
      semNulo: true,
    },
  ]);
}
