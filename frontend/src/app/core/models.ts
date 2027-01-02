export type Category =
  | 'MOTEUR'
  | 'CARROSSERIE'
  | 'ECLAIRAGE'
  | 'JANTES_PNEUS'
  | 'ELECTRICITE'
  | 'INTERIEUR'
  | 'FREINAGE'
  | 'TRANSMISSION'
  | 'AUTRE';

export type PartCondition = 'NEUF' | 'TRES_BON' | 'BON' | 'POUR_PIECES';
export type ListingStatus = 'ACTIVE' | 'RESERVED' | 'SOLD' | 'ARCHIVED';
export type SellerType = 'PARTICULIER' | 'PRO';
export type Carrier = 'ARAMEX' | 'LA_POSTE';
export type PaymentMethod = 'CARTE' | 'D17' | 'A_LA_LIVRAISON';
export type OrderStatus =
  | 'PAID'
  | 'SHIPPED'
  | 'IN_TRANSIT'
  | 'DELIVERED'
  | 'COMPLETED'
  | 'DISPUTED'
  | 'REFUNDED'
  | 'CANCELLED';
export type TxType = 'SALE' | 'PAYOUT';
export type TxStatus = 'PENDING' | 'AVAILABLE' | 'CANCELLED' | 'REQUESTED' | 'PAID';
export type PayoutMethod = 'RIB' | 'D17';

export interface Page<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface User {
  id: number;
  fullName: string;
  displayName: string;
  email?: string;
  phone?: string;
  whatsapp?: string;
  facebookUrl?: string;
  avatarUrl?: string;
  facebookLinked: boolean;
  hasPassword: boolean;
  hasContact: boolean;
  city?: string;
  role: 'USER' | 'ADMIN';
  sellerType: SellerType;
  shopName?: string;
  verified: boolean;
  address?: string;
  openingHours?: string;
  bio?: string;
  makes?: string;
}

export interface AuthConfig {
  facebookAppId?: string;
  facebookGroupUrl?: string;
  aiEnabled?: boolean;
}

export interface AuthResponse {
  token: string;
  user: User;
}

export interface VehicleFit {
  make: string;
  model: string;
  yearFrom?: number | null;
  yearTo?: number | null;
}

export interface ListingSummary {
  id: number;
  slug: string;
  title: string;
  price: number | null;
  category: Category;
  condition: PartCondition;
  city: string;
  coverPhoto?: string;
  sellerType: SellerType;
  fitsLabel?: string;
  status: ListingStatus;
  views: number;
  contactClicks: number;
  featured: boolean;
  sellerVerified: boolean;
  sellerId: number;
  createdAt: string;
}

export interface SellerSummary {
  id: number;
  displayName: string;
  sellerType: SellerType;
  verified: boolean;
  city?: string;
  listingsCount: number;
  avatarUrl?: string;
  phone?: string;
  whatsapp?: string;
  facebookUrl?: string;
  memberSince?: string;
}

export interface ListingDetail {
  id: number;
  slug: string;
  title: string;
  description?: string;
  price: number | null;
  negotiable: boolean;
  category: Category;
  condition: PartCondition;
  city: string;
  oemReference?: string;
  status: ListingStatus;
  views: number;
  photos: string[];
  fits: VehicleFit[];
  seller: SellerSummary;
  featured: boolean;
  createdAt: string;
  delivery?: boolean | null;
  warranty?: boolean | null;
}

export interface ListingRequest {
  title: string;
  description?: string;
  category: Category;
  condition: PartCondition;
  price: number | null;
  negotiable: boolean;
  city: string;
  oemReference?: string;
  photos: string[];
  fits: VehicleFit[];
  delivery?: boolean | null;
  warranty?: boolean | null;
}

export interface ListingFilter {
  q?: string;
  category?: Category;
  condition?: PartCondition;
  make?: string;
  model?: string;
  year?: number;
  city?: string;
  sellerId?: number;
  proOnly?: boolean;
  sort?: 'recent' | 'price_asc' | 'price_desc';
  minPrice?: number;
  maxPrice?: number;
  days?: number;
  page?: number;
  size?: number;
}

