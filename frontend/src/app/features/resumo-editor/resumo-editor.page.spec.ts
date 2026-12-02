import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { Aula, ResumoGerado } from '../../core/models';
import { ResumoEditorPage, validarArquivo } from './resumo-editor.page';

const AULA: Aula = {
  id: 3,
  disciplinaId: 1,
  disciplinaNome: 'Biologia',
  titulo: 'Fotossíntese',
  numero: 1,
  dataAula: null,
  possuiResumo: false,
  criadoEm: '2026-01-01T00:00:00Z',
};

describe('validarArquivo', () => {
  it('aceita PDF, DOCX e TXT e rejeita outros formatos, vazios e grandes', () => {
    expect(validarArquivo(new File(['x'], 'aula.PDF'))).toBeNull();
    expect(validarArquivo(new File(['x'], 'aula.docx'))).toBeNull();
    expect(validarArquivo(new File(['x'], 'foto.png'))).toContain('PDF, DOCX ou TXT');
    expect(validarArquivo(new File([], 'vazio.txt'))).toContain('vazio');
    const grande = new File(['x'], 'grande.pdf');
    Object.defineProperty(grande, 'size', { value: 21 * 1024 * 1024 });
    expect(validarArquivo(grande)).toContain('20 MB');
  });
});

describe('ResumoEditorPage', () => {
  let fixture: ComponentFixture<ResumoEditorPage>;
  let controle: HttpTestingController;
  let el: HTMLElement;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [ResumoEditorPage],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
    fixture = TestBed.createComponent(ResumoEditorPage);
    fixture.componentRef.setInput('aulaId', 3);
    controle = TestBed.inject(HttpTestingController);
    el = fixture.nativeElement;
    fixture.detectChanges();

    // aula existe, mas ainda não tem resumo (404) => abre direto no editor
    controle.expectOne('/api/aulas/3').flush(AULA);
    controle.expectOne('/api/aulas/3/resumo').flush(null, { status: 404, statusText: 'Not Found' });
    await fixture.whenStable();
  });

  afterEach(() => controle.verify());

  function botao(texto: string): HTMLButtonElement {
    const encontrado = Array.from(el.querySelectorAll<HTMLButtonElement>('button')).find(
      (b) => b.textContent?.trim() === texto,
    );
    if (!encontrado) throw new Error(`Botão "${texto}" não encontrado`);
    return encontrado;
  }

  it('abre o editor com o título da aula quando ainda não há resumo', () => {
    expect(el.querySelector('h1')?.textContent).toContain('Novo resumo');
    expect(el.querySelector<HTMLInputElement>('#resumo-titulo')?.value).toBe('Fotossíntese');
  });

  it('gera por tema, preenche conteúdo e tags e salva com a origem da IA', async () => {
    botao('A partir de um tema').click();
    await fixture.whenStable();

    const tema = el.querySelector<HTMLInputElement>('#tema')!;
    tema.value = 'Fase clara da fotossíntese';
    tema.dispatchEvent(new Event('input'));
    botao('Gerar resumo').click();

    const req = controle.expectOne('/api/ia/resumos/tema');
    expect(req.request.body).toEqual({ tema: 'Fase clara da fotossíntese', aulaId: 3 });
    const gerado: ResumoGerado = {
      conteudo: 'A luz é convertida em energia química.',
      tagsSugeridas: ['fotossíntese', 'botânica'],
      origem: 'IA_TEMA',
      blocosProcessados: 0,
      chamadasIa: 1,
      promptTokens: 10,
      replyTokens: 20,
      textoTruncado: false,
      duracaoMs: 1500,
    };
    req.flush(gerado);
    await fixture.whenStable();

    expect(el.querySelector<HTMLTextAreaElement>('#resumo-conteudo')?.value).toBe(gerado.conteudo);
    // depois de gerar, o resumo aparece já formatado na pré-visualização
    expect(el.querySelector('#previa-resumo')?.textContent).toContain('A luz é convertida em energia química.');
    expect(Array.from(el.querySelectorAll('.tag-input li.tag span')).map((s) => s.textContent)).toEqual([
      'fotossíntese',
      'botânica',
    ]);

    botao('Salvar resumo').click();
    const put = controle.expectOne({ method: 'PUT', url: '/api/aulas/3/resumo' });
    expect(put.request.body).toEqual({
      titulo: 'Fotossíntese',
      conteudo: gerado.conteudo,
      tags: ['fotossíntese', 'botânica'],
      origem: 'IA_TEMA',
    });
  });

  it('mostra a pré-visualização do texto extraído antes de resumir', async () => {
    const campo = el.querySelector<HTMLInputElement>('#arquivo')!;
    const arquivo = new File(['A fotossíntese ocorre nos cloroplastos.'], 'aula.txt', { type: 'text/plain' });
    Object.defineProperty(campo, 'files', { value: [arquivo] });
    campo.dispatchEvent(new Event('change'));

    controle.expectOne('/api/extracoes').flush({
      nomeArquivo: 'aula.txt',
      tipo: 'TXT',
      texto: 'A fotossíntese ocorre nos cloroplastos.',
      caracteres: 39,
      palavras: 5,
      truncado: false,
    });
    await fixture.whenStable();

    expect(el.querySelector<HTMLTextAreaElement>('#previa-texto')?.value).toContain('cloroplastos');
    botao('Resumir com IA').click();
    const req = controle.expectOne('/api/ia/resumos/texto');
    expect(req.request.body).toEqual({ texto: 'A fotossíntese ocorre nos cloroplastos.', aulaId: 3 });
  });

  it('rejeita no navegador um arquivo de formato inválido, sem chamar a API', async () => {
    const campo = el.querySelector<HTMLInputElement>('#arquivo')!;
    Object.defineProperty(campo, 'files', { value: [new File(['x'], 'foto.png')] });
    campo.dispatchEvent(new Event('change'));
    await fixture.whenStable();

    controle.expectNone('/api/extracoes');
    expect(el.querySelector('#arquivo-erro')?.textContent).toContain('PDF, DOCX ou TXT');
  });
});
