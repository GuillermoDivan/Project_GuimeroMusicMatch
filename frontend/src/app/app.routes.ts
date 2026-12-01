import { Routes } from '@angular/router';
import { authGuard } from './core/guards/auth.guard';
import { guestGuard } from './core/guards/guest.guard';
import { adminGuard } from './core/guards/admin.guard';
import { userGuard } from './core/guards/user.guard';

export const routes: Routes = [
  {
    path: '',
    pathMatch: 'full',
    canActivate: [guestGuard],
    loadComponent: () =>
      import('./features/auth/landing/landing.component').then(
        (component) => component.LandingComponent,
      ),
    title: 'MusicMatch | Afinidad musical',
  },
  {
    path: 'auth/login',
    canActivate: [guestGuard],
    loadComponent: () =>
      import('./features/auth/login/login.component').then((component) => component.LoginComponent),
    title: 'Entrar | MusicMatch',
  },
  {
    path: 'auth/registro',
    canActivate: [guestGuard],
    loadComponent: () =>
      import('./features/auth/register/register.component').then(
        (component) => component.RegisterComponent,
      ),
    title: 'Crear cuenta | MusicMatch',
  },
  {
    path: 'auth/forgot-password',
    canActivate: [guestGuard],
    loadComponent: () => import('./features/auth/password-recovery/forgot-password.component').then((component) => component.ForgotPasswordComponent),
    title: 'Recuperar contraseña | MusicMatch',
  },
  {
    path: 'auth/reset-password',
    canActivate: [guestGuard],
    loadComponent: () => import('./features/auth/password-recovery/reset-password.component').then((component) => component.ResetPasswordComponent),
    title: 'Nueva contraseña | MusicMatch',
  },
  {
    path: 'auth/callback',
    loadComponent: () =>
      import('./features/auth/callback/callback.component').then(
        (component) => component.CallbackComponent,
      ),
    title: 'Conectando | MusicMatch',
  },
  {
    path: 'onboarding',
    canActivate: [authGuard, userGuard],
    loadComponent: () =>
      import('./features/onboarding/onboarding.component').then(
        (component) => component.OnboardingComponent,
      ),
    title: 'Primeros pasos | MusicMatch',
  },
  {
    path: 'matches',
    canActivate: [authGuard, userGuard],
    loadComponent: () => import('./features/matching/match-list/match-list.component').then((component) => component.MatchListComponent),
    title: 'Descubrir | MusicMatch',
  },
  {
    path: 'matches/:id',
    canActivate: [authGuard, userGuard],
    loadComponent: () => import('./features/matching/match-detail/match-detail.component').then((component) => component.MatchDetailComponent),
    title: 'Perfil compatible | MusicMatch',
  },
  {
    path: 'chats',
    canActivate: [authGuard, userGuard],
    loadComponent: () => import('./features/chat/chat-list/chat-list.component').then((component) => component.ChatListComponent),
    title: 'Conversaciones | MusicMatch',
  },
  {
    path: 'chats/:id',
    canActivate: [authGuard, userGuard],
    loadComponent: () => import('./features/chat/chat-detail/chat-detail.component').then((component) => component.ChatDetailComponent),
    title: 'Conversación | MusicMatch',
  },
  {
    path: 'profile',
    canActivate: [authGuard, userGuard],
    loadComponent: () => import('./features/profile/profile.component').then((component) => component.ProfileComponent),
    title: 'Mi perfil | MusicMatch',
  },
  {
    path: 'admin/reports',
    canActivate: [authGuard, adminGuard],
    loadComponent: () => import('./features/admin/reports.component').then((component) => component.AdminReportsComponent),
    title: 'Moderación | MusicMatch',
  },
  {
    path: 'auth/admin-invitation',
    canActivate: [guestGuard],
    loadComponent: () => import('./features/auth/admin-invitation/admin-invitation.component').then((component) => component.AdminInvitationComponent),
    title: 'Invitación administrativa | MusicMatch',
  },
  {
    path: '**',
    loadComponent: () =>
      import('./shared/not-found/not-found.component').then(
        (component) => component.NotFoundComponent,
      ),
    title: 'Página no encontrada | MusicMatch',
  },
];
