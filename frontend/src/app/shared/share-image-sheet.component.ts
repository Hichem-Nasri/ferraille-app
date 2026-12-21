import { ChangeDetectionStrategy, Component, EventEmitter, Input, OnDestroy, OnInit, Output, signal } from '@angular/core';
import { ListingDetail } from '../core/models';
import { buildListingImage } from '../core/share-image';
import { IconComponent } from './icon.component';
import { buildShareCaption } from './share-caption';

@Component({
  selector: 'fr-share-image-sheet',
  standalone: true,
  imports: [IconComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="overlay" role="dialog" aria-modal="true" aria-label="Partager l'annonce" (click)="closed.emit()">
      <div class="sheet" (click)="$event.stopPropagation()">
        <span class="head">📣 Partage ta pièce</span>
        <span class="hint">Mets l'image sur ton <b>statut WhatsApp</b>, ta page et les <b>groupes Facebook</b> : les annonces partagées reçoivent plus de contacts.</span>
        @if (image(); as img) {
          <img [src]="img" alt="Image de l'annonce à partager" class="preview">
        } @else if (failed()) {
          <div class="wait">Impossible de créer l'image.</div>
        } @else {
          <div class="wait">Création de l'image…</div>
        }
        <div class="actions">
          @if (canShareFiles()) {
            <button type="button" class="btn btn-primary" (click)="share()"><fr-icon name="share" [size]="18" />Partager l'image</button>
          }
          @if (image(); as img) {
            <a class="btn btn-ghost" [href]="img" [attr.download]="'ferraille-' + listing.id + '.jpg'"><fr-icon name="download" [size]="18" />Télécharger l'image</a>
          }
          <button type="button" class="btn btn-ghost" (click)="copyText()">
            <fr-icon [name]="copied() ? 'check' : 'copy'" [size]="18" />{{ copied() ? 'Texte copié' : 'Copier le texte de la publication' }}
          </button>
          <button type="button" class="btn btn-ghost" (click)="closed.emit()">Fermer</button>
        </div>
      </div>
    </div>
  `,
  styles: `
    .overlay { position: fixed; inset: 0; z-index: 60; background: rgba(10, 24, 18, .6); display: flex; align-items: flex-end; justify-content: center; }
    .sheet { width: 100%; max-width: 520px; max-height: 94vh; overflow: auto; background: var(--white); border-radius: 22px 22px 0 0; padding: 18px 16px 22px; display: flex; flex-direction: column; gap: 10px; }
    .head { font-weight: 800; font-size: 18px; }
    .hint { font-size: 13px; color: var(--muted); line-height: 1.4; }
    .preview { width: 100%; max-height: 52vh; object-fit: contain; border-radius: 14px; background: var(--line-soft); }
    .wait { height: 200px; display: flex; align-items: center; justify-content: center; color: var(--muted); border-radius: 14px; background: var(--line-soft); }
    .actions { display: flex; flex-direction: column; gap: 8px; }
  `,
})
export class ShareImageSheetComponent implements OnInit, OnDestroy {
  @Input({ required: true }) listing!: ListingDetail;
  @Input() source = 'image-vendeur';
  @Output() readonly closed = new EventEmitter<void>();

  readonly image = signal<string | null>(null);
  readonly failed = signal(false);
  readonly copied = signal(false);
  private blob: Blob | null = null;

  ngOnInit(): void {
    buildListingImage(this.listing, `ferraille-tn.com/piece/${this.listing.id}`)
      .then((b) => {
        this.blob = b;
        this.image.set(URL.createObjectURL(b));
      })
      .catch(() => this.failed.set(true));
  }

  ngOnDestroy(): void {
    const url = this.image();
    if (url) {
      URL.revokeObjectURL(url);
    }
  }

  private link(): string {
    const origin = typeof location !== 'undefined' ? location.origin : 'https://ferraille-tn.com';
    return `${origin}/piece/${this.listing.id}/${this.listing.slug}?src=${this.source}`;
  }

  private file(): File | null {
    return this.blob ? new File([this.blob], `ferraille-${this.listing.id}.jpg`, { type: 'image/jpeg' }) : null;
  }

  canShareFiles(): boolean {
    const f = this.file();
    return !!f && typeof navigator !== 'undefined' && typeof navigator.canShare === 'function' && navigator.canShare({ files: [f] });
  }

  share(): void {
    const f = this.file();
    if (!f) {
      return;
    }
    navigator.share({ files: [f], text: buildShareCaption(this.listing, this.link()) }).catch(() => undefined);
  }

  copyText(): void {
    navigator.clipboard?.writeText(buildShareCaption(this.listing, this.link())).then(
      () => {
        this.copied.set(true);
        setTimeout(() => this.copied.set(false), 4000);
      },
      () => undefined,
    );
  }
}
