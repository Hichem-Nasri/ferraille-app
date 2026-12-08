import { Category } from './models';

export interface ParsedListing {
  make?: string;
  model?: string;
  year?: number;
  price?: number;
  title?: string;
  category?: Category;
}

export interface PartPreset {
  label: string;
  category: Category;
  keys: string[];
}

export const PART_PRESETS: PartPreset[] = [
  { label: 'Volant moteur', category: 'MOTEUR', keys: ['volant moteur', 'voulant moteur', 'فولان'] },
  { label: 'Boîte de vitesses', category: 'TRANSMISSION', keys: ['boite de vitesse', 'boîte de vitesse', 'boite vitesse', 'bv ', 'بواط', 'بوات', 'boite'] },
  { label: 'Kit embrayage', category: 'TRANSMISSION', keys: ['embrayage', 'امبرياج', 'لمبرياج', 'ambreyage'] },
  { label: 'Cardan', category: 'TRANSMISSION', keys: ['cardan', 'كاردان'] },
  { label: 'Turbo', category: 'MOTEUR', keys: ['turbo', 'توربو'] },
  { label: 'Injecteur', category: 'MOTEUR', keys: ['injecteur', 'انجكتور'] },
  { label: 'Culasse', category: 'MOTEUR', keys: ['culasse', 'كيلاس'] },
  { label: 'Radiateur', category: 'MOTEUR', keys: ['radiateur', 'رادياتور'] },
  { label: 'Bloc moteur', category: 'MOTEUR', keys: ['bloc moteur', 'bloc '] },
  { label: 'Moteur', category: 'MOTEUR', keys: ['moteur', 'موتور', 'motor'] },
  { label: 'Calculateur', category: 'ELECTRICITE', keys: ['calculateur', 'كالكولاتور', 'ecu'] },
  { label: 'Alternateur', category: 'ELECTRICITE', keys: ['alternateur', 'ألترناتور', 'الترناتور'] },
  { label: 'Démarreur', category: 'ELECTRICITE', keys: ['démarreur', 'demarreur', 'ديماراور', 'دمارور'] },
  { label: 'Phare', category: 'ECLAIRAGE', keys: ['phare', 'optique', 'فنار', 'فنارة'] },
  { label: 'Feu arrière', category: 'ECLAIRAGE', keys: ['feu arriere', 'feu arrière', 'stop', 'ستوب'] },
  { label: 'Rétroviseur', category: 'CARROSSERIE', keys: ['rétroviseur', 'retroviseur', 'retro', 'ريتروفيزور', 'مراية'] },
  { label: 'Pare-chocs', category: 'CARROSSERIE', keys: ['pare-choc', 'pare choc', 'parechoc', 'بارشوك', 'بارشوكة'] },
  { label: 'Portière', category: 'CARROSSERIE', keys: ['portière', 'portiere', 'porte', 'باب'] },
  { label: 'Capot', category: 'CARROSSERIE', keys: ['capot', 'كابو'] },
  { label: 'Aile', category: 'CARROSSERIE', keys: ['aile ', 'جناح'] },
  { label: 'Jante', category: 'JANTES_PNEUS', keys: ['jante', 'جنط', 'جانط'] },
  { label: 'Pneu', category: 'JANTES_PNEUS', keys: ['pneu', 'عجلة', 'كاوتشو'] },
  { label: 'Disques et plaquettes', category: 'FREINAGE', keys: ['disque', 'plaquette', 'étrier', 'etrier', 'frein', 'فران'] },
  { label: 'Bloc ABS', category: 'FREINAGE', keys: ['abs'] },
  { label: 'Siège', category: 'INTERIEUR', keys: ['siège', 'siege', 'كرسي'] },
  { label: 'Tableau de bord', category: 'INTERIEUR', keys: ['tableau de bord', 'compteur', 'كونتور'] },
  { label: 'Crémaillère', category: 'AUTRE', keys: ['crémaillère', 'cremaillere', 'cremailleur', 'كريمايار'] },
  { label: 'Amortisseur', category: 'AUTRE', keys: ['amortisseur', 'امورتيسور'] },
];

