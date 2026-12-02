export interface PedacoTexto {
  texto: string;
  destaque: boolean;
}

/** Minúsculas e sem acento, para comparar textos como "Ciências" e "ciencias". */
export function semAcento(valor: string): string {
  return valor.normalize('NFD').replace(/\p{Diacritic}/gu, '').toLowerCase();
}

/**
 * Termos da busca que valem destacar, sem acento. Ignora aspas, "OR", palavras excluídas ("-luz") e
 * termos curtos. Corta o final das palavras longas porque a busca do banco reduz ao radical:
 * "funcao" também acha "funções".
 */
export function termosDaBusca(consulta: string): string[] {
  return consulta
    .replace(/"/g, ' ')
    .split(/\s+/)
    .filter((t) => t.length >= 3 && !t.startsWith('-') && t.toLowerCase() !== 'or')
    .map((t) => {
      const termo = semAcento(t);
      return termo.length >= 5 ? termo.slice(0, -2) : termo;
    });
}

/**
 * Marca os termos dentro de um Markdown com {@code <mark>}. O marked mantém essa tag e o sanitizador do
 * Angular também, então o resumo completo aparece formatado e com as palavras buscadas destacadas.
 */
export function destacarMarkdown(markdown: string, termos: string[]): string {
  return destacar(markdown, termos)
    .map((p) => (p.destaque ? `<mark>${p.texto}</mark>` : p.texto))
    .join('');
}

/** Divide o texto em pedaços, marcando as palavras que começam com algum dos termos. */
export function destacar(texto: string, termos: string[]): PedacoTexto[] {
  if (!texto || !termos.length) {
    return texto ? [{ texto, destaque: false }] : [];
  }
  const pedacos: PedacoTexto[] = [];
  for (const parte of texto.split(/(\p{L}+)/u)) {
    if (!parte) {
      continue;
    }
    const destaque = termos.some((termo) => semAcento(parte).startsWith(termo));
    const anterior = pedacos.at(-1);
    if (anterior && anterior.destaque === destaque && !destaque) {
      anterior.texto += parte;
    } else {
      pedacos.push({ texto: parte, destaque });
    }
  }
  return pedacos;
}
