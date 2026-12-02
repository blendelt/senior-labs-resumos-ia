import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { Disciplina } from '../../core/models';
import { DisciplinasPage } from './disciplinas.page';

const MATEMATICA: Disciplina = { id: 1, nome: 'Matemática', descricao: 'Exatas', criadoEm: '2026-01-01T00:00:00Z' };

describe('DisciplinasPage', () => {
  let fixture: ComponentFixture<DisciplinasPage>;
  let controle: HttpTestingController;
  let el: HTMLElement;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [DisciplinasPage],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
    fixture = TestBed.createComponent(DisciplinasPage);
    controle = TestBed.inject(HttpTestingController);
    el = fixture.nativeElement;
    fixture.detectChanges();
  });

  afterEach(() => controle.verify());

  it('lista as disciplinas vindas da API', async () => {
    controle.expectOne('/api/disciplinas').flush([MATEMATICA]);
    await fixture.whenStable();

    expect(el.querySelector('.grade h3')?.textContent).toContain('Matemática');
    expect(el.querySelector('a[href="/disciplinas/1"]')).not.toBeNull();
  });

  it('filtra as disciplinas pelo nome, sem diferenciar acentos', async () => {
    const ciencias: Disciplina = { id: 2, nome: 'Ciências', descricao: null, criadoEm: '2026-01-01T00:00:00Z' };
    controle.expectOne('/api/disciplinas').flush([ciencias, MATEMATICA]);
    await fixture.whenStable();

    const filtro = el.querySelector<HTMLInputElement>('#filtro-disciplinas')!;
    filtro.value = 'ciencia';
    filtro.dispatchEvent(new Event('input'));
    await fixture.whenStable();

    const nomes = Array.from(el.querySelectorAll('.grade h3')).map((h) => h.textContent?.trim());
    expect(nomes).toEqual(['Ciências']);
    expect(el.querySelector('#filtro-disciplinas-total')?.textContent).toContain('1 de 2');
  });

  it('mostra erro com opção de tentar de novo quando a lista não carrega', async () => {
    controle.expectOne('/api/disciplinas').flush(null, { status: 502, statusText: 'Bad Gateway' });
    await fixture.whenStable();

    expect(el.querySelector('[role="alert"]')?.textContent).toContain('Não foi possível carregar');
    expect(el.textContent).not.toContain('Nenhuma disciplina cadastrada');

    const tentar = Array.from(el.querySelectorAll('button')).find((b) => b.textContent?.includes('Tentar de novo'))!;
    tentar.click();
    controle.expectOne('/api/disciplinas').flush([MATEMATICA]);
    await fixture.whenStable();
    expect(el.querySelector('.grade h3')?.textContent).toContain('Matemática');
  });

  it('mostra estado vazio quando não há disciplinas', async () => {
    controle.expectOne('/api/disciplinas').flush([]);
    await fixture.whenStable();

    expect(el.querySelector('.vazio')?.textContent).toContain('Nenhuma disciplina');
  });

  it('não envia o formulário sem nome e exibe a mensagem de erro', async () => {
    controle.expectOne('/api/disciplinas').flush([]);
    await fixture.whenStable();

    el.querySelector<HTMLButtonElement>('button[type="submit"]')!.click();
    await fixture.whenStable();

    controle.expectNone({ method: 'POST', url: '/api/disciplinas' });
    expect(el.querySelector('#disciplina-nome')?.getAttribute('aria-invalid')).toBe('true');
    expect(el.querySelector('.erro-campo')?.textContent).toContain('Informe o nome');
  });

  it('cria a disciplina e recarrega a lista', async () => {
    controle.expectOne('/api/disciplinas').flush([]);
    await fixture.whenStable();

    const nome = el.querySelector<HTMLInputElement>('#disciplina-nome')!;
    nome.value = '  Matemática ';
    nome.dispatchEvent(new Event('input'));
    el.querySelector<HTMLButtonElement>('button[type="submit"]')!.click();

    const post = controle.expectOne({ method: 'POST', url: '/api/disciplinas' });
    expect(post.request.body).toEqual({ nome: 'Matemática', descricao: null });
    post.flush(MATEMATICA);

    controle.expectOne({ method: 'GET', url: '/api/disciplinas' }).flush([MATEMATICA]);
    await fixture.whenStable();
    expect(el.querySelector('.grade h3')?.textContent).toContain('Matemática');
  });
});