const MODELS: Record<string, string[]> = {
  Peugeot: ['206', '207', '208', '301', '307', '308', '3008', '405', '406', '407', '508', '2008', 'Partner', 'Expert', 'Boxer', 'Bipper'],
  Renault: ['Clio', 'Megane', 'Mégane', 'Symbol', 'Kangoo', 'Scenic', 'Scénic', 'Logan', 'Fluence', 'Captur', 'Laguna', 'Master', 'Trafic'],
  Volkswagen: ['Golf', 'Polo', 'Passat', 'Caddy', 'Jetta', 'Tiguan', 'Touran', 'Bora', 'Transporter', 'Touareg'],
  Citroën: ['C-Elysée', 'C Elysee', 'C-Elysee', 'C3', 'C4', 'C5', 'Berlingo', 'Saxo', 'Xsara', 'Jumpy', 'Jumper', 'Nemo'],
  Kia: ['Picanto', 'Rio', 'Sportage', 'Cerato', 'Sorento', 'Carens'],
  Hyundai: ['i10', 'i20', 'i30', 'Accent', 'Tucson', 'Elantra', 'Getz', 'Santa Fe', 'Atos', 'H1'],
  Fiat: ['Punto', 'Uno', 'Palio', 'Siena', 'Doblo', 'Tipo', 'Fiorino', 'Ducato', '500'],
  Toyota: ['Yaris', 'Corolla', 'Hilux', 'Rav4', 'Auris', 'Land Cruiser'],
  Dacia: ['Logan', 'Sandero', 'Duster', 'Dokker'],
  Seat: ['Ibiza', 'Leon', 'León', 'Cordoba', 'Toledo', 'Arona'],
  Skoda: ['Fabia', 'Octavia', 'Rapid', 'Superb'],
  Ford: ['Fiesta', 'Focus', 'Ka', 'Transit', 'Ranger', 'Fusion'],
  Opel: ['Corsa', 'Astra', 'Vectra', 'Zafira', 'Meriva'],
  Nissan: ['Micra', 'Navara', 'Qashqai', 'Sunny'],
  Suzuki: ['Swift', 'Celerio', 'Alto', 'Maruti', 'Vitara', 'Dzire'],
  Chery: ['Tiggo', 'QQ', 'Arrizo'],
  Isuzu: ['D-Max', 'DMax'],
  Mitsubishi: ['L200', 'Pajero', 'Lancer'],
  Mercedes: ['Classe C', 'Classe E', 'Classe A', 'Vito', 'Sprinter'],
  BMW: ['Série 3', 'Serie 3', 'Série 1', 'Serie 1', 'Série 5', 'X3', 'X5'],
  Audi: ['A3', 'A4', 'A6', 'Q5'],
};

const MAKE_ALIASES: Record<string, string[]> = {
  Peugeot: ['peugeot', 'pegeot', 'بيجو'],
  Renault: ['renault', 'رونو'],
  Volkswagen: ['volkswagen', 'vw', 'wolkswagen', 'فولكسفاغن', 'فولزفاقن'],
  Citroën: ['citroën', 'citroen', 'سيتروان', 'ستروان'],
  Kia: ['kia', 'كيا'],
  Hyundai: ['hyundai', 'hundai', 'هيونداي', 'هونداي'],
  Fiat: ['fiat', 'فيات'],
  Toyota: ['toyota', 'تويوتا'],
  Dacia: ['dacia', 'داسيا'],
  Seat: ['seat', 'سيات'],
  Skoda: ['skoda', 'سكودا'],
  Ford: ['ford', 'فورد'],
  Opel: ['opel', 'اوبل'],
  Nissan: ['nissan', 'نيسان'],
  Suzuki: ['suzuki', 'سوزوكي'],
  Chery: ['chery', 'شيري'],
  Isuzu: ['isuzu', 'ايسوزو'],
  Mitsubishi: ['mitsubishi', 'ميتسوبيشي'],
  Mercedes: ['mercedes', 'merco', 'مرسيدس'],
  BMW: ['bmw'],
  Audi: ['audi', 'اودي'],
};

function hasWord(text: string, word: string): boolean {
  const w = word.toLowerCase().trim();
  if (/^[a-z0-9\-\s]+$/.test(w)) {
    const escaped = w.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
    return new RegExp(`(^|[^a-z0-9])${escaped}([^a-z0-9]|$)`).test(text);
  }
  return text.includes(w);
}