export interface CarrierOption {
  carrier: Carrier;
  label: string;
  fee: number;
  minDays: number;
  maxDays: number;
}

export interface SellerQuote {
  price: number;
  commissionRate: number;
  commission: number;
  sellerNet: number;
}

export interface CheckoutQuote {
  itemPrice: number;
  shippingFee: number;
  protectionFee: number;
  codFee: number;
  total: number;
  commission: number;
  sellerNet: number;
}

export interface CreateOrderRequest {
  listingId: number;
  carrier: Carrier;
  paymentMethod: PaymentMethod;
  fullName: string;
  phone: string;
  address: string;
  city: string;
  postalCode?: string;
}

export interface OrderEvent {
  status: OrderStatus;
  label: string;
  location?: string;
  createdAt: string;
}

export interface OrderSummary {
  id: number;
  reference: string;
  listingId: number;
  listingTitle: string;
  coverPhoto?: string;
  total: number;
  sellerNet: number;
  status: OrderStatus;
  carrier: Carrier;
  counterpart: string;
  createdAt: string;
}

export interface OrderDetail {
  id: number;
  reference: string;
  listingId: number;
  listingTitle: string;
  coverPhoto?: string;
  sellerName: string;
  sellerCity: string;
  buyerName: string;
  carrier: Carrier;
  carrierLabel: string;
  paymentMethod: PaymentMethod;
  itemPrice: number;
  shippingFee: number;
  protectionFee: number;
  codFee: number;
  total: number;
  commission?: number;
  sellerNet?: number;
  status: OrderStatus;
  trackingNumber?: string;
  shipFullName?: string;
  shipPhone?: string;
  shipAddress?: string;
  shipCity: string;
  shipPostalCode?: string;
  createdAt: string;
  deliveredAt?: string;
  autoConfirmAt?: string;
  viewerIsBuyer: boolean;
  viewerIsSeller: boolean;
  events: OrderEvent[];
}

export interface WalletTransaction {
  id: number;
  type: TxType;
  status: TxStatus;
  amount: number;
  commission: number;
  label: string;
  orderReference?: string;
  payoutMethod?: PayoutMethod;
  createdAt: string;
}

export interface WalletSummary {
  available: number;
  pending: number;
  salesCount: number;
  activeListings: number;
  totalViews: number;
  recent: WalletTransaction[];
}

export interface ApiError {
  status: number;
  message: string;
  fields?: Record<string, string>;
}

export interface PartRequest {
  id: number;
  make: string;
  model: string;
  year?: number | null;
  category?: Category | null;
  description: string;
  city?: string;
  status: 'OPEN' | 'CLOSED';
  createdAt: string;
  author: { id: number; displayName: string; avatarUrl?: string; phone?: string; whatsapp?: string; facebookUrl?: string };
  mine: boolean;
  photoUrl?: string | null;
  vin?: string | null;
  followToken?: string | null;
}

export interface MatchedListing {
  id: number;
  title: string;
  slug: string;
  price: number | null;
  city?: string | null;
  photo?: string | null;
  strong: boolean;
}

export interface MyRequest {
  id: number;
  make: string;
  model: string;
  year?: number | null;
  description: string;
  city?: string | null;
  photoUrl?: string | null;
  status: 'OPEN' | 'CLOSED';
  createdAt: string;
  sent: number;
  answered: number;
  offers: RequestOffer[];
  listings?: MatchedListing[];
}

export interface PartRequestCreate {
  make: string;
  model: string;
  year?: number | null;
  category?: Category | null;
  description: string;
  city?: string;
  photoUrl?: string | null;
  vin?: string | null;
}

export interface VinInfo {
  vin: string;
  make: string | null;
  model: string | null;
  year: number | null;
}

export interface Review {
  id: number;
  rating: number;
  comment?: string;
  authorName: string;
  authorAvatar?: string;
  createdAt: string;
}

export interface SellerProfile {
  id: number;
  displayName: string;
  sellerType: SellerType;
  verified: boolean;
  city?: string;
  address?: string;
  openingHours?: string;
  bio?: string;
  avatarUrl?: string;
  phone?: string;
  whatsapp?: string;
  facebookUrl?: string;
  memberSince?: string;
  listingsCount: number;
  rating: number | null;
  reviewsCount: number;
  fastResponder?: boolean;
  salesViaFerraille?: number;
}

