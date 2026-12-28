import { ChangeDetectionStrategy, Component, ElementRef, Input, OnDestroy, OnInit, computed, inject, signal, viewChild } from '@angular/core';
import { HttpEventType } from '@angular/common/http';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { ApiService, errorMessage } from '../core/api.service';
import { AuthService } from '../core/auth.service';
import { TranslatePipe } from '../core/i18n';
import { ListingSummary, SellerStories, StoryItem } from '../core/models';

const SEEN_KEY = 'ferraille.stories.vues';
const PHOTO_MS = 5000;

function readSeen(): Set<number> {
  try {
    const raw = localStorage.getItem(SEEN_KEY);
    return new Set(raw ? (JSON.parse(raw) as number[]) : []);
  } catch {
    return new Set();
  }
}

function writeSeen(seen: Set<number>): void {
  try {
    localStorage.setItem(SEEN_KEY, JSON.stringify([...seen].slice(-300)));
  } catch {
    return;
  }
}

function ago(iso: string): string {
  const minutes = Math.max(1, Math.round((Date.now() - new Date(iso).getTime()) / 60000));
  return minutes < 60 ? `${minutes} min` : `${Math.round(minutes / 60)} h`;
}

@Component({
  selector: 'fr-stories-bar',
  standalone: true,
  imports: [FormsModule, RouterLink, TranslatePipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (groups().length || (canPost() && !sellerId)) {
      <div class="bar" role="list">
        @if (canPost() && !sellerId) {
          <button type="button" class="bubble" role="listitem" (click)="openComposer()">
            <span class="ring add"><span class="face plus">+</span></span>
            <span class="name">{{ 'Ma story' | t }}</span>
          </button>
        }
        @for (g of ordered(); track g.sellerId; let i = $index) {
          <button type="button" class="bubble" role="listitem" (click)="open(i)">
            <span class="ring" [class.seen]="allSeen(g)">
              <span class="face" [style.background-image]="g.avatarUrl ? 'url(' + g.avatarUrl + ')' : null">
                @if (!g.avatarUrl) { {{ initial(g.sellerName) }} }
              </span>
            </span>
            <span class="name">{{ g.sellerName }}</span>
          </button>
        }
      </div>
    }

    @if (current(); as s) {
      <div class="viewer" role="dialog" aria-modal="true" [attr.aria-label]="group()?.sellerName">
        <div class="progress">
          @for (item of group()!.stories; track item.id; let j = $index) {
            <span class="seg"><span class="fill" [style.width.%]="j < storyIndex() ? 100 : j === storyIndex() ? progress() : 0"></span></span>
          }
        </div>
        <div class="head">
          <a class="who" [routerLink]="['/casse', group()!.sellerId]" (click)="close()">
            <span class="mini" [style.background-image]="group()!.avatarUrl ? 'url(' + group()!.avatarUrl + ')' : null">
              @if (!group()!.avatarUrl) { {{ initial(group()!.sellerName) }} }
            </span>
            <span class="stack"><strong>{{ group()!.sellerName }}</strong><span class="time">{{ age(s.createdAt) }}</span></span>
          </a>
          @if (s.kind === 'VIDEO') {
            <button type="button" class="icon" (click)="toggleMute()" [attr.aria-label]="muted() ? 'Activer le son' : 'Couper le son'">{{ muted() ? '🔇' : '🔊' }}</button>
          }
          <button type="button" class="icon" (click)="close()" aria-label="Fermer">✕</button>
        </div>

        <div class="media">
          @if (s.kind === 'VIDEO') {
            <video #video [src]="s.mediaUrl" [poster]="s.posterUrl || ''" playsinline autoplay [muted]="muted()"
                   (loadedmetadata)="onVideoReady()" (timeupdate)="onTime()" (ended)="next()" (error)="next()"></video>
          } @else {
            <img [src]="s.mediaUrl" [alt]="s.caption || group()!.sellerName" (load)="startPhoto()" (error)="next()">
          }
          <button type="button" class="zone left" aria-label="Story précédente" (click)="prev()"></button>
          <button type="button" class="zone right" aria-label="Story suivante" (click)="next()"></button>
        </div>

        <div class="foot">
          @if (s.caption) { <p class="caption">{{ s.caption }}</p> }
          <div class="actions">
            @if (s.listingId) {
              <a class="btn btn-lime grow" [routerLink]="['/piece', s.listingId]" (click)="close()">{{ 'Voir la pièce' | t }}</a>
            }
            <a class="btn btn-outline light grow" [routerLink]="['/casse', group()!.sellerId]" (click)="close()">{{ 'Vitrine' | t }}</a>
          </div>
          <div class="small-actions">
            @if (canDelete()) {
              <button type="button" class="link" (click)="remove(s)">{{ 'Supprimer' | t }}</button>
            } @else {
              <button type="button" class="link" (click)="report(s)">{{ reported() ? '✓' : ('Signaler' | t) }}</button>
            }
          </div>
        </div>
      </div>
    }

    @if (composerOpen()) {
      <div class="sheet-back" (click)="closeComposer()"></div>
      <form class="sheet stack" (ngSubmit)="publish()">
        <strong class="title">{{ 'Nouvelle story' | t }}</strong>
        <span class="muted small">{{ "Visible 24 h en haut de l'accueil" | t }}</span>
        <label class="picker">
          <input #picker type="file" accept="image/*,video/*" (change)="pick($event)">
          @if (preview(); as p) {
            @if (pickedVideo()) {
              <video [src]="p" muted playsinline autoplay loop (loadedmetadata)="checkDuration($event)"></video>
            } @else {
              <img [src]="p" alt="Aperçu">
            }
          } @else {
            <span class="empty">📷 🎬<br>{{ 'Photo ou vidéo de 30 s maximum' | t }}</span>
          }
        </label>
        @if (tooLong()) { <span class="note">{{ 'Seules les 30 premières secondes seront gardées' | t }}</span> }
        <input class="input" name="caption" maxlength="140" [(ngModel)]="caption" [placeholder]="'Légende (facultatif)' | t">
        @if (myListings().length) {
          <select class="input" name="listing" [(ngModel)]="listingId">
            <option [ngValue]="null">{{ 'Lier à une annonce (facultatif)' | t }}</option>
            @for (l of myListings(); track l.id) { <option [ngValue]="l.id">{{ l.title }}</option> }
          </select>
        }
        @if (composerError()) { <div class="error">{{ composerError() }}</div> }
        @if (notice()) { <div class="ok">{{ notice()! | t }}</div> }
        @if (uploading()) { <div class="upbar"><span [style.width.%]="uploadPct()"></span></div> }
        <div class="row gap">
          <button type="button" class="btn btn-ghost grow" (click)="closeComposer()">{{ 'Annuler' | t }}</button>
          <button type="submit" class="btn btn-primary grow" [disabled]="!file() || uploading()">{{ 'Publier la story' | t }}</button>
        </div>
      </form>
    }
  `,
  styles: [`
    :host { display: block; }
    .bar { display: flex; gap: 14px; overflow-x: auto; padding: 4px 2px 10px; scrollbar-width: none; }
    .bar::-webkit-scrollbar { display: none; }
    .bubble { flex: 0 0 auto; width: 70px; display: flex; flex-direction: column; align-items: center; gap: 5px; background: none; border: 0; padding: 0; cursor: pointer; }
    .ring { width: 66px; height: 66px; border-radius: 50%; padding: 3px; background: conic-gradient(var(--lime), var(--green), var(--lime)); display: flex; }
    .ring.seen { background: var(--line); }
    .ring.add { background: var(--line-soft); border: 2px dashed var(--green); padding: 2px; }
    .face { flex: 1; border-radius: 50%; border: 3px solid var(--white); background: var(--forest) center / cover no-repeat; color: var(--lime); display: flex; align-items: center; justify-content: center; font-weight: 800; font-size: 22px; }
    .face.plus { background: var(--white); color: var(--green); font-size: 30px; border: 0; }
    .name { font-size: 12px; max-width: 70px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; color: var(--ink-2); }
    .viewer { position: fixed; inset: 0; z-index: 1000; background: #000; color: #fff; display: flex; flex-direction: column; }
    .progress { display: flex; gap: 4px; padding: 10px 10px 0; }
    .seg { flex: 1; height: 3px; background: rgba(255,255,255,.3); border-radius: 2px; overflow: hidden; }
    .fill { display: block; height: 100%; background: #fff; }
    .head { display: flex; align-items: center; gap: 8px; padding: 10px 12px; }
    .who { display: flex; align-items: center; gap: 10px; color: #fff; text-decoration: none; flex: 1; min-width: 0; }
    .mini { width: 36px; height: 36px; border-radius: 50%; background: var(--forest) center / cover no-repeat; color: var(--lime); display: flex; align-items: center; justify-content: center; font-weight: 800; flex: 0 0 auto; }
    .time { font-size: 12px; opacity: .75; }
    .icon { background: none; border: 0; color: #fff; font-size: 20px; padding: 6px; cursor: pointer; }
    .media { position: relative; flex: 1; display: flex; align-items: center; justify-content: center; min-height: 0; }
    .media img, .media video { max-width: 100%; max-height: 100%; object-fit: contain; }
    .zone { position: absolute; top: 0; bottom: 0; background: none; border: 0; cursor: pointer; }
    .zone.left { left: 0; width: 33%; }
    .zone.right { right: 0; width: 67%; }
    .foot { padding: 10px 14px calc(14px + env(safe-area-inset-bottom)); display: flex; flex-direction: column; gap: 10px; }
    .caption { margin: 0; font-size: 16px; line-height: 1.35; text-align: center; }
    .actions { display: flex; gap: 10px; }
    .btn-outline.light { color: #fff; border-color: rgba(255,255,255,.6); background: transparent; }
    .small-actions { text-align: center; }
    .link { background: none; border: 0; color: rgba(255,255,255,.7); font-size: 13px; text-decoration: underline; cursor: pointer; }
    .sheet-back { position: fixed; inset: 0; background: rgba(0,0,0,.45); z-index: 1000; }
    .sheet { position: fixed; left: 0; right: 0; bottom: 0; z-index: 1001; background: var(--white); border-radius: 20px 20px 0 0; padding: 18px 16px calc(18px + env(safe-area-inset-bottom)); gap: 10px; max-height: 92vh; overflow-y: auto; max-width: 560px; margin: 0 auto; }
    .title { font-size: 18px; }
    .picker { display: flex; align-items: center; justify-content: center; min-height: 180px; max-height: 46vh; border: 2px dashed var(--line); border-radius: 16px; overflow: hidden; cursor: pointer; background: var(--ground); }
    .picker input { display: none; }
    .picker img, .picker video { max-width: 100%; max-height: 46vh; object-fit: contain; }
    .empty { text-align: center; color: var(--muted); line-height: 1.8; }
    .note { font-size: 13px; color: var(--warn); background: var(--warn-soft); padding: 8px 10px; border-radius: 10px; }
    .ok { font-size: 14px; color: var(--green-dark); background: var(--green-soft); padding: 10px; border-radius: 10px; }
    .upbar { height: 6px; background: var(--line-soft); border-radius: 3px; overflow: hidden; }
    .upbar span { display: block; height: 100%; background: var(--green); transition: width .2s; }
    .gap { gap: 10px; }
  `],
})
export class StoriesBarComponent implements OnInit, OnDestroy {
  @Input() sellerId: number | null = null;

  private readonly api = inject(ApiService);
  readonly auth = inject(AuthService);
  private readonly videoRef = viewChild<ElementRef<HTMLVideoElement>>('video');

  readonly groups = signal<SellerStories[]>([]);
  readonly seen = signal<Set<number>>(readSeen());
  readonly groupIndex = signal<number | null>(null);
  readonly storyIndex = signal(0);
  readonly progress = signal(0);
  readonly muted = signal(false);
  readonly reported = signal(false);

  readonly composerOpen = signal(false);
  readonly file = signal<File | null>(null);
  readonly preview = signal<string | null>(null);
  readonly pickedVideo = signal(false);
  readonly tooLong = signal(false);
  readonly myListings = signal<ListingSummary[]>([]);
  readonly uploading = signal(false);
  readonly uploadPct = signal(0);
  readonly composerError = signal<string | null>(null);
  readonly notice = signal<string | null>(null);
  caption = '';
  listingId: number | null = null;

  private frozen: SellerStories[] = [];
  private timer: ReturnType<typeof setInterval> | null = null;
  private viewed = new Set<number>();

  readonly canPost = computed(() => this.auth.isLoggedIn());
  readonly ordered = computed(() => {
    const seen = this.seen();
    const list = this.groups();
    return [...list.filter((g) => !g.stories.every((s) => seen.has(s.id))), ...list.filter((g) => g.stories.every((s) => seen.has(s.id)))];
  });
  readonly group = computed(() => {
    const i = this.groupIndex();
    return i === null ? null : this.frozen[i] ?? null;
  });
  readonly current = computed<StoryItem | null>(() => this.group()?.stories[this.storyIndex()] ?? null);
  readonly canDelete = computed(() => {
    const user = this.auth.user();
    const g = this.group();
    return !!user && !!g && (user.id === g.sellerId || user.role === 'ADMIN');
  });

  ngOnInit(): void {
    this.load();
  }

  ngOnDestroy(): void {
    this.stopTimer();
    this.unlockScroll();
  }

  initial(name: string): string {
    return (name || '?').trim().charAt(0).toUpperCase();
  }

  age(iso: string): string {
    return ago(iso);
  }

  allSeen(g: SellerStories): boolean {
    const seen = this.seen();
    return g.stories.every((s) => seen.has(s.id));
  }

  open(index: number): void {
    this.frozen = this.ordered();
    const g = this.frozen[index];
    const firstUnseen = g.stories.findIndex((s) => !this.seen().has(s.id));
    this.groupIndex.set(index);
    this.storyIndex.set(firstUnseen < 0 ? 0 : firstUnseen);
    this.lockScroll();
    this.enter();
  }

  close(): void {
    this.stopTimer();
    this.groupIndex.set(null);
    this.unlockScroll();
  }

  next(): void {
    const g = this.group();
    if (!g) {
      return;
    }
    if (this.storyIndex() < g.stories.length - 1) {
      this.storyIndex.update((i) => i + 1);
    } else if (this.groupIndex()! < this.frozen.length - 1) {
      this.groupIndex.update((i) => i! + 1);
      this.storyIndex.set(0);
    } else {
      this.close();
      return;
    }
    this.enter();
  }

  prev(): void {
    if (this.storyIndex() > 0) {
      this.storyIndex.update((i) => i - 1);
    } else if (this.groupIndex()! > 0) {
      this.groupIndex.update((i) => i! - 1);
      this.storyIndex.set(this.frozen[this.groupIndex()!].stories.length - 1);
    }
    this.enter();
  }

  startPhoto(): void {
    this.stopTimer();
    const started = Date.now();
    this.timer = setInterval(() => {
      const pct = Math.min(100, ((Date.now() - started) / PHOTO_MS) * 100);
      this.progress.set(pct);
      if (pct >= 100) {
        this.next();
      }
    }, 50);
  }

  onVideoReady(): void {
    const video = this.videoRef()?.nativeElement;
    if (!video) {
      return;
    }
    video.play().catch(() => {
      this.muted.set(true);
      video.muted = true;
      video.play().catch(() => undefined);
    });
  }

  onTime(): void {
    const video = this.videoRef()?.nativeElement;
    if (video && video.duration) {
      this.progress.set((video.currentTime / video.duration) * 100);
    }
  }

  toggleMute(): void {
    this.muted.update((m) => !m);
    const video = this.videoRef()?.nativeElement;
    if (video) {
      video.muted = this.muted();
    }
  }

  report(s: StoryItem): void {
    if (this.reported()) {
      return;
    }
    this.reported.set(true);
    this.api.reportStory(s.id).subscribe({ error: () => undefined });
  }

  remove(s: StoryItem): void {
    this.api.deleteStory(s.id).subscribe({
      next: () => {
        this.close();
        this.load();
      },
      error: () => undefined,
    });
  }

  openComposer(): void {
    this.resetComposer();
    this.composerOpen.set(true);
    this.api.myListings().subscribe({
      next: (page) => this.myListings.set(page.content.filter((l) => l.status === 'ACTIVE')),
      error: () => undefined,
    });
  }

  closeComposer(): void {
    if (this.uploading()) {
      return;
    }
    this.composerOpen.set(false);
    this.resetComposer();
  }

  pick(event: Event): void {
    const input = event.target as HTMLInputElement;
    const file = input.files?.[0] ?? null;
    this.composerError.set(null);
    this.notice.set(null);
    this.tooLong.set(false);
    this.revokePreview();
    if (!file) {
      this.file.set(null);
      return;
    }
    const isVideo = file.type.startsWith('video/');
    if (!isVideo && !file.type.startsWith('image/')) {
      this.composerError.set('Choisis une photo ou une vidéo');
      this.file.set(null);
      return;
    }
    if (isVideo && file.size > 80 * 1024 * 1024) {
      this.composerError.set('Vidéo trop lourde (80 Mo maximum). Filme moins longtemps ou en qualité normale.');
      this.file.set(null);
      return;
    }
    this.pickedVideo.set(isVideo);
    this.file.set(file);
    this.preview.set(URL.createObjectURL(file));
  }

  checkDuration(event: Event): void {
    const video = event.target as HTMLVideoElement;
    this.tooLong.set(video.duration > 31);
  }

  publish(): void {
    const file = this.file();
    if (!file || this.uploading()) {
      return;
    }
    this.uploading.set(true);
    this.uploadPct.set(0);
    this.composerError.set(null);
    this.api.createStory(file, this.caption, this.listingId).subscribe({
      next: (event) => {
        if (event.type === HttpEventType.UploadProgress && event.total) {
          this.uploadPct.set(Math.round((event.loaded / event.total) * 100));
        }
        if (event.type === HttpEventType.Response && event.body) {
          this.uploading.set(false);
          const video = event.body.kind === 'VIDEO';
          this.resetComposer();
          this.notice.set(video ? 'Vidéo en préparation, elle apparaîtra dans une minute' : 'Story publiée');
          this.load();
          setTimeout(() => {
            if (!this.uploading()) {
              this.composerOpen.set(false);
              this.notice.set(null);
            }
          }, 2500);
          if (video) {
            setTimeout(() => this.load(), 60000);
          }
        }
      },
      error: (e) => {
        this.uploading.set(false);
        this.composerError.set(errorMessage(e));
      },
    });
  }

  private load(): void {
    const source = this.sellerId ? this.api.sellerStories(this.sellerId) : this.api.stories();
    source.subscribe({ next: (g) => this.groups.set(g), error: () => undefined });
  }

  private enter(): void {
    this.stopTimer();
    this.progress.set(0);
    this.reported.set(false);
    const s = this.current();
    if (!s) {
      return;
    }
    const seen = new Set(this.seen());
    seen.add(s.id);
    this.seen.set(seen);
    writeSeen(seen);
    if (!this.viewed.has(s.id)) {
      this.viewed.add(s.id);
      this.api.viewStory(s.id).subscribe({ error: () => undefined });
    }
  }

  private stopTimer(): void {
    if (this.timer) {
      clearInterval(this.timer);
      this.timer = null;
    }
  }

  private resetComposer(): void {
    this.revokePreview();
    this.file.set(null);
    this.pickedVideo.set(false);
    this.tooLong.set(false);
    this.caption = '';
    this.listingId = null;
    this.composerError.set(null);
    this.uploadPct.set(0);
  }

  private revokePreview(): void {
    const url = this.preview();
    if (url) {
      URL.revokeObjectURL(url);
    }
    this.preview.set(null);
  }

  private lockScroll(): void {
    document.body.style.overflow = 'hidden';
  }

  private unlockScroll(): void {
    document.body.style.overflow = '';
  }
}
