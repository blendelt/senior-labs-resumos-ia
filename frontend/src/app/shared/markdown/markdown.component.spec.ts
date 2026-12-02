import { TestBed } from '@angular/core/testing';
import { MarkdownComponent, markdownParaHtml, markdownParaTextoPlano } from './markdown.component';

describe('markdownParaHtml', () => {
  it('converte títulos, listas e negrito em HTML', () => {
    const html = markdownParaHtml('## Visão geral\n\nTexto.\n\n- **Clorofila**: pigmento verde\n- Luz');

    expect(html).toContain('<h2>Visão geral</h2>');
    expect(html).toContain('<li><strong>Clorofila</strong>: pigmento verde</li>');
  });

  it('devolve vazio para conteúdo vazio', () => {
    expect(markdownParaHtml('   ')).toBe('');
    expect(markdownParaHtml(null)).toBe('');
  });
});

describe('markdownParaTextoPlano', () => {
  it('remove a marcação mantendo o texto', () => {
    expect(markdownParaTextoPlano('## Visão geral\nA **luz** vira _energia_.\n- item `um`')).toBe(
      'Visão geral. A luz vira energia. item um',
    );
  });
});

describe('MarkdownComponent', () => {
  it('renderiza o Markdown e remove scripts e atributos de evento', () => {
    TestBed.configureTestingModule({ imports: [MarkdownComponent] });
    const fixture = TestBed.createComponent(MarkdownComponent);
    fixture.componentRef.setInput(
      'conteudo',
      '## Título\n\n<script>window.invadido = true</script><img src="x" onerror="alert(1)">\n\n- item',
    );
    fixture.detectChanges();

    const el: HTMLElement = fixture.nativeElement;
    expect(el.querySelector('h2')?.textContent).toBe('Título');
    expect(el.querySelector('li')?.textContent).toBe('item');
    expect(el.querySelector('script')).toBeNull();
    expect(el.querySelector('img')?.getAttribute('onerror')).toBeNull();
  });
});
