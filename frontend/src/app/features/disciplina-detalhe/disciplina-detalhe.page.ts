import { DatePipe } from '@angular/common';
import { Component, OnInit, inject, input, numberAttribute, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { campoInvalido } from '../../shared/forms/campo-invalido';
import { RouterLink } from '@angular/router';
import { finalize, forkJoin } from 'rxjs';
import { AulaApi, DisciplinaApi } from '../../core/api/api';
import { Aula, Disciplina } from '../../core/models';
import { NotificacaoService } from '../../core/notificacao.service';

@Component({
  selector: 'app-disciplina-detalhe-page',
  imports: [ReactiveFormsModule, RouterLink, DatePipe],
  template: `
    <nav aria-label="Trilha de navegação" class="trilha">
      <a routerLink="/disciplinas">Disciplinas</a> <span aria-hidden="true">›</span>
      <span aria-current="page">{{ disciplina()?.nome ?? '…' }}</span>
    </nav>

    @if (naoEncontrada()) {
      <h1>Disciplina não encontrada</h1>
      <p><a routerLink="/disciplinas">Voltar para disciplinas</a></p>
    } @else {
      <h1>{{ disciplina()?.nome ?? 'Carregando…' }}</h1>
      @if (disciplina()?.descricao) {
        <p class="texto-suave">{{ disciplina()?.descricao }}</p>
      }

      <section class="cartao" aria-labelledby="titulo-form-aula">
        <h2 id="titulo-form-aula">{{ editandoId() ? 'Editar aula' : 'Nova aula' }}</h2>
        <form [formGroup]="form" (ngSubmit)="salvar()" novalidate>
          <div class="campos campos--3">
            <div class="campo campo--largo">
              <label for="aula-titulo">Título <span aria-hidden="true">*</span></label>
              <input
                id="aula-titulo"
                formControlName="titulo"
                maxlength="160"
                required
                placeholder="Ex.: Aula 03 – Funções"
                [attr.aria-invalid]="campoInvalido(form.controls.titulo)"
                aria-describedby="aula-titulo-erro"
              />
              @if (campoInvalido(form.controls.titulo)) {
                <small id="aula-titulo-erro" class="erro-campo">Informe o título da aula.</small>
              }
            </div>
            <div class="campo">
              <label for="aula-numero">Número</label>
              <input id="aula-numero" type="number" min="0" formControlName="numero" />
            </div>
            <div class="campo">
              <label for="aula-data">Data</label>
              <input id="aula-data" type="date" formControlName="dataAula" />
            </div>
          </div>
          <div class="acoes">
            <button type="submit" class="botao botao--primario" [disabled]="salvando()">
              {{ salvando() ? 'Salvando…' : editandoId() ? 'Salvar alterações' : 'Adicionar aula' }}
            </button>
            @if (editandoId()) {
              <button type="button" class="botao" (click)="cancelarEdicao()">Cancelar</button>
            }
          </div>
        </form>
      </section>

      <section aria-labelledby="titulo-aulas">
        <h2 id="titulo-aulas">Aulas</h2>
        @if (carregando()) {
          <p role="status">Carregando aulas…</p>
        } @else if (!aulas().length) {
          <p class="vazio">Nenhuma aula nesta disciplina ainda.</p>
        } @else {
          <ul class="lista">
            @for (a of aulas(); track a.id) {
              <li class="cartao cartao--linha">
                <div>
                  <h3>
                    @if (a.numero !== null) {
                      <span class="texto-suave">#{{ a.numero }}</span>
                    }
                    {{ a.titulo }}
                  </h3>
                  <p class="texto-suave">
                    @if (a.dataAula) {
                      {{ a.dataAula | date: 'dd/MM/yyyy' : 'UTC' }} ·
                    }
                    @if (a.possuiResumo) {
                      <span class="selo selo--ok">Com resumo</span>
                    } @else {
                      <span class="selo">Sem resumo</span>
                    }
                  </p>
                </div>
                <div class="acoes">
                  <a class="botao botao--pequeno botao--primario" [routerLink]="['/aulas', a.id, 'resumo']">
                    {{ a.possuiResumo ? 'Ver resumo' : 'Criar resumo' }}
                  </a>
                  <button type="button" class="botao botao--pequeno" (click)="editar(a)" [attr.aria-label]="'Editar ' + a.titulo">
                    Editar
                  </button>
                  <button
                    type="button"
                    class="botao botao--pequeno botao--perigo"
                    (click)="excluir(a)"
                    [attr.aria-label]="'Excluir ' + a.titulo"
                  >
                    Excluir
                  </button>
                </div>
              </li>
            }
          </ul>
        }
      </section>
    }
  `,
})
export class DisciplinaDetalhePage implements OnInit {
  /** Preenchido pelo parâmetro de rota :disciplinaId (withComponentInputBinding). */
  readonly disciplinaId = input.required({ transform: numberAttribute });

  private readonly disciplinaApi = inject(DisciplinaApi);
  private readonly aulaApi = inject(AulaApi);
  private readonly notificacoes = inject(NotificacaoService);
  private readonly fb = inject(NonNullableFormBuilder);

  protected readonly disciplina = signal<Disciplina | null>(null);
  protected readonly aulas = signal<Aula[]>([]);
  protected readonly carregando = signal(true);
  protected readonly salvando = signal(false);
  protected readonly naoEncontrada = signal(false);
  protected readonly editandoId = signal<number | null>(null);

  protected readonly form = this.fb.group({
    titulo: ['', [Validators.required, Validators.maxLength(160)]],
    numero: this.fb.control<number | null>(null, Validators.min(0)),
    dataAula: '',
  });

  ngOnInit(): void {
    forkJoin({ disciplina: this.disciplinaApi.buscar(this.disciplinaId()), aulas: this.aulaApi.listar(this.disciplinaId()) })
      .pipe(finalize(() => this.carregando.set(false)))
      .subscribe({
        next: ({ disciplina, aulas }) => {
          this.disciplina.set(disciplina);
          this.aulas.set(aulas);
        },
        error: () => this.naoEncontrada.set(true),
      });
  }

  protected readonly campoInvalido = campoInvalido;

  protected salvar(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    const { titulo, numero, dataAula } = this.form.getRawValue();
    const req = { titulo: titulo.trim(), numero: numero ?? null, dataAula: dataAula || null };
    const id = this.editandoId();
    this.salvando.set(true);
    (id ? this.aulaApi.atualizar(id, req) : this.aulaApi.criar(this.disciplinaId(), req))
      .pipe(finalize(() => this.salvando.set(false)))
      .subscribe(() => {
        this.notificacoes.sucesso(id ? 'Aula atualizada.' : 'Aula criada.');
        this.cancelarEdicao();
        this.recarregarAulas();
      });
  }

  protected editar(a: Aula): void {
    this.editandoId.set(a.id);
    this.form.setValue({ titulo: a.titulo, numero: a.numero, dataAula: a.dataAula ?? '' });
    document.getElementById('aula-titulo')?.focus();
  }

  protected cancelarEdicao(): void {
    this.editandoId.set(null);
    this.form.reset({ titulo: '', numero: null, dataAula: '' });
  }

  protected excluir(a: Aula): void {
    if (!confirm(`Excluir a aula "${a.titulo}"? O resumo dela também será excluído.`)) {
      return;
    }
    this.aulaApi.excluir(a.id).subscribe(() => {
      this.notificacoes.sucesso('Aula excluída.');
      this.recarregarAulas();
    });
  }

  private recarregarAulas(): void {
    this.aulaApi.listar(this.disciplinaId()).subscribe((aulas) => this.aulas.set(aulas));
  }
}
