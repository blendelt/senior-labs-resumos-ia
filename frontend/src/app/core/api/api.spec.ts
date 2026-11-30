import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { ExtracaoApi, ResumoApi, montarParametrosBusca } from './api';

describe('montarParametrosBusca', () => {
  it('inclui apenas os filtros preenchidos e repete o parâmetro de tags', () => {
    const params = montarParametrosBusca({
      q: '  função  ',
      disciplinaId: 2,
      aulaId: null,
      tags: ['álgebra', 'funções'],
      ordenacao: 'TAMANHO',
      direcao: 'ASC',
      pagina: 0,
      tamanho: 10,
    });

    expect(params.get('q')).toBe('função');
    expect(params.get('disciplinaId')).toBe('2');
    expect(params.has('aulaId')).toBe(false);
    expect(params.getAll('tags')).toEqual(['álgebra', 'funções']);
    expect(params.get('ordenacao')).toBe('TAMANHO');
    expect(params.get('pagina')).toBe('0');
  });

  it('omite texto vazio', () => {
    expect(montarParametrosBusca({ q: '   ' }).has('q')).toBe(false);
  });
});

describe('APIs HTTP', () => {
  let controle: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    controle = TestBed.inject(HttpTestingController);
  });

  afterEach(() => controle.verify());

  it('salva o resumo da aula com PUT', () => {
    TestBed.inject(ResumoApi)
      .salvar(5, { titulo: 'T', conteudo: 'C', tags: ['a'], origem: 'IA_TEXTO' })
      .subscribe();

    const req = controle.expectOne('/api/aulas/5/resumo');
    expect(req.request.method).toBe('PUT');
    expect(req.request.body).toEqual({ titulo: 'T', conteudo: 'C', tags: ['a'], origem: 'IA_TEXTO' });
    req.flush({});
  });

  it('envia o arquivo como multipart no campo "arquivo"', () => {
    const arquivo = new File(['conteúdo'], 'aula.txt', { type: 'text/plain' });
    TestBed.inject(ExtracaoApi).extrair(arquivo).subscribe();

    const req = controle.expectOne('/api/extracoes');
    expect(req.request.method).toBe('POST');
    expect((req.request.body as FormData).get('arquivo')).toBeInstanceOf(File);
    req.flush({});
  });
});
