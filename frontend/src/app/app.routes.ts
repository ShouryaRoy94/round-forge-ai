import { Routes } from '@angular/router';
import { authGuard } from './core/auth.guard';

export const routes: Routes = [
  { path: 'sign-in', loadComponent: () => import('./features/sign-in/sign-in.component').then(m => m.SignInComponent) },
  { path: 'dashboard', canActivate: [authGuard], loadComponent: () => import('./features/dashboard/dashboard.component').then(m => m.DashboardComponent) },
  { path: 'interviews/new', canActivate: [authGuard], loadComponent: () => import('./features/interview-setup/setup.component').then(m => m.SetupComponent) },
  { path: 'interviews/:id/setup', canActivate: [authGuard], loadComponent: () => import('./features/interview-setup/setup.component').then(m => m.SetupComponent) },
  { path: 'interviews/:id/report', canActivate: [authGuard], loadComponent: () => import('./features/report-card/report.component').then(m => m.ReportComponent) },
  { path: 'interviews/:id', canActivate: [authGuard], loadComponent: () => import('./features/live-interview/live.component').then(m => m.LiveComponent) },
  { path: '', pathMatch: 'full', redirectTo: 'dashboard' },
  { path: '**', redirectTo: 'dashboard' },
];
