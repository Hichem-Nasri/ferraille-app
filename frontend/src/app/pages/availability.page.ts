import { ChangeDetectionStrategy, Component, Input, OnInit, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ApiService } from '../core/api.service';
import { AvailabilityPiece, AvailabilityView } from '../core/models';

@Component({
  selector: 'fr-availability-page',
  standalone: true,
  imports: [RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="page dispo" dir="rtl" lang="ar">
      @if (error()) {
        <div class="card card-pad stack">
          <h1 class="h1">الرابط هذا ما عادش صالح</h1>
          <span class="muted" dir="ltr">Ce lien n'est plus valable.</span>
          <a routerLink="/mes-annonces" class="btn btn-primary">إعلاناتي</a>
        </div>
      }
      @if (view(); as v) {
        <div class="card card-pad stack">
          <span class="brand" dir="ltr"><span class="mark">F</span>Ferraille</span>
          <h1 class="h1">عسلامة {{ v.sellerName }} 👋</h1>
          <span class="muted">هاذم القطع اللي حرفاء تواصلو معاك عليهم هالجمعة. قلّنا شنوّة اللي تباع، باش ما يعيطولكش على قطعة ما عادش موجودة.</span>
          <span class="muted small" dir="ltr">Indique les pièces vendues pour que les clients ne t'appellent plus pour rien.</span>
        </div>
        @if (!v.pieces.length) {
          <div class="card card-pad">ما فماش قطع باش تحدّثها 👍</div>
        }
        @for (p of v.pieces; track p.id) {
          <div class="card piece" [class.done]="p.answer">
            @if (p.photo) {
              <img [src]="p.photo" alt="" loading="lazy" />
            }
            <div class="info">
              <strong dir="auto">{{ p.title }}</strong>
              <span class="muted small">
                @if (p.price) { {{ p.price }} DT · }
                {{ p.contacts }} حريف تواصل
              </span>
              @if (p.answer === 'SOLD') {
                <span class="tag sold">💰 تباعت{{ p.via ? ' عن طريق Ferraille 🎉' : '' }}</span>
                <button type="button" class="link" [disabled]="busy()" (click)="send(p, false, null)">غلطت، مازالت عندي</button>
              } @else if (p.answer === 'AVAILABLE') {
                <span class="tag ok">✅ مازالت عندي</span>
                <button type="button" class="link" [disabled]="busy()" (click)="asking.set(p.id)">تباعت؟</button>
              }
              @if (!p.answer || asking() === p.id) {
                @if (asking() === p.id) {
                  <span class="q">الحريف جاك من Ferraille؟</span>
                  <div class="row">
                    <button type="button" class="btn btn-primary" [disabled]="busy()" (click)="send(p, true, true)">إيه، من Ferraille</button>
                    <button type="button" class="btn btn-ghost" [disabled]="busy()" (click)="send(p, true, false)">لا، من بلاصة أخرى</button>
                  </div>
                } @else {
                  <div class="row">
                    <button type="button" class="btn btn-ghost" [disabled]="busy()" (click)="send(p, false, null)">✅ مازالت عندي</button>
                    <button type="button" class="btn btn-primary" [disabled]="busy()" (click)="asking.set(p.id)">💰 تباعت</button>
                  </div>
                }
              }
            </div>
          </div>
        }
        @if (v.pieces.length && allAnswered(v)) {
          <div class="card card-pad stack thanks">
            <strong>يعطيك الصحة 🙏</strong>
            <span class="muted">القائمة متاعك نظيفة. إذا عندك قطع أخرى، انشرهم بلاش.</span>
            <a routerLink="/vendre" class="btn btn-primary">انشر قطعة</a>
          </div>
        }
      }
    </div>
  `,
  styles: [`
    .dispo { max-width: 560px; margin: 0 auto; display: flex; flex-direction: column; gap: 12px; padding: 16px; }
    .brand { display: inline-flex; align-items: center; gap: 8px; font-weight: 700; }
    .mark { display: inline-grid; place-items: center; width: 28px; height: 28px; border-radius: 8px; background: var(--primary, #0f7a45); color: #fff; }
    .small { font-size: 13px; }
    .piece { display: flex; gap: 12px; padding: 12px; align-items: flex-start; }
    .piece.done { opacity: .85; }
    .piece img { width: 84px; height: 84px; object-fit: cover; border-radius: 10px; flex: none; }
    .info { display: flex; flex-direction: column; gap: 6px; flex: 1; min-width: 0; }
    .row { display: flex; gap: 8px; flex-wrap: wrap; }
    .row .btn { flex: 1; }
    .q { font-weight: 600; }
    .tag { align-self: flex-start; padding: 2px 10px; border-radius: 999px; font-size: 13px; font-weight: 600; }
    .tag.sold { background: #c6f36b; color: #0b1f17; }
    .tag.ok { background: #e6f4ec; color: #0b5e35; }
    .link { align-self: flex-start; background: none; border: 0; padding: 0; color: var(--muted, #667); text-decoration: underline; font-size: 13px; cursor: pointer; }
    .thanks { border-color: var(--primary, #0f7a45); }
  `],
})
export class AvailabilityPage implements OnInit {
  @Input() token = '';

  private readonly api = inject(ApiService);

  readonly view = signal<AvailabilityView | null>(null);
  readonly error = signal(false);
  readonly busy = signal(false);
  readonly asking = signal<number | null>(null);

  ngOnInit(): void {
    this.api.availability(this.token).subscribe({
      next: (v) => this.view.set(v),
      error: () => this.error.set(true),
    });
  }

  send(piece: AvailabilityPiece, sold: boolean, via: boolean | null): void {
    this.busy.set(true);
    this.api.availabilityAnswer(this.token, piece.id, sold, via).subscribe({
      next: (v) => { this.view.set(v); this.asking.set(null); this.busy.set(false); },
      error: () => this.busy.set(false),
    });
  }

  allAnswered(v: AvailabilityView): boolean {
    return v.pieces.every((p) => p.answer);
  }
}
