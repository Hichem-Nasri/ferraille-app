import { ChangeDetectionStrategy, Component, Input, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { errorMessage } from '../core/api.service';
import { AuthService } from '../core/auth.service';
import { IconComponent } from '../shared/icon.component';

@Component({
  selector: 'fr-forgot-password-page',
  standalone: true,
  imports: [FormsModule, RouterLink, IconComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="page">
      <a class="icon-btn" routerLink="/connexion" aria-label="Retour"><fr-icon name="chevron-left" /></a>
      <h1 class="h1">Mot de passe oublié</h1>
      <p class="muted lead">Écris l'email de ton compte : on t'envoie un lien pour choisir un nouveau mot de passe.</p>
      <p class="muted lead ar" dir="rtl">نسيت كلمة السر ؟ اكتب الإيمايل متاعك ونبعثولك رابط باش تختار كلمة سر جديدة.</p>

      @if (sent()) {
        <div class="card card-pad stack">
          <strong>Regarde ta boîte mail 📩</strong>
          <span>Si un compte existe avec <b>{{ email }}</b>, tu vas recevoir un lien dans quelques minutes. Pense à regarder dans les spams.</span>
          <span class="muted small">Le lien marche pendant 1 heure.</span>
          <a class="btn btn-ghost btn-block" routerLink="/connexion">Retour à la connexion</a>
        </div>
      } @else {
        @if (error()) { <div class="error">{{ error() }}</div> }
        <form class="card card-pad stack form" (ngSubmit)="submit()" #f="ngForm">
          <div class="field">
            <label for="email">Email</label>
            <input id="email" class="input" type="email" name="email" [(ngModel)]="email" required email autocomplete="email">
          </div>
          <button type="submit" class="btn btn-primary btn-block" [disabled]="f.invalid || loading()">
            {{ loading() ? 'Envoi…' : 'Recevoir le lien' }}
          </button>
        </form>
      }
    </div>
  `,
  styles: `
    .h1 { font-size: 26px; margin: 8px 0 0; }
    .lead { font-size: 15px; line-height: 1.5; margin: 0; }
    .ar { text-align: right; }
    .form { gap: 14px; }
  `,
})
export class ForgotPasswordPage implements OnInit {
  @Input('email') initialEmail?: string;

  private readonly auth = inject(AuthService);

  email = '';
  readonly loading = signal(false);
  readonly sent = signal(false);
  readonly error = signal<string | null>(null);

  ngOnInit(): void {
    this.email = this.initialEmail ?? '';
  }

  submit(): void {
    this.loading.set(true);
    this.error.set(null);
    this.auth.forgotPassword(this.email.trim()).subscribe({
      next: () => {
        this.loading.set(false);
        this.sent.set(true);
      },
      error: (e) => {
        this.loading.set(false);
        this.error.set(errorMessage(e));
      },
    });
  }
}
