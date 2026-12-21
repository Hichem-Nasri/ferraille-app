import { ListingDetail, PartCondition, VehicleFit } from '../core/models';

const OPENERS = [
  '🔥 جديد على Ferraille',
  '✅ قطعة متوفرة توّا',
  '👀 تلوّج على هالقطعة؟',
  '🔧 قطعة أوكازيون موجودة',
];

const CONDITIONS: Record<PartCondition, string> = {
  NEUF: 'جديدة',
  TRES_BON: 'حالة باهية برشا',
  BON: 'حالة باهية',
  POUR_PIECES: 'للقطايع',
};

function years(fit: VehicleFit): string {
  const from = fit.yearFrom ?? null;
  const to = fit.yearTo ?? null;
  if (from && to) {
    return from === to ? ` ${from}` : ` ${from}-${to}`;
  }
  if (from) {
    return ` ${from}+`;
  }
  return to ? ` -${to}` : '';
}

function car(fits: VehicleFit[]): string {
  return fits
    .slice(0, 3)
    .map((f) => `${f.make} ${f.model ?? ''}`.replace(/\s+/g, ' ').trim() + years(f))
    .filter((s) => s.length > 0)
    .join(' · ');
}

function hashtag(word: string): string {
  const tag = word.normalize('NFD').replace(/\p{M}+/gu, '').replace(/[^\p{L}\p{Nd}]+/gu, '');
  return tag ? `#${tag}` : '';
}

function price(l: ListingDetail): string {
  if (l.price == null || !(Number(l.price) > 0)) {
    return '💰 السوم بالتفاهم';
  }
  return `💰 ${Math.round(l.price)} DT${l.negotiable ? ' (فيه تفاهم)' : ''}`;
}

/**
 * Construit le texte prêt à coller pour partager une annonce sur Facebook (page, groupe ou profil).
 *
 * @param l    annonce
 * @param link lien vers la fiche, avec sa source de suivi
 * @return texte en dialecte tunisien, terminé par le lien et des hashtags
 */
export function buildShareCaption(l: ListingDetail, link: string): string {
  const lines: string[] = [OPENERS[l.id % OPENERS.length]!, '', `🔧 ${l.title.trim()}`];
  const vehicle = car(l.fits ?? []);
  if (vehicle) {
    lines.push(`🚗 ${vehicle}`);
  }
  lines.push(price(l));
  if (l.city) {
    lines.push(`📍 ${l.city.trim()}`);
  }
  const condition = CONDITIONS[l.condition];
  if (condition) {
    lines.push(`✔️ ${condition}`);
  }
  lines.push('', '📲 كلّم البيّاع مباشرة على WhatsApp، بلاش وسيط 👇', link, '');
  const makes = [...new Set((l.fits ?? []).map((f) => hashtag(f.make)).filter(Boolean))].slice(0, 2);
  lines.push(['#Ferraille', '#قطايع_غيار', ...makes].join(' '));
  return lines.join('\n');
}
