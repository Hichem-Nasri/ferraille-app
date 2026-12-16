import { ChangeDetectionStrategy, Component, Input, OnInit, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ApiService } from '../core/api.service';
import { FollowUpView } from '../core/models';

type Answer = 'BOUGHT' | 'ANSWERED' | 'NO_ANSWER';

@Component({
  selector: 'fr-follow-up-page',
  standalone: true,
  imports: [RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="page follow">
      @if (error()) {
        <div class="card card-pad stack">
          <h1 class="h1">Lien invalide</h1>
          <span class="muted">Ce lien de suivi n'existe plus.</span>
          <a routerLink="/demandes" class="btn btn-primary">Voir les demandes</a>
        </div>
      }
      @if (view(); as v) {
        <div class="card card-pad stack">
          <span class="brand"><span class="mark">F</span>Ferraille</span>
          <h1 class="h1">Tu as trouvé ta pièce ?</h1>
          <span class="muted">{{ v.sellerName }} t'a répondu pour : <strong>{{ v.piece }}</strong></span>
        </div>
        @if (v.answer) {
          <div class="card card-pad stack ok">
            <strong>{{ thanks(v.answer) }}</strong>
            <a routerLink="/demandes" class="btn btn-ghost">Demander une autre pièce</a>
          </div>
        } @else {
          <div class="stack gap12">
            <button type="button" class="btn btn-primary btn-block" [disabled]="busy()" (click)="send('BOUGHT')">✅ Oui, je l'ai achetée</button>
            <button type="button" class="btn btn-ghost btn-block" [disabled]="busy()" (click)="send('ANSWERED')">💬 On s'est parlé, pas encore acheté</button>
            <button type="button" class="btn btn-ghost btn-block" [disabled]="busy()" (click)="send('NO_ANSWER')">❌ Je n'ai pas réussi à le joindre</button>
          </div>
        }
      }
    </div>
  `,
  styles: [`
    .follow { max-width: 520px; margin: 0 auto; display: flex; flex-direction: column; gap: 16px; padding: 16px; }
    .brand { display: inline-flex; align-items: center; gap: 8px; font-weight: 700; }
    .mark { display: inline-grid; place-items: center; width: 28px; height: 28px; border-radius: 8px; background: var(--primary, #1f7a4d); color: #fff; }
    .gap12 { gap: 12px; }
    .ok { border-color: var(--primary, #1f7a4d); }
  `],
})
export class FollowUpPage implements OnInit {
  @Input() token = '';

  private readonly api = inject(ApiService);

  readonly view = signal<FollowUpView | null>(null);
  readonly error = signal(false);
  readonly busy = signal(false);

  ngOnInit(): void {
    this.api.followUp(this.token).subscribe({
      next: (v) => this.view.set(v),
      error: () => this.error.set(true),
    });
  }

  send(answer: Answer): void {
    this.busy.set(true);
    this.api.followUpAnswer(this.token, answer).subscribe({
      next: (v) => { this.view.set({ ...v, answer: v.answer ?? answer }); this.busy.set(false); },
      error: () => this.busy.set(false),
    });
  }

  thanks(answer: Answer): string {
    if (answer === 'BOUGHT') {
      return 'Bravo, et merci ! Ça nous aide énormément 🎉';
    }
    if (answer === 'ANSWERED') {
      return 'Merci ! On espère que vous allez conclure.';
    }
    return 'Merci, on va relancer d’autres vendeurs pour ta pièce.';
  }
}
