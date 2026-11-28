import { Category } from './models';

export interface SuspectPart {
  name: string;
  why: string;
  category: Category;
  query: string;
}

export interface Symptom {
  slug: string;
  icon: string;
  title: string;
  summary: string;
  explanation: string;
  parts: SuspectPart[];
  advice: string;
  urgent: boolean;
}

export const SYMPTOMS: Symptom[] = [
  {
    slug: 'embrayage-patine',
    icon: '⚙️',
    title: 'La voiture patine quand j’accélère',
    summary: 'Le moteur monte dans les tours mais la voiture n’avance pas plus vite.',
    explanation: 'C’est le signe le plus courant d’un embrayage usé : le disque ne transmet plus toute la force du moteur à la boîte de vitesses. Une odeur de brûlé après une montée confirme souvent le diagnostic.',
    parts: [
      { name: 'Kit embrayage', why: 'Disque, mécanisme et butée s’usent ensemble : on les change en kit.', category: 'TRANSMISSION', query: 'embrayage' },
      { name: 'Volant moteur', why: 'Sur les moteurs diesel récents (volant bimasse), il s’use en même temps que l’embrayage.', category: 'MOTEUR', query: 'volant moteur' },
    ],
    advice: 'Ne tardez pas : un embrayage qui patine finit par lâcher et peut abîmer le volant moteur.',
    urgent: false,
  },
  {
    slug: 'vitesses-passent-mal',
    icon: '🕹️',
    title: 'Les vitesses passent mal',
    summary: 'Le levier accroche, craque ou refuse d’entrer une vitesse.',
    explanation: 'Si le problème apparaît surtout moteur chaud ou au passage de la 1re et de la marche arrière, l’embrayage ne débraye plus complètement. Si une vitesse précise craque ou saute, la boîte de vitesses elle-même est souvent en cause.',
    parts: [
      { name: 'Kit embrayage', why: 'Un embrayage usé ou mal réglé empêche de passer les vitesses proprement.', category: 'TRANSMISSION', query: 'embrayage' },
      { name: 'Boîte de vitesses', why: 'Synchros ou pignons usés : la vitesse craque ou saute.', category: 'TRANSMISSION', query: 'boîte de vitesses' },
    ],
    advice: 'Vérifiez d’abord le niveau d’huile de boîte et le câble ou la commande d’embrayage : c’est moins cher.',
    urgent: false,
  },
  {
    slug: 'ne-demarre-pas',
    icon: '🔋',
    title: 'La voiture ne démarre pas',
    summary: 'Rien ne se passe, ou le moteur tourne lentement sans partir.',
    explanation: 'Un simple « clic » ou un démarreur qui tourne au ralenti indique souvent une batterie faible. Si la batterie est bonne et que rien ne tourne, le démarreur est suspect. Si la batterie se vide sans cesse, l’alternateur ne la recharge plus.',
    parts: [
      { name: 'Démarreur', why: 'Il lance le moteur : s’il est grippé, la voiture ne part plus.', category: 'ELECTRICITE', query: 'démarreur' },
      { name: 'Alternateur', why: 'Il recharge la batterie pendant que vous roulez.', category: 'ELECTRICITE', query: 'alternateur' },
    ],
    advice: 'Faites d’abord tester la batterie : c’est gratuit dans beaucoup de garages.',
    urgent: false,
  },
  {
    slug: 'voyant-batterie',
    icon: '🚨',
    title: 'Le voyant batterie reste allumé',
    summary: 'Le témoin rouge en forme de batterie s’allume en roulant.',
    explanation: 'Ce voyant signale que la batterie n’est plus rechargée. La cause la plus fréquente est l’alternateur, parfois la courroie qui l’entraîne.',
    parts: [
      { name: 'Alternateur', why: 'C’est lui qui produit le courant quand le moteur tourne.', category: 'ELECTRICITE', query: 'alternateur' },
    ],
    advice: 'Vous pouvez rouler encore un peu, mais la voiture s’arrêtera quand la batterie sera vide.',
    urgent: true,
  },
  {
    slug: 'moteur-chauffe',
    icon: '🌡️',
    title: 'Le moteur chauffe',
    summary: 'L’aiguille de température monte ou un voyant rouge s’allume.',
    explanation: 'Le liquide de refroidissement ne circule plus ou ne refroidit plus assez : radiateur percé ou bouché, pompe à eau, thermostat bloqué ou ventilateur en panne. Une surchauffe prolongée peut abîmer le joint de culasse.',
    parts: [
      { name: 'Radiateur', why: 'Percé ou bouché, il ne refroidit plus le liquide.', category: 'MOTEUR', query: 'radiateur' },
      { name: 'Pompe à eau', why: 'Elle fait circuler le liquide dans le moteur.', category: 'MOTEUR', query: 'pompe à eau' },
      { name: 'Culasse', why: 'Après une forte surchauffe, la culasse ou son joint peuvent être endommagés.', category: 'MOTEUR', query: 'culasse' },
    ],
    advice: 'Arrêtez-vous dès que possible : rouler moteur chaud peut le détruire.',
    urgent: true,
  },
  {
    slug: 'perte-de-puissance',
    icon: '🐢',
    title: 'Perte de puissance',
    summary: 'La voiture n’avance plus, parfois avec un voyant moteur allumé.',
    explanation: 'Sur un diesel, le turbo, les injecteurs ou la vanne EGR sont les suspects habituels. La voiture peut aussi passer en « mode dégradé » pour se protéger : seul un diagnostic à la valise donne le code exact.',
    parts: [
      { name: 'Turbo', why: 'Un turbo fatigué siffle, fume et ne pousse plus.', category: 'MOTEUR', query: 'turbo' },
      { name: 'Injecteur', why: 'Un injecteur encrassé fait perdre de la puissance et fumer noir.', category: 'MOTEUR', query: 'injecteur' },
      { name: 'Calculateur', why: 'Plus rare : un calculateur défectueux peut bloquer le moteur en mode dégradé.', category: 'ELECTRICITE', query: 'calculateur' },
    ],
    advice: 'Faites lire les codes défaut à la valise avant d’acheter une pièce.',
    urgent: false,
  },
  {
    slug: 'fumee-noire',
    icon: '💨',
    title: 'Fumée noire à l’échappement',
    summary: 'Surtout à l’accélération, souvent sur un diesel.',
    explanation: 'Une fumée noire signifie que le carburant brûle mal : trop de gazole ou pas assez d’air. Injecteurs, filtre à air bouché ou turbo qui ne souffle plus sont les causes les plus fréquentes.',
    parts: [
      { name: 'Injecteur', why: 'Un injecteur qui fuit envoie trop de gazole.', category: 'MOTEUR', query: 'injecteur' },
      { name: 'Turbo', why: 'S’il ne souffle plus assez d’air, le gazole brûle mal.', category: 'MOTEUR', query: 'turbo' },
    ],
    advice: 'Commencez par changer le filtre à air : c’est la cause la moins chère.',
    urgent: false,
  },
  {
    slug: 'bruit-au-freinage',
    icon: '🛑',
    title: 'Bruit au freinage',
    summary: 'Grincement, sifflement ou vibration dans la pédale.',
    explanation: 'Un sifflement aigu vient souvent des plaquettes usées jusqu’au témoin. Un frottement métallique veut dire que la plaquette est finie. Une pédale qui vibre indique des disques voilés.',
    parts: [
      { name: 'Disques et plaquettes', why: 'Ils s’usent ensemble et se changent par essieu.', category: 'FREINAGE', query: 'disque' },
      { name: 'Étrier de frein', why: 'Un étrier grippé fait chauffer et user une seule roue.', category: 'FREINAGE', query: 'étrier' },
    ],
    advice: 'Pour les freins, préférez des pièces neuves pour les plaquettes ; l’occasion convient pour les étriers et les disques en bon état.',
    urgent: true,
  },
  {
    slug: 'claquement-en-tournant',
    icon: '🔄',
    title: 'Claquement quand je tourne',
    summary: 'Un « clac-clac » en braquant, surtout en accélérant.',
    explanation: 'C’est le symptôme typique d’un cardan usé, souvent parce que son soufflet en caoutchouc s’est déchiré et que la poussière est entrée.',
    parts: [
      { name: 'Cardan', why: 'Il transmet la rotation aux roues avant tout en tournant.', category: 'TRANSMISSION', query: 'cardan' },
    ],
    advice: 'Si le soufflet est juste fendu, le changer seul évite de remplacer tout le cardan.',
    urgent: false,
  },
  {
    slug: 'direction-dure',
    icon: '🎯',
    title: 'Direction dure ou qui grince',
    summary: 'Le volant force à l’arrêt ou fait du bruit en tournant.',
    explanation: 'La direction assistée perd de l’efficacité : pompe de direction, fuite de liquide ou crémaillère usée. Un jeu dans le volant oriente aussi vers la crémaillère.',
    parts: [
      { name: 'Crémaillère', why: 'Elle transforme la rotation du volant en mouvement des roues.', category: 'AUTRE', query: 'crémaillère' },
    ],
    advice: 'Vérifiez d’abord le niveau du liquide de direction assistée et cherchez une fuite.',
    urgent: false,
  },
  {
    slug: 'bruit-sur-les-bosses',
    icon: '🛞',
    title: 'Bruit sourd sur les bosses',
    summary: 'Des « toc » dans les dos-d’âne ou la voiture rebondit.',
    explanation: 'Les amortisseurs fatigués laissent la voiture rebondir et allongent les distances de freinage. Les bruits secs viennent souvent des silentblocs, des biellettes ou des rotules.',
    parts: [
      { name: 'Amortisseur', why: 'Il absorbe les chocs : on le change par paire.', category: 'AUTRE', query: 'amortisseur' },
    ],
    advice: 'Appuyez fort sur chaque coin de la voiture : si elle rebondit plus d’une fois, l’amortisseur est usé.',
    urgent: false,
  },
  {
    slug: 'volant-vibre',
    icon: '〰️',
    title: 'Le volant vibre à grande vitesse',
    summary: 'Les vibrations apparaissent vers 90 à 120 km/h.',
    explanation: 'La cause la plus fréquente est un mauvais équilibrage des roues. Une jante voilée ou un pneu déformé donne le même symptôme. Si ça vibre seulement en freinant, ce sont les disques.',
    parts: [
      { name: 'Jante', why: 'Une jante voilée après un trou ne s’équilibre plus.', category: 'JANTES_PNEUS', query: 'jante' },
      { name: 'Pneu', why: 'Un pneu déformé ou usé irrégulièrement fait vibrer.', category: 'JANTES_PNEUS', query: 'pneu' },
    ],
    advice: 'Faites d’abord équilibrer les roues : c’est rapide et peu cher.',
    urgent: false,
  },
];

export function symptomBySlug(slug: string | null | undefined): Symptom | undefined {
  return SYMPTOMS.find((s) => s.slug === slug);
}
