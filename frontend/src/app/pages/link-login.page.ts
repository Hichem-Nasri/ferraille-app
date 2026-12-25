import { ChangeDetectionStrategy, Component, Input, OnInit, inject, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { errorMessage } from '../core/api.service';
import { AuthService } from '../core/auth.service';
import { safeReturn } from './login.page';

@Component({
  selector: 'fr-link-login-page',
  standalone: true,
  imports: [RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="page center">
      @if (error()) {
        <h1 class="h1">Lien expiré</h1>
        <p class="muted">{{ error() }}</p>
        <p class="muted ar" dir="rtl">الرابط هذا ما عادش يخدم. اكتبلنا على WhatsApp ونبعثولك رابط جديد، ولا ادخل بالإيمايل.</p>
        <a class="btn btn-primary btn-block" routerLink="/connexion">Se connecter</a>
        <a class="btn btn-ghost btn-block" routerLink="/">Retour à l'accueil</a>
      } @else {
        <p class="muted">Connexion…</p>
      }
    </div>
  `,
  styles: `
    .center { text-align: center; display: flex; flex-direction: column; gap: 12px; padding-top: 40px; }
    .h1 { font-size: 26px; }
    .ar { line-height: 1.6; }
  `,
})
export class LinkLoginPage implements OnInit {
  @Input() token = '';
  @Input() r?: string;

  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  readonly error = signal<string | null>(null);

  ngOnInit(): void {
    this.auth.loginWithLink(this.token).subscribe({
      next: () => this.router.navigateByUrl(safeReturn(this.r ?? '/mes-annonces'), { replaceUrl: true }),
      error: (e) => this.error.set(errorMessage(e)),
    });
  }
}
