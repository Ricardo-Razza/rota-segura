import { ChangeDetectionStrategy, Component, computed, inject, input, output } from '@angular/core';
import { cargaPorChave } from '../../core/api/carga';
import { Viagem } from '../../core/api/modelos';
import { PainelApi } from '../../core/api/painel-api.service';
import { dataCurta, hora } from '../../shared/formato';
import { ChartCard } from '../../shared/ui/chart-card';
import { distancia, duracao, somaOuNulo, velocidade } from './veiculos.logica';

/** Viagens do ônibus num dia, como o rastreador registrou. O horário de partida leva o replay até lá. */
@Component({
  selector: 'rs-viagens-do-dia',
  imports: [ChartCard],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <rs-chart-card
      class="baixo"
      [titulo]="'Viagens do dia · ' + dataCurta(data())"
      [estado]="carga.estado()"
      [atualizadoEm]="carga.atualizadoEm()"
      mensagemVazio="O rastreador não registrou viagens nesse dia."
      mensagemErro="Não foi possível carregar as viagens."
      (tentarDeNovo)="carga.recarregar()"
    >
      @if (carga.dados(); as d) {
        <p class="resumo">
          <strong>{{ d.viagens.length }}</strong>
          {{ d.viagens.length === 1 ? 'viagem' : 'viagens' }} ·
          <strong>{{ distancia(total().distancia) }}</strong> ·
          <strong>{{ duracao(total().duracao) }}</strong> no total
        </p>
        <div class="rolagem" tabindex="0" role="region" aria-label="Viagens do dia">
          <table>
            <thead>
              <tr>
                <th scope="col">Partida</th>
                <th scope="col">Chegada</th>
                <th scope="col" class="num">Duração</th>
                <th scope="col" class="num">Distância</th>
                <th scope="col" class="num">Vel. média</th>
                @if (temMaxima()) {
                  <th scope="col" class="num">Vel. máxima</th>
                }
              </tr>
            </thead>
            <tbody>
              @for (v of d.viagens; track $index) {
                <tr>
                  <td>
                    @if (v.partida; as partida) {
                      <button
                        type="button"
                        class="partida"
                        [attr.aria-label]="'Ver no mapa a viagem das ' + hora(partida)"
                        (click)="verNoMapa.emit(partida)"
                      >
                        {{ hora(partida) }}
                      </button>
                    } @else {
                      —
                    }
                  </td>
                  <td>{{ hora(v.chegada) }}</td>
                  <td class="num">{{ duracao(v.duracaoSegundos) }}</td>
                  <td class="num">{{ distancia(v.distanciaMetros) }}</td>
                  <td class="num">{{ velocidade(v.velocidadeMediaKmh) }}</td>
                  @if (temMaxima()) {
                    <td class="num">{{ velocidade(v.velocidadeMaximaKmh) }}</td>
                  }
                </tr>
              }
            </tbody>
          </table>
        </div>
        <p class="rs-nota">
          Como o rastreador registrou: uma ida à escola pode virar mais de uma viagem, e a duração
          inclui o tempo parado que ele não percebeu.
        </p>
      }
    </rs-chart-card>
  `,
  styles: `
    :host {
      display: block;
    }
    .resumo {
      margin: 0 0 8px;
      color: var(--texto-suave);
      font-size: 13px;
    }
    .resumo strong {
      color: var(--texto);
    }
    .rolagem {
      max-height: 360px;
      overflow: auto;
    }
    table {
      width: 100%;
      border-collapse: collapse;
      font-size: 14px;
    }
    th,
    td {
      padding: 8px 10px;
      border-bottom: 1px solid var(--vidro-borda);
      text-align: left;
      white-space: nowrap;
    }
    th {
      color: var(--texto-mudo);
      font-size: 12px;
      font-weight: 700;
    }
    td {
      font-family: var(--fonte-mono);
    }
    .num {
      text-align: right;
    }
    .partida {
      padding: 4px 0;
      border: 0;
      background: transparent;
      color: var(--marca-secundaria);
      font: inherit;
      font-weight: 700;
      text-decoration: underline;
      cursor: pointer;
    }
  `,
})
export class ViagensDoDia {
  private readonly api = inject(PainelApi);

  readonly veiculoId = input.required<number>();
  readonly data = input.required<string>();
  /** Horário de partida da viagem escolhida. */
  readonly verNoMapa = output<string>();

  protected readonly hora = hora;
  protected readonly dataCurta = dataCurta;
  protected readonly distancia = distancia;
  protected readonly duracao = duracao;
  protected readonly velocidade = velocidade;

  protected readonly carga = cargaPorChave(
    () => `${this.veiculoId()}|${this.data()}`,
    (chave) => {
      const [id, data] = chave.split('|');
      return this.api.viagens(Number(id), data);
    },
    { vazio: (d) => d.viagens.length === 0 },
  );

  /** Há rastreador que não manda a máxima: sem nenhuma no dia, a coluna não aparece. */
  protected readonly temMaxima = computed(() =>
    (this.carga.dados()?.viagens ?? []).some((v) => v.velocidadeMaximaKmh !== null),
  );

  protected readonly total = computed(() => {
    const viagens: Viagem[] = this.carga.dados()?.viagens ?? [];
    return {
      distancia: somaOuNulo(viagens.map((v) => v.distanciaMetros)),
      duracao: somaOuNulo(viagens.map((v) => v.duracaoSegundos)),
    };
  });
}
