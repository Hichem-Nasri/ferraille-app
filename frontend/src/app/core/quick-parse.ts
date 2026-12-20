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
  { label: 'Carter moteur', category: 'MOTEUR', keys: ['carter', 'كارتار'] },
  { label: 'Cache culasse', category: 'MOTEUR', keys: ['cache culasse', 'cache culbuteur', 'couvre culasse'] },
  { label: 'Cache moteur', category: 'MOTEUR', keys: ['cache moteur'] },
  { label: 'Cache chaîne', category: 'MOTEUR', keys: ['cache chaine', 'cache chaîne'] },
  { label: 'Cache collecteur', category: 'MOTEUR', keys: ['cache collecteur'] },
  { label: 'Pièces moteur', category: 'MOTEUR', keys: ['pièces moteur', 'pieces moteur', 'pièce moteur', 'piece moteur'] },
  { label: 'Pipette d\'eau', category: 'MOTEUR', keys: ['pipette'] },
  { label: 'Calculateur', category: 'ELECTRICITE', keys: ['calculateur', 'callculateur', 'كالكولاتور', 'ecu'] },
  { label: 'Boîte de vitesses', category: 'TRANSMISSION', keys: ['boite de vitesse', 'boîte de vitesse', 'boite vitesse', 'boite à vitesse', 'boite a vitesse', 'boite auto', 'boîte auto', 'bv ', 'بواط', 'بوات', 'boite', 'boîte'] },
  { label: 'Sélecteur de vitesse', category: 'TRANSMISSION', keys: ['selecteur', 'sélecteur'] },
  { label: 'Kit embrayage', category: 'TRANSMISSION', keys: ['embrayage', 'امبرياج', 'لمبرياج', 'ambreyage'] },
  { label: 'Cardan', category: 'TRANSMISSION', keys: ['cardan', 'كاردان'] },
  { label: 'Actionneur de turbo', category: 'MOTEUR', keys: ['actionneur'] },
  { label: 'Turbo', category: 'MOTEUR', keys: ['turbo', 'توربو'] },
  { label: 'Rampe d\'injecteurs', category: 'MOTEUR', keys: ['rampe injecteur', 'rempe injecteur', 'rampe d\'injecteur'] },
  { label: 'Injecteur', category: 'MOTEUR', keys: ['injecteur', 'انجكتور'] },
  { label: 'Culasse', category: 'MOTEUR', keys: ['culasse', 'كيلاس'] },
  { label: 'Collecteur', category: 'MOTEUR', keys: ['collecteur'] },
  { label: 'Corps papillon', category: 'MOTEUR', keys: ['corps papillon', 'papillon'] },
  { label: 'Pompe à eau', category: 'MOTEUR', keys: ['pompe à eau', 'pompe a eau', 'pompe eau'] },
  { label: 'Pompe à essence', category: 'MOTEUR', keys: ['pompe à essence', 'pompe a essence', 'pompe essence'] },
  { label: 'Pompe à gasoil', category: 'MOTEUR', keys: ['pompe gasoil', 'pompe à gasoil', 'pompe injection', 'pompe à injection'] },
  { label: 'Pompe de direction assistée', category: 'AUTRE', keys: ['pompe assistée', 'pompe assistee', 'pompe de direction'] },
  { label: 'Pompe à vide', category: 'MOTEUR', keys: ['pompe à vide', 'pompe a vide'] },
  { label: 'Compresseur de climatisation', category: 'MOTEUR', keys: ['compresseur', 'كومبرسور'] },
  { label: 'Thermostat', category: 'MOTEUR', keys: ['thermostat'] },
  { label: 'Radiateur', category: 'MOTEUR', keys: ['radiateur', 'رادياتور'] },
  { label: 'Bloc chauffage', category: 'AUTRE', keys: ['bloc chauffage', 'bloc chaufffage', 'bloc de chauffage'] },
  { label: 'Bloc ABS', category: 'FREINAGE', keys: ['bloc abs', 'abs'] },
  { label: 'Bloc moteur', category: 'MOTEUR', keys: ['bloc moteur', 'bloc '] },
  { label: 'Moteur', category: 'MOTEUR', keys: ['moteur', 'موتور', 'motor'] },
  { label: 'Faisceau électrique', category: 'ELECTRICITE', keys: ['faisceau', 'cablage', 'câblage'] },
  { label: 'Bobine d\'allumage', category: 'ELECTRICITE', keys: ['bobine'] },
  { label: 'Alternateur', category: 'ELECTRICITE', keys: ['alternateur', 'alternateu', 'ألترناتور', 'الترناتور'] },
  { label: 'Démarreur', category: 'ELECTRICITE', keys: ['démarreur', 'demarreur', 'ديماراور', 'دمارور', 'ديماروز'] },
  { label: 'Capteur', category: 'ELECTRICITE', keys: ['capteur'] },
  { label: 'Commodo', category: 'ELECTRICITE', keys: ['commodo'] },
  { label: 'Batterie', category: 'ELECTRICITE', keys: ['batterie'] },
  { label: 'Autoradio', category: 'INTERIEUR', keys: ['autoradio', 'radio', 'poste ', 'écran', 'ecran'] },
  { label: 'Antibrouillard', category: 'ECLAIRAGE', keys: ['antibrouillard', 'anti brouillard'] },
  { label: 'Feux de jour', category: 'ECLAIRAGE', keys: ['feux de jour', 'feu de jour'] },
  { label: 'Clignotant', category: 'ECLAIRAGE', keys: ['clignotant'] },
  { label: 'Feu arrière', category: 'ECLAIRAGE', keys: ['feu arriere', 'feu arrière', 'feux arriere', 'feux arrière', 'feu de stop', 'stop', 'ستوب'] },
  { label: 'Phare', category: 'ECLAIRAGE', keys: ['phare', 'feux avant', 'feu avant', 'optique', 'فنار', 'فنارة', 'fnar'] },
  { label: 'Plafonnier', category: 'INTERIEUR', keys: ['plafonnier', 'plafonier', 'plaffonier'] },
  { label: 'Pare-soleil', category: 'INTERIEUR', keys: ['pare soleil', 'pare-soleil'] },
  { label: 'Airbag', category: 'INTERIEUR', keys: ['airbag'] },
  { label: 'Rétroviseur', category: 'CARROSSERIE', keys: ['rétroviseur', 'retroviseur', 'retro', 'ريتروفيزور', 'مراية'] },
  { label: 'Pare-chocs', category: 'CARROSSERIE', keys: ['pare-choc', 'pare choc', 'parechoc', 'parchoc', 'parachoc', 'بارشوك', 'بارشوكة', 'باراشوك'] },
  { label: 'Trappe à carburant', category: 'CARROSSERIE', keys: ['porte réservoir', 'porte reservoir', 'trappe'] },
  { label: 'Hayon', category: 'CARROSSERIE', keys: ['hayon', 'porte malle', 'porte de coffre'] },
  { label: 'Poignée de porte', category: 'CARROSSERIE', keys: ['poignée', 'poignee'] },
  { label: 'Portière', category: 'CARROSSERIE', keys: ['portière', 'portiere', 'porte', 'باب'] },
  { label: 'Capot', category: 'CARROSSERIE', keys: ['capot', 'كابو'] },
  { label: 'Masque avant', category: 'CARROSSERIE', keys: ['masque avant', 'calandre'] },
  { label: 'Aile', category: 'CARROSSERIE', keys: ['aile ', 'جناح'] },
  { label: 'Jante', category: 'JANTES_PNEUS', keys: ['jante', 'جنط', 'جانط'] },
  { label: 'Roue de secours', category: 'JANTES_PNEUS', keys: ['galette', 'roue de secours'] },
  { label: 'Pneu', category: 'JANTES_PNEUS', keys: ['pneu', 'عجلة', 'كاوتشو'] },
  { label: 'Disques et plaquettes', category: 'FREINAGE', keys: ['disque', 'plaquette', 'patin', 'étrier', 'etrier', 'frein', 'فران'] },
  { label: 'Siège', category: 'INTERIEUR', keys: ['siège', 'siege', 'كرسي', 'salon'] },
  { label: 'Tableau de bord', category: 'INTERIEUR', keys: ['tableau de bord', 'compteur', 'afficheur', 'كونتور'] },
  { label: 'Volant', category: 'INTERIEUR', keys: ['volant', 'volan '] },
  { label: 'Climatisation', category: 'INTERIEUR', keys: ['climatic', 'commande clim'] },
  { label: 'Crémaillère', category: 'AUTRE', keys: ['crémaillère', 'cremaillere', 'cremailleur', 'كريمايار'] },
  { label: 'Colonne de direction', category: 'AUTRE', keys: ['colonne de direction', 'colonne direction'] },
  { label: 'Fusée', category: 'AUTRE', keys: ['fusée', 'fusee', 'fusi '] },
  { label: 'Pont arrière', category: 'AUTRE', keys: ['pont'] },
  { label: 'Amortisseur', category: 'AUTRE', keys: ['amortisseur', 'امورتيسور'] },
  { label: 'Flotteur de réservoir', category: 'AUTRE', keys: ['flotteur'] },
  { label: 'Filtre à air', category: 'MOTEUR', keys: ['filtre a air', 'filtre à air'] },
  { label: 'Ventilateur', category: 'MOTEUR', keys: ['ventilateur'] },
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
  Nissan: ['Micra', 'Navara', 'Qashqai', 'Sunny', 'Juke'],
  Mazda: ['Mazda 2', 'Mazda 3', 'Mazda 6', 'CX-5'],
  Chevrolet: ['Aveo', 'Spark', 'Captiva', 'Cruze', 'Optra'],
  Mahindra: ['KUV100', 'Scorpio', 'XUV500'],
  SsangYong: ['Kyron', 'Actyon', 'Rexton', 'Korando', 'Tivoli'],
  MG: ['ZS', 'MG5', 'HS'],
  Geely: ['GC6', 'Emgrand', 'Coolray'],
  Haval: ['Jolion', 'H6'],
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
  Mazda: ['mazda', 'مازدا'],
  Chevrolet: ['chevrolet', 'شفرولي'],
  Mahindra: ['mahindra', 'ماهيندرا'],
  SsangYong: ['ssangyong', 'ssangyoung', 'ssang yong'],
  MG: ['mg'],
  Geely: ['geely', 'gelly'],
  Haval: ['haval'],
};

