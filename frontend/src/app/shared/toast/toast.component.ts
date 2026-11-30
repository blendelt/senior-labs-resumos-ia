import { Component, inject } from '@angular/core';
import { NotificacaoService } from '../../core/notificacao.service';

@Component({
  selector: 'app-toast',
  template: `
    <div class="toasts" aria-live="polite" aria-atomic="false">
      @for (n of notificacoes.notificacoes(); track n.id) {
        <div class="toast toast--{{ n.tipo }}" [attr.role]="n.tipo === 'erro' ? 'alert' : 'status'">
          <span>{{ n.mensagem }}</span>
          <button type="button" class="toast__fechar" (click)="notificacoes.remover(n.id)" aria-label="Fechar mensagem">
            ×
          </button>
        </div>
      }
    </div>
  `,
})
export class ToastComponent {
  protected readonly notificacoes = inject(NotificacaoService);
}
