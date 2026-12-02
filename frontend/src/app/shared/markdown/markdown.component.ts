import { Component, ViewEncapsulation, computed, input } from '@angular/core';
import { marked } from 'marked';

/**
 * Converte Markdown em HTML. O resultado passa pelo binding [innerHTML], que aplica o sanitizador
 * do Angular (remove <script>, atributos de evento, URLs "javascript:" etc.), então conteúdo
 * vindo da IA ou digitado pelo usuário não consegue injetar código na página.
 */
export function markdownParaHtml(texto: string | null | undefined): string {
  if (!texto?.trim()) {
    return '';
  }
  return marked.parse(texto, { async: false, gfm: true, breaks: true });
}

/** Remove a marcação Markdown para exibir um trecho como texto corrido (ex.: resultados de busca). */
export function markdownParaTextoPlano(texto: string | null | undefined): string {
  if (!texto) {
    return '';
  }
  return texto
    .replace(/^\s{0,3}#{1,6}\s+(.*?)\s*$/gm, (_, titulo: string) =>
      /[.!?:]$/.test(titulo) ? titulo : `${titulo}.`,
    ) // títulos: o ponto evita que o título grude na frase seguinte
    .replace(/^\s*>\s?/gm, '') // citações
    .replace(/^\s*([-*+]|\d+[.)])\s+/gm, '') // marcadores de lista
    .replace(/!?\[([^\]]*)\]\([^)]*\)/g, '$1') // links e imagens
    .replace(/(\*\*|__)(.+?)\1/g, '$2') // negrito
    .replace(/(\*|_)(\S.*?\S|\S)\1/g, '$2') // itálico
    .replace(/`([^`]*)`/g, '$1') // código
    .replace(/^\s*([-*_]\s*){3,}$/gm, '') // linhas horizontais
    .replace(/\s+/g, ' ')
    .trim();
}

@Component({
  selector: 'app-markdown',
  template: `<div class="markdown" [innerHTML]="html()"></div>`,
  encapsulation: ViewEncapsulation.None,
})
export class MarkdownComponent {
  readonly conteudo = input<string | null | undefined>('');

  protected readonly html = computed(() => markdownParaHtml(this.conteudo()));
}
