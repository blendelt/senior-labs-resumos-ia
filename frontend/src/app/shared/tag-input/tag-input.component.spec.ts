import { ComponentFixture, TestBed } from '@angular/core/testing';
import { TagInputComponent, normalizarTag } from './tag-input.component';

describe('normalizarTag', () => {
  it('padroniza como o backend: minúsculas, sem # e sem espaços extras', () => {
    expect(normalizarTag('  #Função   Afim ')).toBe('função afim');
    expect(normalizarTag('x'.repeat(60))).toHaveLength(40);
  });
});

describe('TagInputComponent', () => {
  let fixture: ComponentFixture<TagInputComponent>;
  let el: HTMLElement;

  beforeEach(async () => {
    await TestBed.configureTestingModule({ imports: [TagInputComponent] }).compileComponents();
    fixture = TestBed.createComponent(TagInputComponent);
    el = fixture.nativeElement;
    await fixture.whenStable();
  });

  function campo(): HTMLInputElement {
    return el.querySelector('input')!;
  }

  async function digitarETeclar(texto: string, tecla: string): Promise<void> {
    campo().value = texto;
    campo().dispatchEvent(new Event('input'));
    campo().dispatchEvent(new KeyboardEvent('keydown', { key: tecla }));
    await fixture.whenStable();
  }

  it('adiciona tags com Enter e vírgula, sem duplicar', async () => {
    await digitarETeclar('Álgebra', 'Enter');
    await digitarETeclar('#álgebra, Funções', 'Enter');

    expect(fixture.componentInstance.tags()).toEqual(['álgebra', 'funções']);
    expect(el.querySelectorAll('li.tag')).toHaveLength(2);
  });

  it('remove pelo botão acessível e pelo Backspace com campo vazio', async () => {
    fixture.componentRef.setInput('tags', ['a', 'b', 'c']);
    await fixture.whenStable();

    const remover = el.querySelector<HTMLButtonElement>('button[aria-label="Remover tag b"]')!;
    remover.click();
    await fixture.whenStable();
    expect(fixture.componentInstance.tags()).toEqual(['a', 'c']);

    await digitarETeclar('', 'Backspace');
    expect(fixture.componentInstance.tags()).toEqual(['a']);
  });

  it('respeita o máximo de tags e mostra só sugestões ainda não usadas', async () => {
    fixture.componentRef.setInput('maximo', 2);
    fixture.componentRef.setInput('tags', ['a']);
    fixture.componentRef.setInput('sugestoes', ['a', 'b', 'c']);
    await fixture.whenStable();

    const sugestoes = Array.from(el.querySelectorAll('.tag-input__sugestoes button')).map((b) => b.textContent?.trim());
    expect(sugestoes).toEqual(['+ b', '+ c']);

    await digitarETeclar('b', 'Enter');
    await digitarETeclar('c', 'Enter');
    expect(fixture.componentInstance.tags()).toEqual(['a', 'b']);
  });

  it('associa o rótulo ao campo (acessibilidade)', () => {
    const label = el.querySelector('label')!;
    expect(label.getAttribute('for')).toBe(campo().id);
  });
});
