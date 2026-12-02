import { DatePipe, DecimalPipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, OnInit, computed, inject, input, numberAttribute, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { campoInvalido } from '../../shared/forms/campo-invalido';
import { RouterLink } from '@angular/router';
import { finalize } from 'rxjs';
import { AulaApi, ExtracaoApi, IaApi, ResumoApi } from '../../core/api/api';
import { Aula, Extracao, OrigemResumo, ROTULO_ORIGEM, Resumo, ResumoGerado } from '../../core/models';
import { NotificacaoService } from '../../core/notificacao.service';
import { MarkdownComponent } from '../../shared/markdown/markdown.component';
import { TagInputComponent } from '../../shared/tag-input/tag-input.component';

type ModoAssistente = 'arquivo' | 'tema';

export const EXTENSOES_ACEITAS = ['.pdf', '.docx', '.txt'];
export const TAMANHO_MAXIMO_MB = 20;

/** Valida o arquivo no navegador antes do upload (o backend valida de novo pelo conteúdo). */
export function validarArquivo(arquivo: File): string | null {
  const nome = arquivo.name.toLowerCase();
  if (!EXTENSOES_ACEITAS.some((ext) => nome.endsWith(ext))) {
    return 'Formato não suportado. Envie um arquivo PDF, DOCX ou TXT.';
  }
  if (arquivo.size > TAMANHO_MAXIMO_MB * 1024 * 1024) {
    return `O arquivo deve ter no máximo ${TAMANHO_MAXIMO_MB} MB.`;
  }
  if (arquivo.size === 0) {
    return 'O arquivo está vazio.';
  }
  return null;
}

@Component({
  selector: 'app-resumo-editor-page',
  imports: [ReactiveFormsModule, RouterLink, TagInputComponent, MarkdownComponent, DatePipe, DecimalPipe],
  templateUrl: './resumo-editor.page.html',
})
export class ResumoEditorPage implements OnInit {
  /** Preenchido pelo parâmetro de rota :aulaId. */
  readonly aulaId = input.required({ transform: numberAttribute });

  private readonly aulaApi = inject(AulaApi);
  private readonly resumoApi = inject(ResumoApi);
  private readonly extracaoApi = inject(ExtracaoApi);
  private readonly iaApi = inject(IaApi);
  private readonly notificacoes = inject(NotificacaoService);
  private readonly fb = inject(NonNullableFormBuilder);

  protected readonly rotuloOrigem = ROTULO_ORIGEM;
  protected readonly extensoesAceitas = EXTENSOES_ACEITAS.join(',');

  protected readonly aula = signal<Aula | null>(null);
  protected readonly resumo = signal<Resumo | null>(null);
  protected readonly carregando = signal(true);
  protected readonly erroCarregamento = signal(false);
  protected readonly editando = signal(false);
  protected readonly salvando = signal(false);
  protected readonly preVisualizando = signal(false);

  // estado do editor
  protected readonly tags = signal<string[]>([]);
  protected readonly tagsSugeridas = signal<string[]>([]);
  protected readonly origem = signal<OrigemResumo>('MANUAL');
  protected readonly form = this.fb.group({
    titulo: ['', [Validators.required, Validators.maxLength(200)]],
    conteudo: ['', Validators.required],
  });

  // estado do assistente de IA
  protected readonly modo = signal<ModoAssistente>('arquivo');
  protected readonly extraindo = signal(false);
  protected readonly arrastando = signal(false);
  protected readonly extracao = signal<Extracao | null>(null);
  protected readonly erroArquivo = signal<string | null>(null);
  protected readonly gerando = signal(false);
  protected readonly ultimaGeracao = signal<ResumoGerado | null>(null);
  protected readonly tema = signal('');
  protected readonly ocupado = computed(() => this.extraindo() || this.gerando() || this.salvando());

  ngOnInit(): void {
    this.aulaApi.buscar(this.aulaId()).subscribe({
      next: (aula) => {
        this.aula.set(aula);
        this.carregarResumo();
      },
      error: () => {
        this.erroCarregamento.set(true);
        this.carregando.set(false);
      },
    });
  }

  protected iniciarEdicao(): void {
    const r = this.resumo();
    this.form.setValue({ titulo: r?.titulo ?? this.aula()?.titulo ?? '', conteudo: r?.conteudo ?? '' });
    this.tags.set(r?.tags ?? []);
    this.origem.set(r?.origem ?? 'MANUAL');
    this.tagsSugeridas.set([]);
    this.ultimaGeracao.set(null);
    this.preVisualizando.set(false);
    this.editando.set(true);
  }

  protected cancelarEdicao(): void {
    if (this.resumo()) {
      this.editando.set(false);
    } else {
      this.iniciarEdicao();
    }
  }

  protected readonly campoInvalido = campoInvalido;

  protected salvar(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    const { titulo, conteudo } = this.form.getRawValue();
    this.salvando.set(true);
    this.resumoApi
      .salvar(this.aulaId(), { titulo: titulo.trim(), conteudo, tags: this.tags(), origem: this.origem() })
      .pipe(finalize(() => this.salvando.set(false)))
      .subscribe((salvo) => {
        this.resumo.set(salvo);
        this.editando.set(false);
        this.extracao.set(null);
        this.notificacoes.sucesso('Resumo salvo.');
      });
  }

  protected excluirResumo(): void {
    if (!confirm('Excluir o resumo desta aula?')) {
      return;
    }
    this.resumoApi.excluir(this.aulaId()).subscribe(() => {
      this.resumo.set(null);
      this.notificacoes.sucesso('Resumo excluído.');
      this.iniciarEdicao();
    });
  }

  protected aoSelecionarArquivo(evento: Event): void {
    const campo = evento.target as HTMLInputElement;
    this.processarArquivo(campo.files?.[0], () => (campo.value = ''));
  }

  protected aoArrastarArquivo(evento: DragEvent): void {
    evento.preventDefault(); // sem isso o navegador abre o arquivo em vez de soltar na área
    this.arrastando.set(!this.ocupado());
  }

  protected aoSoltarArquivo(evento: DragEvent): void {
    evento.preventDefault();
    this.arrastando.set(false);
    if (!this.ocupado()) {
      this.processarArquivo(evento.dataTransfer?.files?.[0], () => undefined);
    }
  }

  private processarArquivo(arquivo: File | undefined, limparCampo: () => void): void {
    this.extracao.set(null);
    this.erroArquivo.set(null);
    if (!arquivo) {
      return;
    }
    const erro = validarArquivo(arquivo);
    if (erro) {
      this.erroArquivo.set(erro);
      limparCampo();
      return;
    }
    this.extraindo.set(true);
    this.extracaoApi
      .extrair(arquivo)
      .pipe(finalize(() => this.extraindo.set(false)))
      .subscribe({
        next: (resultado) => this.extracao.set(resultado),
        error: (e: unknown) => {
          limparCampo();
          if (e instanceof HttpErrorResponse && e.error?.detail) {
            this.erroArquivo.set(e.error.detail);
          }
        },
      });
  }

  protected resumirTextoExtraido(): void {
    const texto = this.extracao()?.texto;
    if (texto) {
      this.gerar(this.iaApi.resumirTexto(texto, this.aulaId()));
    }
  }

  protected usarTextoSemResumir(): void {
    const ext = this.extracao();
    if (ext) {
      this.form.controls.conteudo.setValue(ext.texto);
      this.form.controls.conteudo.markAsDirty();
      this.origem.set('MANUAL');
      this.focarEditor();
    }
  }

  protected gerarPorTema(): void {
    const tema = this.tema().trim();
    if (tema.length < 3) {
      this.notificacoes.info('Informe um tema com pelo menos 3 caracteres.');
      return;
    }
    // o tema pode ter várias linhas: o título sugerido usa só a primeira, curta o bastante para o campo
    const tituloSugerido = tema.split('\n')[0].trim().slice(0, 100);
    this.gerar(this.iaApi.gerarPorTema(tema, this.aulaId()), tituloSugerido);
  }

  private gerar(requisicao: ReturnType<IaApi['resumirTexto']>, tituloSugerido?: string): void {
    this.gerando.set(true);
    requisicao.pipe(finalize(() => this.gerando.set(false))).subscribe((gerado) => {
      this.ultimaGeracao.set(gerado);
      this.form.controls.conteudo.setValue(gerado.conteudo);
      this.form.controls.conteudo.markAsDirty();
      if (!this.form.controls.titulo.value.trim() && tituloSugerido) {
        this.form.controls.titulo.setValue(tituloSugerido);
      }
      this.origem.set(gerado.origem);
      this.tagsSugeridas.set(gerado.tagsSugeridas);
      if (!this.tags().length) {
        this.tags.set(gerado.tagsSugeridas);
      }
      this.notificacoes.sucesso('Resumo gerado! Revise o texto e clique em "Salvar resumo".');
      // mostra o resumo já formatado; para editar, o usuário volta em "Escrever"
      this.preVisualizando.set(true);
      setTimeout(() => document.getElementById('previa-resumo')?.focus());
    });
  }

  private carregarResumo(): void {
    this.resumoApi
      .buscarPorAula(this.aulaId())
      .pipe(finalize(() => this.carregando.set(false)))
      .subscribe({
        next: (r) => this.resumo.set(r),
        error: (e: unknown) => {
          if (e instanceof HttpErrorResponse && e.status === 404) {
            this.iniciarEdicao(); // aula ainda sem resumo: abre direto no editor
          } else {
            this.erroCarregamento.set(true);
          }
        },
      });
  }

  private focarEditor(): void {
    setTimeout(() => document.getElementById('resumo-conteudo')?.focus());
  }
}
