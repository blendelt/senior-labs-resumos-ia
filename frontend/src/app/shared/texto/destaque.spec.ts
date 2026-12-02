import { destacar, termosDaBusca } from './destaque';

describe('termosDaBusca', () => {
  it('ignora aspas, OR, exclusões e termos curtos, sem acento e reduzindo palavras longas', () => {
    expect(termosDaBusca('"Função afim" OR de -luz célula')).toEqual(['func', 'afim', 'celu']);
  });
});

describe('destacar', () => {
  it('marca as palavras que começam com o termo, sem diferenciar acento', () => {
    const pedacos = destacar('As funções e a célula.', termosDaBusca('funcao celula'));

    expect(pedacos.filter((p) => p.destaque).map((p) => p.texto)).toEqual(['funções', 'célula']);
    expect(pedacos.map((p) => p.texto).join('')).toBe('As funções e a célula.');
  });

  it('devolve o texto inteiro sem destaque quando não há termos', () => {
    expect(destacar('Texto qualquer', [])).toEqual([{ texto: 'Texto qualquer', destaque: false }]);
  });
});