function wordIndex(text: string, word: string): number {
  const w = word.toLowerCase().trim();
  if (/^[a-z0-9\-\s]+$/.test(w)) {
    const escaped = w.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
    const m = new RegExp(`(^|[^a-z0-9])${escaped}([^a-z0-9]|$)`).exec(text);
    return m ? m.index + m[1].length : -1;
  }
  return text.indexOf(w);
}

export function detectPart(text: string): PartPreset | undefined {
  const lower = ` ${text.toLowerCase().replace(/\s+/g, ' ')} `;
  let best: { preset: PartPreset; at: number; length: number } | undefined;
  for (const preset of PART_PRESETS) {
    for (const key of preset.keys) {
      const at = lower.indexOf(key.toLowerCase());
      if (at < 0) {
        continue;
      }
      if (!best || at < best.at || (at === best.at && key.length > best.length)) {
        best = { preset, at, length: key.length };
      }
    }
  }
  return best?.preset;
}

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
  const text = ` ${raw.toLowerCase().replace(/\s+/g, ' ').replace(/(golf|polo|clio|megane|mégane|passat|partner|symbol|kangoo|picanto|corolla|yaris|logan|sandero|mazda)(\d)/g, '$1 $2')} `;
  const result: ParsedListing = {};

  for (const [make, aliases] of Object.entries(MAKE_ALIASES)) {
    if (aliases.some((a) => hasWord(text, a))) {
      result.make = make;
      break;
    }
  }
  const makesToScan = result.make ? [result.make] : Object.keys(MODELS);
  let bestAt = Number.MAX_SAFE_INTEGER;
  for (const make of makesToScan) {
    for (const model of MODELS[make] ?? []) {
      const at = wordIndex(text, model.toLowerCase());
      if (at >= 0 && at < bestAt) {
        bestAt = at;
        result.make = make;
        result.model = model.replace('C Elysee', 'C-Elysée').replace('C-Elysee', 'C-Elysée').replace('DMax', 'D-Max');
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

  const part = detectPart(text);
  if (part) {
    result.title = part.label;
    result.category = part.category;
  }
  if (result.title && result.make) {
    const model = result.model ?? '';
    const car = model.toLowerCase().startsWith(result.make.toLowerCase()) ? model : `${result.make}${model ? ' ' + model : ''}`;
    result.title = `${result.title} ${car}`;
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
