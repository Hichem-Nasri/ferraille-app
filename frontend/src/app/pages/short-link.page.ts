import { ChangeDetectionStrategy, Component, Input, OnInit, inject, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Router, RouterLink } from '@angular/router';

@Component({
  selector: 'fr-short-link-page',
  standalone: true,
  imports: [RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="page">
      @if (error()) {
        <div class="card card-pad stack">
          <span class="strong">Ce lien n'existe plus.</span>
          <a routerLink="/messages" class="btn btn-primary">Voir mes messages</a>
        </div>
      } @else {
        <div class="empty">Ouverture du message…</div>
      }
    </div>
  `,
})
export class ShortLinkPage implements OnInit {
  @Input() code = '';

  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);
  readonly error = signal(false);

  ngOnInit(): void {
    this.http.get<{ url: string }>(`/api/n/${encodeURIComponent(this.code)}`).subscribe({
      next: (r) => {
        if (r.url.startsWith('/') && !r.url.startsWith('//')) {
          this.router.navigateByUrl(r.url, { replaceUrl: true });
        } else {
          this.error.set(true);
        }
      },
      error: () => this.error.set(true),
    });
  }
}
