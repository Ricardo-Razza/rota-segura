import { HttpErrorResponse } from '@angular/common/http';
import {
  ChangeDetectionStrategy,
  Component,
  computed,
  inject,
  input,
  output,
  signal,
  viewChild,
} from '@angular/core';
import { Observable } from 'rxjs';
import { cargaPorChave } from '../../core/api/carga';
import { CoreApi } from '../../core/api/core-api.service';
import { JornadaDoDia } from '../../core/api/modelos';
import { AuthService } from '../../core/auth/auth.service';
import { mensagemDeErro } from '../../core/auth/erro.interceptor';
import { ToastService } from '../../core/toast/toast.service';
import { dataCurta, dataHora } from '../../shared/formato';
import { Gaveta } from '../../shared/ui/gaveta';
import { horaDaLeitura } from './calendario.logica';

type Situacao = 'presente' | 'atraso' | 'ausente';

const SITUACOES: { valor: Situacao; rotulo: string }[] = [
  { valor: 'presente', rotulo: 'Presente' },
  { valor: 'atraso', rotulo: 'Atraso' },
  { valor: 'ausente', rotulo: 'Ausente' },
];

/** Regras do ajuste no CORE: observação com ao menos 5 caracteres e atraso de 1 a 1440 minutos. */
const MENOR_OBSERVACAO = 5;
const MAIOR_ATRASO = 1440;

/** Quem ajustou e por quê (`GET /frequencia/{presenca}`): só o que a tela usa. */
interface LinhaDaFrequencia {
  observacao: string | null;
  ajustado_em: string | null;
  ajustado_por: { nome: string } | null;
}

/**
 * Presença fechada de um dia, no detalhe do calendário: primeira leitura, atraso e o ajuste à mão, com
 * observação, para quem tem `frequencia.ajustar`. Quem decide e registra o autor é o CORE.
 */