export interface CasseCard {
  id: number;
  displayName: string;
  verified: boolean;
  city?: string;
  address?: string;
  openingHours?: string;
  avatarUrl?: string;
  phone?: string;
  whatsapp?: string;
  facebookUrl?: string;
  listingsCount: number;
  rating: number | null;
  reviewsCount: number;
}

export interface SavedSearch {
  id: number;
  label: string;
  q?: string;
  category?: Category | null;
  make?: string;
  model?: string;
  year?: number | null;
  city?: string;
  newCount: number;
  createdAt: string;
}

export interface SavedSearchCreate {
  q?: string;
  category?: Category | null;
  make?: string;
  model?: string;
  year?: number | null;
  city?: string;
}

export interface AlertCounts {
  newListings: number;
  matchingRequests: number;
}

export interface VehicleEntry {
  make: string;
  model: string | null;
  makeSlug: string;
  modelSlug: string | null;
  count: number;
}

export interface MessageCreate {
  name: string;
  phone: string;
  body: string;
  offer?: number | null;
}

export interface SellerRequest {
  token: string;
  title: string;
  city: string | null;
  createdAt: string;
  answer: 'YES' | 'NO' | null;
}

export interface SiteNotification {
  id: number;
  title: string;
  body: string;
  url: string | null;
  read: boolean;
  createdAt: string;
}

export interface InboxMessage {
  id: number;
  listingId: number;
  listingTitle: string;
  listingSlug: string;
  senderName: string;
  senderPhone: string;
  body: string;
  offer: number | null;
  createdAt: string;
  read: boolean;
}

export interface AdminMessage extends InboxMessage {
  sellerId: number;
  sellerName: string;
  managedSeller: boolean;
  sellerPhone?: string | null;
}

export interface AdminContactEvent {
  listingId: number;
  listingTitle: string;
  listingSlug: string;
  sellerName: string;
  channel: 'whatsapp' | 'appel' | 'messenger' | 'message';
  source?: string | null;
  fromAds: boolean;
  createdAt: string;
}

export interface FeedbackSummary {
  totals: { bought: number; answered: number; no_answer: number; total: number };
  latest: {
    listingId: number | null;
    listingTitle: string | null;
    sellerId: number | null;
    sellerName: string | null;
    answer: 'BOUGHT' | 'ANSWERED' | 'NO_ANSWER';
    channel: string | null;
    createdAt: string;
  }[];
}

export interface AdminContacts {
  totals: {
    today: number;
    week: number;
    month: number;
    whatsapp: number;
    appel: number;
    messenger: number;
    message: number;
    ads_today: number;
    requests_today: number;
    ads_visitors_today: number;
  };
  byDay: { day: string; contacts: number }[];
  messages: AdminMessage[];
  events: AdminContactEvent[];
}

export interface DispatchView {
  token: string;
  sellerName: string;
  request: { id: number; make: string; model: string; year?: number | null; category?: Category | null; description: string; city?: string; status: 'OPEN' | 'CLOSED'; createdAt: string; photoUrl?: string | null; vin?: string | null };
  answer?: 'YES' | 'NO' | null;
  price?: number | null;
  note?: string | null;
  buyer?: { name: string; whatsapp?: string; phone?: string } | null;
}

export interface RequestOffer {
  sellerId: number;
  sellerName: string;
  city?: string;
  verified: boolean;
  whatsapp?: string;
  phone?: string;
  price?: number | null;
  note?: string | null;
  answeredAt: string;
}

export interface SuggestedSeller {
  sellerId: number;
  name: string;
  city?: string;
  verified: boolean;
  whatsapp?: string;
  phone?: string;
  matching: number;
  listings: number;
}

export interface DispatchQueueItem {
  dispatchId: number;
  requestId: number;
  requestTitle: string;
  requestCity?: string;
  requestedAt: string;
  sellerId: number;
  sellerName: string;
  sellerWhatsapp?: string;
  sellerPhone?: string;
  link: string;
}

