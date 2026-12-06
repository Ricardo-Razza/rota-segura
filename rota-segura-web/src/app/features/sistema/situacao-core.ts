import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { carga } from '../../core/api/carga';
import { PainelApi } from '../../core/api/painel-api.service';
import { ChartCard } from '../../shared/ui/chart-card';

/**
 * Situação da API v1 do CORE (primeira tela ligada no CORE). Mostra sistema, versão e ambiente; com o CORE fora do
 * ar, o card vira erro com "tentar de novo" (ou desatualizado, se houver um valor bom recente no BFF).
 */
@Component({
  selector: 'rs-situacao-core',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [ChartCard],
  template: `
    <rs-chart-card
      class="baixo"
      titulo="Conexão com o CORE"
      [estado]="situacao.estado()"
      [atualizadoEm]="situacao.atualizadoEm()"
      mensagemVazio="O CORE respondeu sem informar a situação."
      mensagemErro="O CORE não respondeu. Os dados que vêm dele podem estar indisponíveis."
      (tentarDeNovo)="situacao.recarregar()"
    >
      @if (situacao.dados(); as s) {
        <ul class="rs-lista">
          <li>
            <span class="cresce">Sistema</span><strong>{{ s.sistema }}</strong>
          </li>
          <li>
            <span class="cresce">Ambiente</span><strong>{{ s.ambiente || '—' }}</strong>
          </li>
          <li>
            <span class="cresce">Versão</span><code>{{ s.versao || '—' }}</code>
          </li>
          <li>
            <span class="cresce">Hora no CORE</span><span>{{ hora(s.dataHora) }}</span>
          </li>
        </ul>
      }
    </rs-chart-card>
  `,
  styles: `
    code {
      font-family: var(--fonte-mono);
      font-size: 13px;
    }
  `,
})
export class SituacaoCore {
  private readonly api = inject(PainelApi);

  protected readonly situacao = carga(() => this.api.situacaoCore(), {
    vazio: (s) => !s.sistema,
  });

  protected hora(iso: string | null): string {
    if (!iso) {
      return '—';
    }
    const data = new Date(iso);
    return Number.isNaN(data.getTime())
      ? '—'
      : data.toLocaleString('pt-BR', { dateStyle: 'short', timeStyle: 'medium' });
  }
}
