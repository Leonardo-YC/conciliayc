import { Routes } from '@angular/router';

export const routes: Routes = [
  {
    path: '',
    pathMatch: 'full',
    loadComponent: () =>
      import('./pages/cargar-archivos/cargar-archivos')
        .then((m) => m.CargarArchivos),
  },
  {
    path: 'conciliaciones/:id',
    loadComponent: () =>
      import('./pages/resultados/resultados')
        .then((m) => m.Resultados),
  },
  {
    path: '**',
    redirectTo: '/',
  },
];