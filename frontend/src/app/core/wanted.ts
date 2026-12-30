const WANTED = /(^|[^\p{L}])(je cherche|cherche|recherche|besoin d|il me faut|qui a|qui aurait|nlawej|nlawij|nlawjo|ndawer|n7eb|nheb)([^\p{L}]|$)|نلوج|نلوّج|ندور|ندوّر|نحب على|محتاج|يلزمني|شكون عندو|اشكون عندو|نلقى/u;

export function looksWanted(text: string | null | undefined): boolean {
  if (!text || !text.trim()) {
    return false;
  }
  const plain = text.normalize('NFD').replace(/\p{M}/gu, '').toLowerCase();
  return WANTED.test(plain) || WANTED.test(text);
}
