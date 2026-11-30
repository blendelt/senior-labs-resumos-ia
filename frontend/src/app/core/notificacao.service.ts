import { Injectable, signal } from '@angular/core';

export type TipoNotificacao = 'sucesso' | 'erro' | 'info';

export interface Notificacao {
  id: number;
  tipo: TipoNotificacao;
  mensagem: string;
}

/** Mensagens rápidas (toasts) exibidas em uma região aria-live. */
@Injectable({ providedIn: 'root' })
export class NotificacaoService {
  private proximoId = 1;
  readonly notificacoes = signal<Notificacao[]>([]);

  sucesso(mensagem: string): void {
    this.adicionar('sucesso', mensagem);
  }

  erro(mensagem: string): void {
    this.adicionar('erro', mensagem, 8000);
  }

  info(mensagem: string): void {
    this.adicionar('info', mensagem);
  }

  remover(id: number): void {
    this.notificacoes.update((lista) => lista.filter((n) => n.id !== id));
  }

  private adicionar(tipo: TipoNotificacao, mensagem: string, duracaoMs = 4500): void {
    const id = this.proximoId++;
    this.notificacoes.update((lista) => [...lista, { id, tipo, mensagem }]);
    setTimeout(() => this.remover(id), duracaoMs);
  }
}