const MODEL_ALIASES: Record<string, [string, string]> = {
  'قولف': ['Volkswagen', 'Golf'], 'غولف': ['Volkswagen', 'Golf'], 'بولو': ['Volkswagen', 'Polo'], 'باسات': ['Volkswagen', 'Passat'],
  'كادي': ['Volkswagen', 'Caddy'], 'كليو': ['Renault', 'Clio'], 'ميقان': ['Renault', 'Megane'], 'ميغان': ['Renault', 'Megane'],
  'سامبول': ['Renault', 'Symbol'], 'كانقو': ['Renault', 'Kangoo'], 'بيكانتو': ['Kia', 'Picanto'], 'ريو': ['Kia', 'Rio'],
  'فيستا': ['Ford', 'Fiesta'], 'بونتو': ['Fiat', 'Punto'], 'ايبيزا': ['Seat', 'Ibiza'], 'سويفت': ['Suzuki', 'Swift'],
  'برلينقو': ['Citroën', 'Berlingo'], 'سي اليزي': ['Citroën', 'C-Elysée'], 'بارتنار': ['Peugeot', 'Partner'],
};

export function modelsFor(make: string | undefined | null): string[] {
  if (!make) {
    return [];
  }
  return (MODELS[make] ?? []).filter((m, i, all) => all.findIndex((x) => x.toLowerCase().replace(/[^a-z0-9]/g, '') === m.toLowerCase().replace(/[^a-z0-9]/g, '')) === i);
}

export function partPreset(label: string): PartPreset | undefined {
  return PART_PRESETS.find((p) => p.label === label);
}

export function parseListingText(raw: string): ParsedListing {
  const text = ` ${raw.toLowerCase().replace(/\s+/g, ' ')} `;
  const result: ParsedListing = {};

  for (const [make, aliases] of Object.entries(MAKE_ALIASES)) {
    if (aliases.some((a) => hasWord(text, a))) {
      result.make = make;
      break;
    }
  }
  const makesToScan = result.make ? [result.make] : Object.keys(MODELS);
  outer: for (const make of makesToScan) {
    for (const model of MODELS[make] ?? []) {
      if (hasWord(text, model.toLowerCase())) {
        result.make = make;
        result.model = model.replace('C Elysee', 'C-Elysée').replace('C-Elysee', 'C-Elysée').replace('DMax', 'D-Max');
        break outer;
      }
    }
  }

  if (!result.model) {
    for (const [alias, [make, model]] of Object.entries(MODEL_ALIASES)) {
      if (text.includes(alias)) {
        result.make = make;
        result.model = model;
        break;
      }
    }
  }

  const year = text.match(/(?:^|[^0-9])((?:19[89]\d|20[0-3]\d))(?:[^0-9]|$)/);
  if (year) {
    const y = Number(year[1]);
    if (y <= new Date().getFullYear() + 1) {
      result.year = y;
    }
  }

  const priceMatch =
    text.match(/(\d{1,3}(?:[.,]\d{3})+|\d+)\s*(?:dt|dnt|tnd|dinars?|د\.?\s?ت|دينار|ألف|الف)(?![a-z])/) ??
    text.match(/(?:prix|سوم|السوم|price)\s*:?\s*(\d{1,3}(?:[.,]\d{3})+|\d+)/);
  if (priceMatch) {
    const value = priceValue(priceMatch[1]);
    if (!Number.isNaN(value) && value > 0 && value < 1_000_000 && value !== result.year) {
      result.price = Math.round(value);
    }
  }

  for (const preset of PART_PRESETS) {
    if (preset.keys.some((k) => text.includes(k.toLowerCase()))) {
      result.title = preset.label;
      result.category = preset.category;
      break;
    }
  }
  if (result.title && result.make) {
    result.title = `${result.title} ${result.make}${result.model ? ' ' + result.model : ''}`;
  }
  return result;
}

export function priceValue(raw: string): number {
  const millimes = raw.match(/^(\d+)[.,]000$/);
  if (millimes && Number(millimes[1]) >= 10) {
    return Number(millimes[1]);
  }
  return Number(raw.replace(/[.,](\d{3})/g, '$1'));
}
