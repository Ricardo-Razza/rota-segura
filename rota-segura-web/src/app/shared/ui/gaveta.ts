import {
  ChangeDetectionStrategy,
  Component,
  ElementRef,
  input,
  output,
  signal,
  viewChild,
} from '@angular/core';
import { Icone } from './icone';

let proximoId = 0;

/**
 * Gaveta lateral com formulário (cadastros). O conteúdo só existe enquanto está aberta, para o formulário
 * começar limpo a cada abertura. Esc, o X e o clique fora fecham.
 */
@Component({
  selector: 'rs-gaveta',
  imports: [Icone],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <dialog
      #dialogo
      class="rs-gaveta"
      [attr.aria-labelledby]="idTitulo"
      (click)="fecharSeFora($event)"
      (close)="aberta.set(false); fechada.emit()"
    >
      @if (aberta()) {
        <form class="corpo" (submit)="$event.preventDefault(); enviar.emit()">
          <header>
            <h2 [id]="idTitulo">{{ titulo() }}</h2>
            <button
              type="button"
              class="fechar"
              (click)="fechar()"
              [attr.aria-label]="'Fechar ' + titulo()"
            >
              <rs-icone nome="x" [tamanho]="20" />
            </button>
          </header>
          <ng-content />
        </form>
      }
    </dialog>
  `,
  styles: `
    :host ::ng-deep .rs-gaveta label {
      display: flex;
      flex-direction: column;
      gap: 4px;
      font-size: 13px;
    }
    :host ::ng-deep .rs-gaveta .acoes {
      display: flex;
      gap: 8px;
      justify-content: flex-end;
      margin-top: auto;
    }
  `,
})
export class Gaveta {
  readonly titulo = input.required<string>();
  /** O formulário foi enviado (Enter ou botão submit). */
  readonly enviar = output<void>();
  readonly fechada = output<void>();

  protected readonly idTitulo = `gaveta-${++proximoId}`;
  protected readonly aberta = signal(false);
  private readonly dialogo = viewChild.required<ElementRef<HTMLDialogElement>>('dialogo');

  abrir(): void {
    this.aberta.set(true);
    const d = this.dialogo().nativeElement;
    if (!d.open) {
      d.showModal();
    }
  }

  fechar(): void {
    this.dialogo().nativeElement.close();
  }

  protected fecharSeFora(evento: MouseEvent): void {
    if (evento.target === this.dialogo().nativeElement) {
      this.fechar();
    }
  }
}
