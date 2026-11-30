import { HttpClient, HttpErrorResponse, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { erroHttpInterceptor, mensagemDeErro } from './erro-http';
import { NotificacaoService } from './notificacao.service';

describe('mensagemDeErro', () => {
  const erro = (status: number, error: unknown) => new HttpErrorResponse({ status, error });

  it('usa os erros de validação do ProblemDetail', () => {
    expect(mensagemDeErro(erro(400, { title: 'Dados inválidos', erros: { nome: 'O nome é obrigatório' } }))).toBe(
      'O nome é obrigatório',
    );
  });

  it('usa o detail e depois o title', () => {
    expect(mensagemDeErro(erro(504, { title: 'Timeout', detail: 'A IA demorou' }))).toBe('A IA demorou');
    expect(mensagemDeErro(erro(409, { title: 'Conflito' }))).toBe('Conflito');
  });

  it('trata servidor fora do ar e erros sem corpo', () => {
    expect(mensagemDeErro(erro(0, null))).toContain('Não foi possível conectar');
    expect(mensagemDeErro(erro(500, null))).toBe('Erro 500 ao comunicar com o servidor.');
    expect(mensagemDeErro(new Error('x'))).toBe('Ocorreu um erro inesperado.');
  });
});

describe('erroHttpInterceptor', () => {
  let http: HttpClient;
  let controle: HttpTestingController;
  let notificacoes: NotificacaoService;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(withInterceptors([erroHttpInterceptor])), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpClient);
    controle = TestBed.inject(HttpTestingController);
    notificacoes = TestBed.inject(NotificacaoService);
  });

  afterEach(() => controle.verify());

  it('mostra um toast de erro e repassa o erro para quem chamou', () => {
    let recebido: unknown;
    http.get('/api/x').subscribe({ error: (e) => (recebido = e) });

    controle.expectOne('/api/x').flush({ detail: 'Falhou' }, { status: 502, statusText: 'Bad Gateway' });

    expect(notificacoes.notificacoes().map((n) => n.mensagem)).toEqual(['Falhou']);
    expect((recebido as HttpErrorResponse).status).toBe(502);
  });

  it('não mostra toast para 404 (tratado pela tela)', () => {
    http.get('/api/aulas/1/resumo').subscribe({ error: () => undefined });

    controle.expectOne('/api/aulas/1/resumo').flush(null, { status: 404, statusText: 'Not Found' });

    expect(notificacoes.notificacoes()).toEqual([]);
  });
});
