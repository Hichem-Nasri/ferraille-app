import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';
import { NavigationEnd, Router } from '@angular/router';
import { filter } from 'rxjs';
import { FollowUp, FollowUpAnswer, FollowUpService } from '../core/follow-up.service';

@Component({
  selector: 'fr-follow-up',
  standalone: true,
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (entry(); as e) {
      <div class="sheet" role="dialog" aria-labelledby="fu-title">
        @if (thanks()) {
          <p class="thanks">Merci ! Ta réponse nous aide à garder sur Ferraille les vendeurs qui répondent. 🙏</p>
        } @else {
          <button type="button" class="close" (click)="dismiss(e)" aria-label="Fermer">✕</button>
          <span id="fu-title" class="q">Le vendeur <strong>{{ e.seller }}</strong> t'a répondu ?</span>
          <span class="muted small piece">{{ e.title }}</span>
          <div class="answers">
            <button type="button" class="btn ok" (click)="reply(e, 'BOUGHT')">✅ Oui, j'ai acheté</button>
            <button type="button" class="btn btn-ghost" (click)="reply(e, 'ANSWERED')">💬 Oui, mais pas acheté</button>
            <button type="button" class="btn btn-ghost" (click)="reply(e, 'NO_ANSWER')">❌ Non, pas de réponse</button>
          </div>
        }
      </div>
    }
  `,
  styles: `
    .sheet { position: fixed; left: 12px; right: 12px; bottom: 12px; z-index: 60; max-width: 520px; margin: 0 auto;
      background: #fff; border-radius: 18px; box-shadow: 0 10px 40px rgba(0,0,0,.25); padding: 18px 18px 16px;
      display: flex; flex-direction: column; gap: 8px; }
    .close { position: absolute; top: 8px; right: 10px; border: 0; background: none; font-size: 18px; cursor: pointer; color: #667; }
    .q { font-size: 17px; padding-right: 24px; }
    .piece { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
    .answers { display: flex; flex-direction: column; gap: 8px; margin-top: 4px; }
    .answers .btn { width: 100%; justify-content: center; }
    .ok { background: #0f7a45; color: #fff; border: 0; }
    .thanks { margin: 4px 0; font-size: 16px; }
  `,
})
export class FollowUpComponent implements OnInit {
  private readonly followUps = inject(FollowUpService);
  private readonly router = inject(Router);

  readonly entry = signal<FollowUp | null>(null);
  readonly thanks = signal(false);

  ngOnInit(): void {
    setTimeout(() => this.check(), 2500);
    this.router.events.pipe(filter((e) => e instanceof NavigationEnd)).subscribe(() => this.check());
  }

  reply(e: FollowUp, answer: FollowUpAnswer): void {
    this.followUps.answer(e, answer);
    this.thanks.set(true);
    setTimeout(() => {
      this.thanks.set(false);
      this.entry.set(null);
    }, 2500);
  }

  dismiss(e: FollowUp): void {
    this.followUps.close(e);
    this.entry.set(null);
  }

  private check(): void {
    if (this.entry() || this.router.url.startsWith('/admin') || this.staff()) {
      return;
    }
    this.entry.set(this.followUps.due());
  }

  private staff(): boolean {
    try {
      return localStorage.getItem('ferraille.staff') === '1';
    } catch {
      return false;
    }
  }
}