export interface DispatchAnswerItem {
  requestId: number;
  requestTitle: string;
  sellerName: string;
  sellerWhatsapp?: string;
  price?: number | null;
  note?: string | null;
  answeredAt: string;
  buyerName: string;
  buyerWhatsapp?: string;
  buyerPhone?: string;
}

export interface TrackedSeller {
  name: string;
  channel: 'notification' | 'messagerie' | 'whatsapp';
  sentAt: string | null;
  seenAt: string | null;
  answer: 'YES' | 'NO' | null;
  price: number | null;
  answeredAt: string | null;
  whatsAppAt: string | null;
  whatsAppError: string | null;
}

export interface TrackedRequest {
  id: number;
  title: string;
  buyerName: string;
  createdAt: string;
  sent: number;
  seen: number;
  yes: number;
  no: number;
  waiting: number;
  sellers: TrackedSeller[];
}

export interface AdminDispatch {
  queue: DispatchQueueItem[];
  answers: DispatchAnswerItem[];
  totals: { dispatched: number; sent: number; answered: number; available: number };
}

export interface QuickSeller {
  sellerName: string;
  city?: string;
  makes?: string;
  aiEnabled: boolean;
  activeListings: number;
}

export interface PartIdentification {
  part: string;
  category: Category;
  make?: string | null;
  model?: string | null;
  condition: PartCondition;
  confidence?: string | null;
  query: string;
  note?: string | null;
}

export interface FollowUpView {
  sellerName: string;
  piece: string;
  answer: 'BOUGHT' | 'ANSWERED' | 'NO_ANSWER' | null;
}

export type OrderMode = 'LIVRAISON' | 'LOUAGE' | 'RETRAIT';
export type PieceOrderStatus = 'NEW' | 'ACCEPTED' | 'REFUSED' | 'CANCELLED' | 'DONE' | 'NOT_DONE';

export interface PieceOrderView {
  listingId: number;
  piece: string;
  price: number | null;
  photo: string | null;
  sellerName: string;
  sellerCity: string | null;
  sellerPhone: string | null;
  buyerName: string;
  buyerPhone: string | null;
  city: string;
  mode: OrderMode;
  finalMode: OrderMode | null;
  note: string | null;
  status: PieceOrderStatus;
  createdAt: string;
}

export interface AdminPieceOrder {
  id: number;
  listingId: number;
  piece: string;
  seller: string;
  city: string;
  mode: OrderMode;
  status: PieceOrderStatus;
  sellerSent: boolean;
  source: string | null;
  createdAt: string;
  sellerPhone: string | null;
  sellerToken: string;
  buyerToken: string;
  buyerName: string;
  sellerError: string | null;
  openedAt: string | null;
  answeredAt: string | null;
  buyerSent: boolean;
  doneAt: string | null;
  test: boolean;
}

export interface AvailabilityPiece {
  id: number;
  title: string;
  price: number | null;
  photo: string | null;
  contacts: number;
  answer: 'SOLD' | 'AVAILABLE' | null;
  via: boolean | null;
}

export interface AvailabilityView {
  sellerName: string;
  pieces: AvailabilityPiece[];
}

export type StoryKind = 'PHOTO' | 'VIDEO';

export interface StoryItem {
  id: number;
  kind: StoryKind;
  mediaUrl: string;
  posterUrl?: string;
  caption?: string;
  listingId?: number;
  createdAt: string;
}

export interface SellerStories {
  sellerId: number;
  sellerName: string;
  avatarUrl?: string;
  stories: StoryItem[];
}

export interface MyStory {
  id: number;
  kind: StoryKind;
  status: 'PROCESSING' | 'READY' | 'FAILED';
  mediaUrl?: string;
  posterUrl?: string;
  caption?: string;
  views: number;
  createdAt: string;
  expiresAt: string;
}

export interface WantedForListing {
  id: number;
  make: string;
  model: string;
  year: number | null;
  description: string;
  city: string | null;
  buyerName: string;
  whatsapp: string | null;
  phone: string | null;
  createdAt: string;
  samePart: boolean;
}
