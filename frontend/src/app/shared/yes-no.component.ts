import { ChangeDetectionStrategy, Component, EventEmitter, Input, Output } from '@angular/core';

@Component({
  selector: 'fr-yes-no',
  standalone: true,
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="field">
      <label>{{ label }}</label>
      <div class="chips">
        <button type="button" class="chip" [class.chip-dark]="value === true" (click)="pick(true)">Oui</button>
        <button type="button" class="chip" [class.chip-dark]="value === false" (click)="pick(false)">Non</button>
      </div>
    </div>
  `,
  styles: `.chips { display: flex; gap: 8px; flex-wrap: wrap; }`,
})
export class YesNoComponent {
  @Input() label = '';
  @Input() value: boolean | null = null;
  @Output() valueChange = new EventEmitter<boolean | null>();

  pick(v: boolean): void {
    this.value = this.value === v ? null : v;
    this.valueChange.emit(this.value);
  }
}
