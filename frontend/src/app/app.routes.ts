import { Routes } from '@angular/router';

export const routes: Routes = [
  { path: '', pathMatch: 'full', redirectTo: 'disciplinas' },
  {
    path: 'disciplinas',
    title: 'Disciplinas | Resumos de Aula',
    loadComponent: () => import('./features/disciplinas/disciplinas.page').then((m) => m.DisciplinasPage),
  },
  {
    path: 'disciplinas/:disciplinaId',
    title: 'Aulas | Resumos de Aula',
    loadComponent: () =>
      import('./features/disciplina-detalhe/disciplina-detalhe.page').then((m) => m.DisciplinaDetalhePage),
  },
  {
    path: 'aulas/:aulaId/resumo',
    title: 'Resumo da aula | Resumos de Aula',
    loadComponent: () => import('./features/resumo-editor/resumo-editor.page').then((m) => m.ResumoEditorPage),
  },
  {
    path: 'busca',
    title: 'Buscar resumos | Resumos de Aula',
    loadComponent: () => import('./features/busca/busca.page').then((m) => m.BuscaPage),
  },
  { path: '**', redirectTo: 'disciplinas' },
];
