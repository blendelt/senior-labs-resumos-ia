import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { campoInvalido } from '../../shared/forms/campo-invalido';
import { semAcento } from '../../shared/texto/destaque';
import { RouterLink } from '@angular/router';
import { finalize } from 'rxjs';
import { DisciplinaApi } from '../../core/api/api';
import { Disciplina } from '../../core/models';
import { NotificacaoService } from '../../core/notificacao.service';

@Component({
  selector: 'app-disciplinas-page',
  imports: [ReactiveFormsModule, RouterLink],
  template: `
    <h1>Disciplinas</h1>

    <section class="cartao" aria-labelledby="titulo-form-disciplina">
      <h2 id="titulo-form-disciplina">{{ editandoId() ? 'Editar disciplina' : 'Nova disciplina' }}</h2>
      <form [formGroup]="form" (ngSubmit)="salvar()" novalidate>
        <div class="campos campos--2">
          <div class="campo">
            <label for="disciplina-nome">Nome <span aria-hidden="true">*</span></label>
            <input
              id="disciplina-nome"
              formControlName="nome"
              maxlength="120"
              required
              [attr.aria-invalid]="campoInvalido(form.controls.nome)"
              aria-describedby="disciplina-nome-erro"
            />
            @if (campoInvalido(form.controls.nome)) {
              <small id="disciplina-nome-erro" class="erro-campo">Informe o nome da disciplina.</small>
            }
          </div>
          <div class="campo">
            <label for="disciplina-descricao">Descrição</label>
            <input id="disciplina-descricao" formControlName="descricao" maxlength="500" />
          </div>
        </div>
        <div class="acoes">
          <button type="submit" class="botao botao--primario" [disabled]="salvando()">
            {{ salvando() ? 'Salvando…' : editandoId() ? 'Salvar alterações' : 'Adicionar disciplina' }}
          </button>
          @if (editandoId()) {
            <button type="button" class="botao" (click)="cancelarEdicao()">Cancelar</button>
          }
        </div>
      </form>
    </section>

    <section aria-labelledby="titulo-lista-disciplinas">
      <h2 id="titulo-lista-disciplinas" class="visualmente-oculto">Lista de disciplinas</h2>
      @if (carregando()) {
        <p role="status">Carregando disciplinas…</p>
      } @else if (erroCarregamento()) {
        <div class="vazio" role="alert">
          <p>Não foi possível carregar as disciplinas. Verifique a conexão e tente de novo.</p>
          <button type="button" class="botao" (click)="carregar()">Tentar de novo</button>
        </div>
      } @else if (!disciplinas().length) {
        <p class="vazio">Nenhuma disciplina cadastrada ainda. Comece adicionando uma acima.</p>
      } @else {
        <div class="filtro-lista">
          <label for="filtro-disciplinas">Filtrar por nome</label>
          <input
            id="filtro-disciplinas"
            type="search"
            placeholder="Ex.: matematica"
            [value]="filtro()"
            (input)="filtro.set($any($event.target).value)"
            aria-describedby="filtro-disciplinas-total"
          />
          <small id="filtro-disciplinas-total" class="texto-suave" role="status">
            @if (filtro().trim()) {
              {{ disciplinasFiltradas().length }} de {{ disciplinas().length }} disciplinas
            }
          </small>
        </div>
        @if (!disciplinasFiltradas().length) {
          <p class="vazio">Nenhuma disciplina com "{{ filtro().trim() }}" no nome.</p>
        }
        <ul class="grade">
          @for (d of disciplinasFiltradas(); track d.id) {
            <li class="cartao cartao--item">
              <h3><a [routerLink]="['/disciplinas', d.id]">{{ d.nome }}</a></h3>
              @if (d.descricao) {
                <p class="texto-suave">{{ d.descricao }}</p>
              }
              <div class="acoes">
                <a class="botao botao--pequeno" [routerLink]="['/disciplinas', d.id]">Ver aulas</a>
                <button type="button" class="botao botao--pequeno" (click)="editar(d)" [attr.aria-label]="'Editar ' + d.nome">
                  Editar
                </button>
                <button
                  type="button"
                  class="botao botao--pequeno botao--perigo"
                  (click)="excluir(d)"
                  [attr.aria-label]="'Excluir ' + d.nome"
                >
                  Excluir
                </button>
              </div>
            </li>
          }
        </ul>
      }
    </section>
  `,
})
export class DisciplinasPage implements OnInit {
  private readonly api = inject(DisciplinaApi);
  private readonly notificacoes = inject(NotificacaoService);
  private readonly fb = inject(NonNullableFormBuilder);

  protected readonly disciplinas = signal<Disciplina[]>([]);
  protected readonly carregando = signal(true);
  protected readonly erroCarregamento = signal(false);
  protected readonly salvando = signal(false);
  protected readonly editandoId = signal<number | null>(null);
  protected readonly filtro = signal('');

  /** Filtra pelo nome enquanto o usuário digita, sem diferenciar maiúsculas nem acentos. */
  protected readonly disciplinasFiltradas = computed(() => {
    const termo = semAcento(this.filtro().trim());
    return termo ? this.disciplinas().filter((d) => semAcento(d.nome).includes(termo)) : this.disciplinas();
  });

  protected readonly form = this.fb.group({
    nome: ['', [Validators.required, Validators.maxLength(120)]],
    descricao: ['', Validators.maxLength(500)],
  });

  ngOnInit(): void {
    this.carregar();
  }

  protected readonly campoInvalido = campoInvalido;

  protected salvar(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    const { nome, descricao } = this.form.getRawValue();
    const req = { nome: nome.trim(), descricao: descricao.trim() || null };
    const id = this.editandoId();
    this.salvando.set(true);
    (id ? this.api.atualizar(id, req) : this.api.criar(req))
      .pipe(finalize(() => this.salvando.set(false)))
      .subscribe(() => {
        this.notificacoes.sucesso(id ? 'Disciplina atualizada.' : 'Disciplina criada.');
        this.cancelarEdicao();
        this.carregar();
      });
  }

  protected editar(d: Disciplina): void {
    this.editandoId.set(d.id);
    this.form.setValue({ nome: d.nome, descricao: d.descricao ?? '' });
    document.getElementById('disciplina-nome')?.focus();
  }

  protected cancelarEdicao(): void {
    this.editandoId.set(null);
    this.form.reset({ nome: '', descricao: '' });
  }

  protected excluir(d: Disciplina): void {
    if (!confirm(`Excluir a disciplina "${d.nome}"? Todas as aulas e resumos dela também serão excluídos.`)) {
      return;
    }
    this.api.excluir(d.id).subscribe(() => {
      this.notificacoes.sucesso('Disciplina excluída.');
      this.carregar();
    });
  }

  protected carregar(): void {
    this.carregando.set(true);
    this.erroCarregamento.set(false);
    this.api
      .listar()
      .pipe(finalize(() => this.carregando.set(false)))
      .subscribe({
        next: (lista) => this.disciplinas.set(lista),
        // sem isso, uma falha de rede aparecia como "nenhuma disciplina cadastrada"
        error: () => this.erroCarregamento.set(true),
      });
  }
}
