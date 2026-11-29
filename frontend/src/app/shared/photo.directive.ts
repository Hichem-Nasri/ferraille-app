import { Directive, ElementRef, HostListener, Input, OnChanges, inject } from '@angular/core';

const ORIGINAL = /^(\/uploads\/.+\/[0-9a-f-]{36})\.(jpe?g|png)$/i;

export function photoVariant(url: string | null | undefined, variant: 't' | 'm'): string {
  if (!url) {
    return '';
  }
  const match = ORIGINAL.exec(url);
  return match ? `${match[1]}_${variant}.jpg` : url;
}

@Directive({
  selector: 'img[frPhoto]',
  standalone: true,
})
export class PhotoDirective implements OnChanges {
  @Input({ required: true }) frPhoto: string | null | undefined;
  @Input() variant: 't' | 'm' = 't';

  private readonly el = inject<ElementRef<HTMLImageElement>>(ElementRef);
  private fellBack = false;

  ngOnChanges(): void {
    this.fellBack = false;
    this.el.nativeElement.src = photoVariant(this.frPhoto, this.variant);
  }

  @HostListener('error')
  onError(): void {
    const original = this.frPhoto ?? '';
    if (!this.fellBack && original && this.el.nativeElement.src !== new URL(original, location.href).href) {
      this.fellBack = true;
      this.el.nativeElement.src = original;
    }
  }
}
