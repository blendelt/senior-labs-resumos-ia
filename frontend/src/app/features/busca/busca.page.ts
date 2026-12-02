import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Subject, debounceTime, finalize, switchMap } from 'rxjs';
import { AulaApi, DisciplinaApi, ResumoApi } from '../../core/api/api';
import { Aula, Direcao, Disciplina, FiltroBusca, Ordenacao, PaginaBusca, ROTULO_ORIGEM } from '../../core/models';
import { markdownParaTextoPlano } from '../../shared/markdown/markdown.component';
import { PedacoTexto, destacar, termosDaBusca } from '../../shared/texto/destaque';

const TAMANHO_PAGINA = 10;

@Component({
  selector: 'app-busca-page',
  imports: [RouterLink, DatePipe, DecimalPipe],
  templateUrl: './busca.page.html',
})
export class BuscaPage implements OnInit {
  private readonly resumoApi = inject(ResumoApi);
  private readonly disciplinaApi = inject(DisciplinaApi);
  private readonly aulaApi = inject(AulaApi);

  protected readonly rotuloOrigem = ROTULO_ORIGEM;

  protected readonly texto = signal('');
  protected readonly disciplinaId = signal<number | null>(null);
  protected readonly aulaId = signal<number | null>(null);
  protected readonly tagsSelecionadas = signal<string[]>([]);
  protected readonly ordenacao = signal<Ordenacao>('RELEVANCIA');
  protected readonly direcao = signal<Direcao>('DESC');
  protected readonly pagina = signal(0);

  protected readonly disciplinas = signal<Disciplina[]>([]);
  protected readonly aulas = signal<Aula[]>([]);
  protected readonly tagsDisponiveis = signal<string[]>([]);

  protected readonly resultado = signal<PaginaBusca | null>(null);
  protected readonly buscando = signal(false);
  protected readonly totalPaginas = computed(() => {
    const r = this.resultado();
    return r ? Math.max(1, Math.ceil(r.total / r.tamanhoPagina)) : 1;
  });

  private readonly termos = computed(() => termosDaBusca(this.texto()));

  private readonly gatilho = new Subject<FiltroBusca>();

  /** Trecho do resultado em texto corrido, com as palavras buscadas marcadas. */
  protected trechoDestacado(trecho: string): PedacoTexto[] {
    return destacar(markdownParaTextoPlano(trecho), this.termos());
  }

  ngOnInit(): void {
    this.disciplinaApi.listar().subscribe((d) => this.disciplinas.set(d));
    this.resumoApi.tags().subscribe((t) => this.tagsDisponiveis.set(t));
    this.gatilho
      .pipe(
        debounceTime(250),
        switchMap((filtro) => {
          this.buscando.set(true);
          return this.resumoApi.buscar(filtro).pipe(finalize(() => this.buscando.set(false)));
        }),
      )
      .subscribe((r) => this.resultado.set(r));
    this.buscar();
  }

  protected aoDigitar(valor: string): void {
    this.texto.set(valor);
    this.buscar(true);
  }

  protected aoMudarDisciplina(valor: string): void {
    const id = valor ? Number(valor) : null;
    this.disciplinaId.set(id);
    this.aulaId.set(null);
    this.aulas.set([]);
    if (id !== null) {
      this.aulaApi.listar(id).subscribe((a) => this.aulas.set(a));
    }
    this.buscar(true);
  }

  protected aoMudarAula(valor: string): void {
    this.aulaId.set(valor ? Number(valor) : null);
    this.buscar(true);
  }

  protected alternarTag(tag: string): void {
    this.tagsSelecionadas.update((t) => (t.includes(tag) ? t.filter((x) => x !== tag) : [...t, tag]));
    this.buscar(true);
  }

  protected aoMudarOrdenacao(valor: string): void {
    this.ordenacao.set(valor as Ordenacao);
    this.buscar(true);
  }

  protected aoMudarDirecao(valor: string): void {
    this.direcao.set(valor as Direcao);
    this.buscar(true);
  }

  protected irParaPagina(pagina: number): void {
    this.pagina.set(pagina);
    this.buscar();
  }

  protected limparFiltros(): void {
    this.texto.set('');
    this.disciplinaId.set(null);
    this.aulaId.set(null);
    this.aulas.set([]);
    this.tagsSelecionadas.set([]);
    this.ordenacao.set('RELEVANCIA');
    this.direcao.set('DESC');
    this.buscar(true);
  }

  /** Monta o filtro atual; ao mudar qualquer critério, volta para a primeira página. */
  filtroAtual(): FiltroBusca {
    return {
      q: this.texto(),
      disciplinaId: this.disciplinaId(),
      aulaId: this.aulaId(),
      tags: this.tagsSelecionadas(),
      ordenacao: this.ordenacao(),
      direcao: this.direcao(),
      pagina: this.pagina(),
      tamanho: TAMANHO_PAGINA,
    };
  }

  private buscar(reiniciarPagina = false): void {
    if (reiniciarPagina) {
      this.pagina.set(0);
    }
    this.gatilho.next(this.filtroAtual());
  }
}
