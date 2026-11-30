export interface Disciplina {
  id: number;
  nome: string;
  descricao: string | null;
  criadoEm: string;
}

export interface DisciplinaRequest {
  nome: string;
  descricao: string | null;
}

export interface Aula {
  id: number;
  disciplinaId: number;
  disciplinaNome: string;
  titulo: string;
  numero: number | null;
  dataAula: string | null;
  possuiResumo: boolean;
  criadoEm: string;
}

export interface AulaRequest {
  titulo: string;
  numero: number | null;
  dataAula: string | null;
}

export type OrigemResumo = 'MANUAL' | 'IA_TEXTO' | 'IA_TEMA';

export interface Resumo {
  id: number;
  aulaId: number;
  aulaTitulo: string;
  disciplinaId: number;
  disciplinaNome: string;
  titulo: string;
  conteudo: string;
  tags: string[];
  origem: OrigemResumo;
  tamanho: number;
  criadoEm: string;
  atualizadoEm: string;
}

export interface ResumoRequest {
  titulo: string;
  conteudo: string;
  tags: string[];
  origem: OrigemResumo;
}

export type Ordenacao = 'RELEVANCIA' | 'DATA' | 'TAMANHO';
export type Direcao = 'ASC' | 'DESC';

export interface FiltroBusca {
  q?: string;
  disciplinaId?: number | null;
  aulaId?: number | null;
  tags?: string[];
  ordenacao?: Ordenacao;
  direcao?: Direcao;
  pagina?: number;
  tamanho?: number;
}

export interface ResumoItemBusca {
  id: number;
  titulo: string;
  trecho: string;
  tags: string[];
  origem: OrigemResumo;
  tamanho: number;
  aulaId: number;
  aulaTitulo: string;
  disciplinaId: number;
  disciplinaNome: string;
  atualizadoEm: string;
  relevancia: number;
}

export interface PaginaBusca {
  itens: ResumoItemBusca[];
  total: number;
  pagina: number;
  tamanhoPagina: number;
}

export interface Extracao {
  nomeArquivo: string;
  tipo: 'PDF' | 'DOCX' | 'TXT';
  texto: string;
  caracteres: number;
  palavras: number;
  truncado: boolean;
}

export interface ResumoGerado {
  conteudo: string;
  tagsSugeridas: string[];
  origem: OrigemResumo;
  blocosProcessados: number;
  chamadasIa: number;
  promptTokens: number;
  replyTokens: number;
  textoTruncado: boolean;
  duracaoMs: number;
}

/** Corpo de erro RFC 7807 retornado pela API. */
export interface ProblemDetail {
  title?: string;
  detail?: string;
  status?: number;
  erros?: Record<string, string>;
}

export const ROTULO_ORIGEM: Record<OrigemResumo, string> = {
  MANUAL: 'Escrito manualmente',
  IA_TEXTO: 'Gerado por IA a partir de arquivo/texto',
  IA_TEMA: 'Gerado por IA a partir de tema',
};
