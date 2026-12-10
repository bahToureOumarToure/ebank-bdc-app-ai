import { Routes } from '@angular/router';
import { authGuard } from './core/guards/auth.guard';
import { roleGuard } from './core/guards/role.guard';

export const routes: Routes = [
  {
    path: '',
    pathMatch: 'full',
    redirectTo: 'accounts',
  },
  {
    path: 'login',
    loadComponent: () => import('./features/auth/login/login').then((m) => m.LoginComponent),
    title: 'Connexion — BDC Ebank',
  },
  {
    path: 'register',
    loadComponent: () =>
      import('./features/auth/register/register').then((m) => m.RegisterComponent),
    title: 'Inscription — BDC Ebank',
  },
  {
    path: 'auth/callback',
    loadComponent: () =>
      import('./features/auth/callback/callback').then((m) => m.AuthCallbackComponent),
    title: 'Authentification — BDC Ebank',
  },
  {
    path: 'onboarding',
    canActivate: [authGuard],
    loadComponent: () =>
      import('./features/auth/onboarding/onboarding').then((m) => m.OnboardingComponent),
    title: 'Finaliser mon profil — BDC Ebank',
  },
  {
    path: 'accounts',
    canActivate: [authGuard],
    loadComponent: () =>
      import('./features/accounts/account-list/account-list').then((m) => m.AccountListComponent),
    title: 'Mes comptes — BDC Ebank',
  },
  {
    path: 'accounts/open',
    canActivate: [authGuard],
    loadComponent: () =>
      import('./features/accounts/open-account/open-account').then((m) => m.OpenAccountComponent),
    title: 'Ouvrir un compte — BDC Ebank',
  },
  {
    path: 'accounts/:id',
    canActivate: [authGuard],
    loadComponent: () =>
      import('./features/accounts/account-detail/account-detail').then(
        (m) => m.AccountDetailComponent,
      ),
    title: 'Détail du compte — BDC Ebank',
  },
  {
    path: 'accounts/:id/operation',
    canActivate: [authGuard],
    loadComponent: () =>
      import('./features/accounts/account-operation/account-operation').then(
        (m) => m.AccountOperationComponent,
      ),
    title: 'Opération bancaire — BDC Ebank',
  },
  {
    path: 'chat',
    canActivate: [authGuard],
    loadComponent: () =>
      import('./features/chat/chat-page/chat-page').then((m) => m.ChatPageComponent),
    title: 'Assistant IA — BDC Ebank',
  },
  {
    path: 'admin/customers',
    canActivate: [authGuard, roleGuard('ADMIN')],
    loadComponent: () =>
      import('./features/customers/customer-list/customer-list').then(
        (m) => m.CustomerListComponent,
      ),
    title: 'Administration Clients — BDC Ebank',
  },
  {
    path: 'admin/accounts',
    canActivate: [authGuard, roleGuard('ADMIN')],
    loadComponent: () =>
      import('./features/admin/admin-accounts/admin-accounts').then(
        (m) => m.AdminAccountsComponent,
      ),
    title: 'Administration Comptes — BDC Ebank',
  },
  {
    path: '**',
    redirectTo: 'accounts',
  },
];
