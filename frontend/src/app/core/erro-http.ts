import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError, throwError } from 'rxjs';
import { ProblemDetail } from './models';
import { NotificacaoService } from './notificacao.service';

/** Extrai uma mensagem amigável (pt-BR) de um erro HTTP, usando o ProblemDetail da API quando houver. */
export function mensagemDeErro(erro: unknown): string {
  if (!(erro instanceof HttpErrorResponse)) {
    return 'Ocorreu um erro inesperado.';
  }
  if (erro.status === 0) {
    return 'Não foi possível conectar ao servidor. Verifique se o backend está em execução.';
  }
  const problema = erro.error as ProblemDetail | null;
  if (problema && typeof problema === 'object') {
    const erros = problema.erros ? Object.values(problema.erros) : [];
    if (erros.length) {
      return erros.join(' ');
    }
    if (problema.detail) {
      return problema.detail;
    }
    if (problema.title) {
      return problema.title;
    }
  }
  if (erro.status === 413) {
    return 'Arquivo muito grande.';
  }
  return `Erro ${erro.status} ao comunicar com o servidor.`;
}

/**
 * Mostra um toast para qualquer erro HTTP, exceto 404 (tratado nas telas, ex.: aula ainda sem resumo).
 * O erro continua sendo propagado para quem fez a requisição.
 */
export const erroHttpInterceptor: HttpInterceptorFn = (req, next) => {
  const notificacoes = inject(NotificacaoService);
  return next(req).pipe(
    catchError((erro: unknown) => {
      if (!(erro instanceof HttpErrorResponse && erro.status === 404)) {
        notificacoes.erro(mensagemDeErro(erro));
      }
      return throwError(() => erro);
    }),
  );
};
