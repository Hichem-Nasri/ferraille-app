export function whatsappLink(number: string, message: string): string {
  let digits = number.replace(/[^0-9]/g, '');
  if (digits.startsWith('00')) {
    digits = digits.slice(2);
  }
  if (digits.length === 8) {
    digits = `216${digits}`;
  }
  return `https://wa.me/${digits}?text=${encodeURIComponent(message)}`;
}

export function phoneLink(number: string): string {
  let clean = number.replace(/[^0-9+]/g, '');
  if (/^[0-9]{8}$/.test(clean)) {
    clean = `+216${clean}`;
  }
  return `tel:${clean}`;
}

export function inAppBrowser(): boolean {
  if (typeof navigator === 'undefined') {
    return false;
  }
  return /FBAN|FBAV|FB_IAB|FBIOS|FB4A|Instagram|Messenger|Line\/|TikTok|musical_ly|BytedanceWebview/i.test(navigator.userAgent);
}

export function tunisianDigits(number: string): string {
  let digits = number.replace(/[^0-9]/g, '');
  if (digits.startsWith('00')) {
    digits = digits.slice(2);
  }
  if (digits.length === 8) {
    digits = `216${digits}`;
  }
  return digits;
}

export function whatsappAppLink(number: string, message: string): string {
  return `whatsapp://send?phone=${tunisianDigits(number)}&text=${encodeURIComponent(message)}`;
}

export function displayPhone(number: string): string {
  const d = tunisianDigits(number);
  if (d.length === 11 && d.startsWith('216')) {
    return `+216 ${d.slice(3, 5)} ${d.slice(5, 8)} ${d.slice(8)}`;
  }
  return number;
}
