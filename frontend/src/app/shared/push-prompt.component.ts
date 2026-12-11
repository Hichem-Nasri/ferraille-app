import { ChangeDetectionStrategy, Component, Input, OnInit, inject } from '@angular/core';
import { AuthService } from '../core/auth.service';
import { PushService } from '../core/push.service';

@Component({
  selector: 'fr-push-prompt',
  standalone: true,
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (auth.isLoggedIn() || publishToken || dispatchToken) {
      @switch (push.state()) {
        @case ('off') {
          <div class="card card-pad row box">
            <span class="bell">🔔</span>
            <span class="stack grow">
              @if (forMessages) {
                <b>Sois prévenu dès qu'un client t'écrit</b>
                <span class="muted small">Une notification avec son et vibration sur ton téléphone, pour répondre avant les autres vendeurs.</span>
              } @else {
                <b>Reçois les demandes des clients</b>
                <span class="muted small">Une notification sur ton téléphone dès qu'un client cherche une pièce que tu as.</span>
              }
            </span>
            <button type="button" class="btn btn-lime" (click)="push.enable()">Activer</button>
          </div>
        }
        @case ('busy') {
          <div class="card card-pad row box"><span class="bell">🔔</span><span class="muted">Activation…</span></div>
        }
        @case ('ios-install') {
          <div class="card card-pad row box">
            <span class="bell">🔔</span>
            <span class="stack grow">
              <b>Notifications sur iPhone</b>
              <span class="muted small">Ouvre ferraille-tn.com dans Safari, touche « Partager » puis « Sur l'écran d'accueil ». Ouvre ensuite Ferraille depuis l'icône pour activer les notifications.</span>
            </span>
          </div>
        }
        @case ('denied') {
          <div class="card card-pad row box">
            <span class="bell">🔕</span>
            <span class="muted small grow">Les notifications sont bloquées pour ce site. Autorise-les dans les réglages du navigateur pour recevoir les demandes des clients.</span>
          </div>
        }
        @case ('on') {
          @if (showOn) {
            <div class="card card-pad row box on">
              <span class="bell">✅</span>
              <span class="muted small grow">Notifications activées sur cet appareil.</span>
              <button type="button" class="link" (click)="push.disable()">Désactiver</button>
            </div>
          }
        }
      }
    }
  `,
  styles: `
    .box { gap: 12px; align-items: center; border: 2px solid var(--green-soft, #e3f3e8); }
    .bell { font-size: 26px; flex-shrink: 0; }
    .grow { flex: 1; min-width: 0; }
    @media (max-width: 420px) { .box { flex-wrap: wrap; } .box .btn { width: 100%; } }
  `,
})
export class PushPromptComponent implements OnInit {
  @Input() forMessages = false;
  readonly auth = inject(AuthService);
  readonly push = inject(PushService);
  @Input() showOn = false;
  @Input() publishToken: string | null = null;
  @Input() dispatchToken: string | null = null;

  ngOnInit(): void {
    if (this.publishToken || this.dispatchToken) {
      this.push.setGuest({ publishToken: this.publishToken, dispatchToken: this.dispatchToken });
    }
    this.push.refresh();
  }
}
