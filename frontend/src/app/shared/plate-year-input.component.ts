import { ChangeDetectionStrategy, Component, EventEmitter, Output, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ApiService } from '../core/api.service';

@Component({
  selector: 'fr-plate-year-input',
  standalone: true,
  imports: [FormsModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="field">
      <label for="plate-series">Ou ta plaque (série à gauche de « تونس »)</label>
      <div class="row plate-row">
        <span class="plate-mini">تونس</span>
        <input id="plate-series" class="input" name="plateSeries" inputmode="numeric" maxlength="3" placeholder="245"
               [(ngModel)]="series" (ngModelChange)="changed()">
      </div>
      @if (hint()) { <span class="small" [class.ok]="found()">{{ hint() }}</span> }
    </div>
  `,
  styles: `
    .plate-row { gap: 8px; align-items: center; }
    .plate-mini { background: #111; color: #fff; border-radius: 6px; padding: 8px 10px; font-weight: 800; flex-shrink: 0; }
    .ok { color: var(--green); font-weight: 600; }
  `,
})
export class PlateYearInputComponent {
  private readonly api = inject(ApiService);

  @Output() readonly year = new EventEmitter<number>();

  series = '';
  readonly hint = signal<string | null>(null);
  readonly found = signal(false);

  changed(): void {
    const s = this.series.replace(/\D/g, '');
    this.found.set(false);
    if (s.length < 2) {
      this.hint.set(null);
      return;
    }
    this.api.plateYear(s).subscribe({
      next: (r) => {
        if (s !== this.series.replace(/\D/g, '')) {
          return;
        }
        if (r.estimate?.year) {
          this.found.set(true);
          this.hint.set(`✓ ${r.estimate.label}`);
          this.year.emit(r.estimate.year);
        } else {
          this.hint.set(r.estimate?.label ?? null);
        }
      },
      error: () => this.hint.set(null),
    });
  }
}
