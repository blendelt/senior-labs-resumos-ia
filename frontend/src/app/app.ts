import { Component, computed, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { NavigationEnd, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { filter, map } from 'rxjs';
import { ToastComponent } from './shared/toast/toast.component';

@Component({
  selector: 'app-root',
  imports: [RouterOutlet, RouterLink, RouterLinkActive, ToastComponent],
  template: `
    <a class="pular-conteudo" href="#conteudo">Pular para o conteúdo</a>
    <header class="topo">
      <div class="container topo__interno">
        <a routerLink="/disciplinas" class="marca"><span aria-hidden="true">📚</span> Resumos de Aula</a>
        <nav aria-label="Navegação principal">
          <ul class="menu">
            <li>
              <a
                routerLink="/disciplinas"
                routerLinkActive="ativo"
                ariaCurrentWhenActive="page"
                [class.ativo]="emAula()"
                >Disciplinas</a
              >
            </li>
            <li><a routerLink="/busca" routerLinkActive="ativo" ariaCurrentWhenActive="page">Buscar</a></li>
          </ul>
        </nav>
      </div>
    </header>
    <main id="conteudo" class="container" tabindex="-1">
      <router-outlet />
    </main>
    <app-toast />
  `,
})
export class App {
  private readonly router = inject(Router);
  private readonly url = toSignal(
    this.router.events.pipe(
      filter((e) => e instanceof NavigationEnd),
      map(() => this.router.url),
    ),
    { initialValue: this.router.url },
  );

  /** A tela do resumo fica dentro de uma disciplina, então o menu "Disciplinas" continua marcado. */
  protected readonly emAula = computed(() => this.url().startsWith('/aulas/'));
}
