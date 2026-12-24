import { ChangeDetectionStrategy, Component, Input, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { errorMessage } from '../core/api.service';
import { AuthService } from '../core/auth.service';

@Component({
  selector: 'fr-reset-password-page',
  standalone: true,
  imports: [FormsModule, RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="page">
      <h1 class="h1">Nouveau mot de passe</h1>
      <p class="muted lead">Choisis un mot de passe d'au moins 8 caractères. Tu seras connecté tout de suite après.</p>

      @if (error()) {
        <div class="error">{{ error() }}</div>
        @if (expired()) {
          <a class="btn btn-ghost btn-block" routerLink="/mot-de-passe-oublie">Recevoir un nouveau lien</a>
        }
      }
      <form class="card card-pad stack form" (ngSubmit)="submit()" #f="ngForm">
        <div class="field">
          <label for="password">Nouveau mot de passe</label>
          <input id="password" class="input" [type]="show() ? 'text' : 'password'" name="password" [(ngModel)]="password"
                 required minlength="8" maxlength="72" autocomplete="new-password">
        </div>
        <div class="field">
          <label for="confirm">Confirme le mot de passe</label>
          <input id="confirm" class="input" [type]="show() ? 'text' : 'password'" name="confirm" [(ngModel)]="confirm"
                 required autocomplete="new-password">
        </div>
        <label class="show small"><input type="checkbox" [checked]="show()" (change)="show.set(!show())"> Afficher le mot de passe</label>
        @if (confirm && password !== confirm) { <span class="mismatch small">Les deux mots de passe ne sont pas pareils.</span> }
        <button type="submit" class="btn btn-primary btn-block" [disabled]="f.invalid || password !== confirm || loading()">
          {{ loading() ? 'Enregistrement…' : 'Enregistrer et me connecter' }}
        </button>
      </form>
    </div>
  `,
  styles: `
    .h1 { font-size: 26px; margin: 8px 0 0; }
    .lead { font-size: 15px; line-height: 1.5; margin: 0; }
    .form { gap: 14px; }
    .show { display: flex; align-items: center; gap: 8px; }
    .mismatch { color: var(--warn); }
  `,
})
export class ResetPasswordPage {
  @Input() token = '';

  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  password = '';
  confirm = '';
  readonly loading = signal(false);
  readonly show = signal(false);
  readonly error = signal<string | null>(null);
  readonly expired = signal(false);

  submit(): void {
    this.loading.set(true);
    this.error.set(null);
    this.auth.resetPassword(this.token, this.password).subscribe({
      next: (r) => this.router.navigate(r.user.hasContact ? ['/mes-annonces'] : ['/profil'], r.user.hasContact ? {} : { queryParams: { bienvenue: 1 } }),
      error: (e) => {
        this.loading.set(false);
        this.error.set(errorMessage(e));
        this.expired.set(e?.status === 400);
      },
    });
  }
}
