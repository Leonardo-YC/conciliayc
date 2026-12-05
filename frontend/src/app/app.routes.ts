import { Routes } from '@angular/router';

export const routes: Routes = [
  { path: '', pathMatch: 'full', title: 'Inicio | ConciliaYC', loadComponent: () => import('./pages/inicio/inicio').then(m => m.Inicio) },
  { path: 'conciliar', title: 'Nueva conciliación | ConciliaYC', loadComponent: () => import('./pages/cargar-archivos/cargar-archivos').then(m => m.CargarArchivos) },
  { path: 'demo', title: 'Demostración | ConciliaYC', loadComponent: () => import('./pages/demo/demo').then(m => m.Demo) },
  { path: 'acerca-de', title: 'Acerca del proyecto | ConciliaYC', loadComponent: () => import('./pages/acerca-de/acerca-de').then(m => m.AcercaDe) },
  { path: 'conciliaciones/:id', title: 'Resultados | ConciliaYC', loadComponent: () => import('./pages/resultados/resultados').then(m => m.Resultados) },
  { path: '**', redirectTo: '/?rutaNoEncontrada=1' },
];
