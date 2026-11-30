import { Component, input, model, signal } from '@angular/core';

/** Normaliza uma tag do mesmo jeito que o backend: minúsculas, sem '#', sem espaços extras. */
export function normalizarTag(valor: string): string {
  return valor.trim().replace(/^#+/, '').replace(/\s+/g, ' ').toLowerCase().slice(0, 40).trim();
}

/**
 * Campo de tags acessível: digite e pressione Enter ou vírgula para adicionar;
 * Backspace com o campo vazio remove a última; cada tag tem botão de remover com rótulo.
 */
@Component({
  selector: 'app-tag-input',
  template: `
    <div class="tag-input">
      <label [for]="idCampo()">{{ rotulo() }}</label>
      <div class="tag-input__caixa">
        <ul class="tags" [attr.aria-label]="'Tags selecionadas: ' + tags().length">
          @for (tag of tags(); track tag) {
            <li class="tag">
              <span>{{ tag }}</span>
              <button type="button" class="tag__remover" (click)="remover(tag)" [attr.aria-label]="'Remover tag ' + tag">
                ×
              </button>
            </li>
          }
        </ul>
        <input
          [id]="idCampo()"
          type="text"
          [value]="texto()"
          (input)="texto.set($any($event.target).value)"
          (keydown)="aoTeclar($event)"
          (blur)="adicionar()"
          [attr.aria-describedby]="idCampo() + '-ajuda'"
          placeholder="Digite e pressione Enter"
          autocomplete="off"
        />
      </div>
      <small [id]="idCampo() + '-ajuda'" class="ajuda">Enter ou vírgula para adicionar. Máximo de {{ maximo() }}.</small>
      @if (sugestoesDisponiveis().length) {
        <div class="tag-input__sugestoes" role="group" aria-label="Tags sugeridas">
          <span class="ajuda">Sugestões:</span>
          @for (s of sugestoesDisponiveis(); track s) {
            <button type="button" class="botao botao--chip" (click)="adicionarValor(s)">+ {{ s }}</button>
          }
        </div>
      }
    </div>
  `,
})
export class TagInputComponent {
  readonly tags = model<string[]>([]);
  readonly rotulo = input('Tags (palavras-chave)');
  readonly idCampo = input('tags');
  readonly sugestoes = input<string[]>([]);
  readonly maximo = input(15);

  protected readonly texto = signal('');

  protected sugestoesDisponiveis(): string[] {
    return this.sugestoes().filter((s) => !this.tags().includes(normalizarTag(s)));
  }

  protected aoTeclar(evento: KeyboardEvent): void {
    if (evento.key === 'Enter' || evento.key === ',') {
      evento.preventDefault();
      this.adicionar();
    } else if (evento.key === 'Backspace' && !this.texto() && this.tags().length) {
      this.tags.update((t) => t.slice(0, -1));
    }
  }

  adicionar(): void {
    for (const parte of this.texto().split(',')) {
      this.adicionarValor(parte);
    }
    this.texto.set('');
  }

  adicionarValor(valor: string): void {
    const tag = normalizarTag(valor);
    if (tag && !this.tags().includes(tag) && this.tags().length < this.maximo()) {
      this.tags.update((t) => [...t, tag]);
    }
  }

  remover(tag: string): void {
    this.tags.update((t) => t.filter((x) => x !== tag));
  }
}
