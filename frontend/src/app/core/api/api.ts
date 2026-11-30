import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import {
  Aula,
  AulaRequest,
  Disciplina,
  DisciplinaRequest,
  Extracao,
  FiltroBusca,
  PaginaBusca,
  Resumo,
  ResumoGerado,
  ResumoRequest,
} from '../models';

/** Base relativa: em dev o proxy do Angular encaminha /api para o backend; em produção, o nginx. */
export const API = '/api';

@Injectable({ providedIn: 'root' })
export class DisciplinaApi {
  private readonly http = inject(HttpClient);

  listar(): Observable<Disciplina[]> {
    return this.http.get<Disciplina[]>(`${API}/disciplinas`);
  }

  buscar(id: number): Observable<Disciplina> {
    return this.http.get<Disciplina>(`${API}/disciplinas/${id}`);
  }

  criar(req: DisciplinaRequest): Observable<Disciplina> {
    return this.http.post<Disciplina>(`${API}/disciplinas`, req);
  }

  atualizar(id: number, req: DisciplinaRequest): Observable<Disciplina> {
    return this.http.put<Disciplina>(`${API}/disciplinas/${id}`, req);
  }

  excluir(id: number): Observable<void> {
    return this.http.delete<void>(`${API}/disciplinas/${id}`);
  }
}

@Injectable({ providedIn: 'root' })
export class AulaApi {
  private readonly http = inject(HttpClient);

  listar(disciplinaId: number): Observable<Aula[]> {
    return this.http.get<Aula[]>(`${API}/disciplinas/${disciplinaId}/aulas`);
  }

  buscar(id: number): Observable<Aula> {
    return this.http.get<Aula>(`${API}/aulas/${id}`);
  }

  criar(disciplinaId: number, req: AulaRequest): Observable<Aula> {
    return this.http.post<Aula>(`${API}/disciplinas/${disciplinaId}/aulas`, req);
  }

  atualizar(id: number, req: AulaRequest): Observable<Aula> {
    return this.http.put<Aula>(`${API}/aulas/${id}`, req);
  }

  excluir(id: number): Observable<void> {
    return this.http.delete<void>(`${API}/aulas/${id}`);
  }
}

@Injectable({ providedIn: 'root' })
export class ResumoApi {
  private readonly http = inject(HttpClient);

  buscarPorAula(aulaId: number): Observable<Resumo> {
    return this.http.get<Resumo>(`${API}/aulas/${aulaId}/resumo`);
  }

  salvar(aulaId: number, req: ResumoRequest): Observable<Resumo> {
    return this.http.put<Resumo>(`${API}/aulas/${aulaId}/resumo`, req);
  }

  excluir(aulaId: number): Observable<void> {
    return this.http.delete<void>(`${API}/aulas/${aulaId}/resumo`);
  }

  buscar(filtro: FiltroBusca): Observable<PaginaBusca> {
    return this.http.get<PaginaBusca>(`${API}/resumos`, { params: montarParametrosBusca(filtro) });
  }

  tags(): Observable<string[]> {
    return this.http.get<string[]>(`${API}/tags`);
  }
}

@Injectable({ providedIn: 'root' })
export class ExtracaoApi {
  private readonly http = inject(HttpClient);

  extrair(arquivo: File): Observable<Extracao> {
    const form = new FormData();
    form.append('arquivo', arquivo, arquivo.name);
    return this.http.post<Extracao>(`${API}/extracoes`, form);
  }
}

@Injectable({ providedIn: 'root' })
export class IaApi {
  private readonly http = inject(HttpClient);

  resumirTexto(texto: string, aulaId: number | null): Observable<ResumoGerado> {
    return this.http.post<ResumoGerado>(`${API}/ia/resumos/texto`, { texto, aulaId });
  }

  gerarPorTema(tema: string, aulaId: number | null): Observable<ResumoGerado> {
    return this.http.post<ResumoGerado>(`${API}/ia/resumos/tema`, { tema, aulaId });
  }
}

/** Converte o filtro em query params, omitindo valores vazios. */
export function montarParametrosBusca(filtro: FiltroBusca): HttpParams {
  let params = new HttpParams();
  if (filtro.q?.trim()) params = params.set('q', filtro.q.trim());
  if (filtro.disciplinaId != null) params = params.set('disciplinaId', filtro.disciplinaId);
  if (filtro.aulaId != null) params = params.set('aulaId', filtro.aulaId);
  for (const tag of filtro.tags ?? []) params = params.append('tags', tag);
  if (filtro.ordenacao) params = params.set('ordenacao', filtro.ordenacao);
  if (filtro.direcao) params = params.set('direcao', filtro.direcao);
  if (filtro.pagina != null) params = params.set('pagina', filtro.pagina);
  if (filtro.tamanho != null) params = params.set('tamanho', filtro.tamanho);
  return params;
}
