import { Component } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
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
              <a routerLink="/disciplinas" routerLinkActive="ativo" ariaCurrentWhenActive="page">Disciplinas</a>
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
export class App {}