@Component({
  selector: 'rs-ajuste-presenca',
  imports: [Gaveta],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (presenca(); as p) {
      @if (p.situacao === 'saida_antecipada') {
        <p>Saída antecipada</p>
      }
      @if (p.situacao === 'atraso') {
        <p>{{ p.minutosAtraso ? 'Atraso de ' + p.minutosAtraso + ' min' : 'Chegou com atraso' }}</p>
      }
      @if (leitura(); as h) {
        <p>Primeira leitura às {{ h }}</p>
      } @else {
        <p class="rs-nota">Horários de embarque e chegada não disponíveis para este dia.</p>
      }
      @if (p.ajustada) {
        <div class="ajuste">
          <strong>Ajustado manualmente</strong>
          @if (linha.dados(); as l) {
            <span class="rs-nota">
              {{ l.ajustado_por?.nome || 'Autor não informado' }} · {{ dataHora(l.ajustado_em) }}
            </span>
            @if (l.observacao) {
              <p class="observacao">{{ l.observacao }}</p>
            }
          } @else if (linha.estado() === 'carregando') {
            <span class="rs-nota" role="status">Carregando o ajuste…</span>
          } @else {
            <span class="rs-nota" role="alert">Não foi possível ver quem ajustou.</span>
            <button type="button" class="rs-botao rs-botao--pequeno" (click)="linha.recarregar()">
              Tentar de novo
            </button>
          }
        </div>
      }
      @if (podeAjustar() && p.id !== null) {
        <div class="botoes-ajuste">
          <button type="button" class="rs-botao" [disabled]="gravando()" (click)="abrir()">
            Ajustar presença
          </button>
          @if (p.ajustada) {
            <button type="button" class="rs-botao" [disabled]="gravando()" (click)="desfazer()">
              Desfazer ajuste
            </button>
          }
        </div>
      }
    }

    <rs-gaveta [titulo]="'Ajustar presença de ' + dataCurta(dia().data)" (enviar)="salvar()">
      <fieldset>
        <legend>Situação</legend>
        <div class="opcoes">
          @for (s of situacoes; track s.valor) {
            <button
              type="button"
              [attr.aria-pressed]="situacao() === s.valor"
              (click)="situacao.set(s.valor)"
            >
              {{ s.rotulo }}
            </button>
          }
        </div>
      </fieldset>
      @if (situacao() === 'atraso') {
        <label
          >Minutos de atraso
          <input
            class="rs-campo"
            type="number"
            min="1"
            [max]="maiorAtraso"
            step="1"
            required
            [value]="minutosAtraso()"
            (input)="minutosAtraso.set($any($event.target).value)"
        /></label>
      }
      <label
        >Observação
        <textarea
          class="rs-campo"
          rows="4"
          required
          maxlength="1000"
          [value]="observacao()"
          (input)="observacao.set($any($event.target).value)"
        ></textarea>
      </label>
      <p class="rs-nota">
        Fica registrada com o seu nome. Não escreva diagnóstico nem outros dados de saúde do aluno.
      </p>
      @if (erro(); as e) {
        <p class="rs-aviso" role="alert">{{ e }}</p>
      }
      <div class="acoes">
        <button type="button" class="rs-botao" (click)="gaveta().fechar()">Cancelar</button>
        <button type="submit" class="rs-botao rs-botao--primario" [disabled]="gravando()">
          Salvar ajuste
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
    p {
      margin: 0;
    }
    .ajuste {
      display: flex;
      flex-direction: column;
      align-items: flex-start;
      gap: 4px;
      padding: 10px 12px;
      border: 1px solid var(--borda-forte);
      border-radius: var(--raio-sm);
    }
    .observacao {
      overflow-wrap: anywhere;
      white-space: pre-line;
    }
    .botoes-ajuste {
      display: flex;
      flex-wrap: wrap;
      gap: 8px;
    }
    .botoes-ajuste .rs-botao {
      flex: 1;
      justify-content: center;
    }
    textarea {
      min-height: 96px;
      font: inherit;
      resize: vertical;
    }
  `,
})
export class AjustePresenca {
  private readonly api = inject(CoreApi);
  private readonly auth = inject(AuthService);
  private readonly toast = inject(ToastService);

  readonly dia = input.required<JornadaDoDia>();
  /** A presença deste dia foi gravada ou desfeita: quem mostra o dia precisa buscar de novo. */
  readonly mudou = output<string>();

  protected readonly gaveta = viewChild.required(Gaveta);
  protected readonly situacoes = SITUACOES;
  protected readonly maiorAtraso = MAIOR_ATRASO;
  protected readonly dataCurta = dataCurta;
  protected readonly dataHora = dataHora;

  protected readonly podeAjustar = computed(() => this.auth.pode('frequencia.ajustar'));
  protected readonly presenca = computed(() => this.dia().presenca ?? null);
  protected readonly leitura = computed(() => horaDaLeitura(this.presenca()?.primeiraLeitura));

  /** Só busca quem ajustou quando há ajuste. */
  protected readonly linha = cargaPorChave(
    () => (this.presenca()?.ajustada ? this.presenca()!.id : null),
    (id) => this.api.obter<LinhaDaFrequencia>(`frequencia/${id}`),
  );

  protected readonly situacao = signal<Situacao>('presente');
  protected readonly minutosAtraso = signal('');
  protected readonly observacao = signal('');
  protected readonly erro = signal<string | null>(null);
  protected readonly gravando = signal(false);

  protected abrir(): void {
    const p = this.presenca();
    const atual = SITUACOES.find((s) => s.valor === p?.situacao);
    this.situacao.set(atual?.valor ?? 'presente');
    this.minutosAtraso.set(p?.minutosAtraso ? String(p.minutosAtraso) : '');
    this.observacao.set('');
    this.erro.set(null);
    this.gaveta().abrir();
  }

  protected salvar(): void {
    const id = this.presenca()?.id;
    const observacao = this.observacao().trim();
    const atraso = this.situacao() === 'atraso';
    const minutos = Number(this.minutosAtraso());
    if (atraso && !(Number.isInteger(minutos) && minutos >= 1 && minutos <= MAIOR_ATRASO)) {
      this.erro.set(`Informe os minutos de atraso, de 1 a ${MAIOR_ATRASO}.`);
      return;
    }
    if (observacao.length < MENOR_OBSERVACAO) {
      this.erro.set(`Escreva uma observação com pelo menos ${MENOR_OBSERVACAO} caracteres.`);
      return;
    }
    if (!id || this.gravando()) {
      return;
    }
    this.gravar(
      this.api.alterar(`frequencia/${id}`, {
        situacao: this.situacao(),
        observacao,
        ...(atraso ? { minutos_atraso: minutos } : {}),
      }),
      () => {
        this.gaveta().fechar();
        this.toast.mostrar('Presença ajustada.', 'sucesso');
      },
    );
  }

  protected desfazer(): void {
    const id = this.presenca()?.id;
    if (
      !id ||
      !confirm(
        `Desfazer o ajuste de ${dataCurta(this.dia().data)}? A presença volta a ser calculada pelas leituras.`,
      )
    ) {
      return;
    }
    this.gravar(this.api.desfazerAjuste(id), (aviso) =>
      this.toast.mostrar(aviso ?? 'Ajuste desfeito.', aviso ? 'info' : 'sucesso'),
    );
  }

  private gravar<T>(pedido: Observable<T>, pronto: (resposta: T) => void): void {
    const data = this.dia().data;
    this.erro.set(null);
    this.gravando.set(true);
    pedido.subscribe({
      next: (resposta) => {
        this.gravando.set(false);
        pronto(resposta);
        if (this.presenca()?.ajustada) {
          this.linha.recarregar();
        }
        this.mudou.emit(data);
      },
      error: (e: HttpErrorResponse) => {
        this.gravando.set(false);
        this.erro.set(mensagemDeErro(e));
      },
    });
  }
}
