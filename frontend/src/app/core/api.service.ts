import { HttpClient, HttpErrorResponse, HttpEvent, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, from, map, switchMap } from 'rxjs';
import { shrinkImage } from './image-resize';
import {
  AlertCounts,
  AdminDispatch,
  DispatchView,
  PartIdentification,
  QuickSeller,
  RequestOffer,
  SuggestedSeller,
  AdminContacts,
  InboxMessage, SellerRequest, SiteNotification,
  MessageCreate,
  CasseCard,
  PartRequest,
  PartRequestCreate,
  Review,
  SavedSearch,
  SavedSearchCreate,
  SellerProfile,
  VehicleEntry,
  Carrier,
  CarrierOption,
  CheckoutQuote,
  CreateOrderRequest,
  ListingDetail,
  ListingFilter,
  ListingRequest,
  ListingSummary,
  OrderDetail,
  OrderSummary,
  Page,
  PaymentMethod,
  PayoutMethod,
  SellerQuote,
  SellerType,
  User,
  WalletSummary,
  WalletTransaction,
  FollowUpView,
  AvailabilityView,
  PieceOrderView,
  VinInfo,
  MyRequest,
  MyStory,
  SellerStories, WantedForListing } from './models';

export interface ProfileUpdate {
  fullName: string;
  phone?: string;
  whatsapp?: string;
  facebookUrl?: string;
  city?: string;
  sellerType: SellerType;
  shopName?: string;
  address?: string;
  openingHours?: string;
  bio?: string;
  makes?: string;
}

export interface SellerDashboard {
  viewsWeek: number;
  contactsWeek: number;
  pendingRequests: number;
  activeListings: number;
}

@Injectable({ providedIn: 'root' })
export class ApiService {
  private readonly http = inject(HttpClient);

  searchListings(filter: ListingFilter): Observable<Page<ListingSummary>> {
    let params = new HttpParams();
    Object.entries(filter).forEach(([key, value]) => {
      if (value !== undefined && value !== null && value !== '') {
        params = params.set(key, String(value));
      }
    });
    return this.http.get<Page<ListingSummary>>('/api/listings', { params });
  }

  listingsByIds(ids: number[]): Observable<ListingSummary[]> {
    return this.http.get<ListingSummary[]>('/api/listings/batch', { params: { ids: ids.join(',') } });
  }

  listing(id: number): Observable<ListingDetail> {
    return this.http.get<ListingDetail>(`/api/listings/${id}`);
  }

  similarListings(id: number, size = 8): Observable<ListingSummary[]> {
    return this.http.get<ListingSummary[]>(`/api/listings/${id}/similaires`, { params: { size } });
  }

  myListings(): Observable<Page<ListingSummary>> {
    return this.http.get<Page<ListingSummary>>('/api/listings/mine');
  }

  createListing(request: ListingRequest): Observable<ListingDetail> {
    return this.http.post<ListingDetail>('/api/listings', request);
  }

  markSold(id: number, viaFerraille: boolean | null): Observable<void> {
    return this.http.post<void>(`/api/listings/${id}/sold`, { viaFerraille });
  }

  archiveListing(id: number): Observable<void> {
    return this.http.delete<void>(`/api/listings/${id}`);
  }

  stories(): Observable<SellerStories[]> {
    return this.http.get<SellerStories[]>('/api/stories');
  }

  sellerStories(sellerId: number): Observable<SellerStories[]> {
    return this.http.get<SellerStories[]>(`/api/sellers/${sellerId}/stories`);
  }

  myStories(): Observable<MyStory[]> {
    return this.http.get<MyStory[]>('/api/stories/mine');
  }

  createStory(file: File, caption: string, listingId: number | null): Observable<HttpEvent<MyStory>> {
    const prepared = file.type.startsWith('image/') ? from(shrinkImage(file)) : from(Promise.resolve(file));
    return prepared.pipe(
      switchMap((f) => {
        const form = new FormData();
        form.append('file', f);
        if (caption.trim()) {
          form.append('caption', caption.trim());
        }
        if (listingId) {
          form.append('listingId', String(listingId));
        }
        return this.http.post<MyStory>('/api/stories', form, { reportProgress: true, observe: 'events' });
      }),
    );
  }

  deleteStory(id: number): Observable<void> {
    return this.http.delete<void>(`/api/stories/${id}`);
  }

  viewStory(id: number): Observable<void> {
    return this.http.post<void>(`/api/stories/${id}/vue`, {});
  }

  reportStory(id: number): Observable<void> {
    return this.http.post<void>(`/api/stories/${id}/signaler`, {});
  }

  uploadPhotos(files: File[]): Observable<string[]> {
    return from(Promise.all(files.map((f) => shrinkImage(f)))).pipe(
      switchMap((small) => {
        const form = new FormData();
        small.forEach((f) => form.append('files', f));
        return this.http.post<{ urls: string[] }>('/api/uploads', form);
      }),
      map((r) => r.urls),
    );
  }

  shippingOptions(): Observable<CarrierOption[]> {
    return this.http.get<CarrierOption[]>('/api/shipping/options');
  }

  sellerQuote(price: number): Observable<SellerQuote> {
    return this.http.get<SellerQuote>('/api/pricing/seller', { params: { price } });
  }

  checkoutQuote(listingId: number, carrier: Carrier, paymentMethod: PaymentMethod): Observable<CheckoutQuote> {
    return this.http.get<CheckoutQuote>('/api/pricing/checkout', { params: { listingId, carrier, paymentMethod } });
  }

  createOrder(request: CreateOrderRequest): Observable<OrderDetail> {
    return this.http.post<OrderDetail>('/api/orders', request);
  }

  orders(role: 'buyer' | 'seller'): Observable<Page<OrderSummary>> {
    return this.http.get<Page<OrderSummary>>('/api/orders', { params: { role } });
  }

  order(id: number): Observable<OrderDetail> {
    return this.http.get<OrderDetail>(`/api/orders/${id}`);
  }

  orderAction(id: number, action: 'ship' | 'confirm' | 'cancel'): Observable<OrderDetail> {
    return this.http.post<OrderDetail>(`/api/orders/${id}/${action}`, {});
  }

  dispute(id: number, reason: string): Observable<OrderDetail> {
    return this.http.post<OrderDetail>(`/api/orders/${id}/dispute`, { reason });
  }

  createListingsBulk(listings: ListingRequest[]): Observable<ListingDetail[]> {
    return this.http.post<ListingDetail[]>('/api/listings/bulk', { listings });
  }

  requests(filter: { make?: string; model?: string; city?: string; page?: number } = {}): Observable<Page<PartRequest>> {
    let params = new HttpParams();
    for (const [k, v] of Object.entries(filter)) {
      if (v !== undefined && v !== null && v !== '') {
        params = params.set(k, String(v));
      }
    }
    return this.http.get<Page<PartRequest>>('/api/requests', { params });
  }

  requestsForMe(): Observable<PartRequest[]> {
    return this.http.get<PartRequest[]>('/api/requests/for-me');
  }

  myRequests(): Observable<Page<PartRequest>> {
    return this.http.get<Page<PartRequest>>('/api/requests/mine');
  }

  dispatchView(token: string): Observable<DispatchView> {
    return this.http.get<DispatchView>(`/api/r/${encodeURIComponent(token)}`);
  }

  dispatchAnswer(token: string, body: { available: boolean; price?: number | null; note?: string }): Observable<DispatchView> {
    return this.http.post<DispatchView>(`/api/r/${encodeURIComponent(token)}`, body);
  }

  followUp(token: string): Observable<FollowUpView> {
    return this.http.get<FollowUpView>(`/api/suivi/${encodeURIComponent(token)}`);
  }

  createPieceOrder(body: { listingId: number; name: string; phone: string; city: string; mode: string; note: string; source: string | null }): Observable<{ token: string }> {
    return this.http.post<{ token: string }>('/api/commandes', body);
  }

  pieceOrder(token: string, seller = false): Observable<PieceOrderView> {
    return this.http.get<PieceOrderView>(`/api/commandes/${seller ? 'v/' : ''}${encodeURIComponent(token)}`);
  }

  pieceOrderAnswer(token: string, seller: boolean, action: string, mode: string | null = null): Observable<PieceOrderView> {
    return this.http.post<PieceOrderView>(`/api/commandes/${seller ? 'v/' : ''}${encodeURIComponent(token)}`, { action, mode });
  }

  availability(token: string): Observable<AvailabilityView> {
    return this.http.get<AvailabilityView>(`/api/dispo/${encodeURIComponent(token)}`);
  }

  availabilityAnswer(token: string, listingId: number, sold: boolean, via: boolean | null): Observable<AvailabilityView> {
    return this.http.post<AvailabilityView>(`/api/dispo/${encodeURIComponent(token)}/${listingId}`, { sold, via });
  }

  followUpAnswer(token: string, answer: 'BOUGHT' | 'ANSWERED' | 'NO_ANSWER'): Observable<FollowUpView> {
    return this.http.post<FollowUpView>(`/api/suivi/${encodeURIComponent(token)}`, { answer });
  }

  requestOffers(id: number): Observable<RequestOffer[]> {
    return this.http.get<RequestOffer[]>(`/api/requests/${id}/offers`);
  }

  requestSellers(id: number): Observable<SuggestedSeller[]> {
    return this.http.get<SuggestedSeller[]>(`/api/requests/${id}/sellers`);
  }

  recordSellerContact(requestId: number, sellerId: number, channel: 'whatsapp' | 'appel'): Observable<void> {
    return this.keepalivePost(`/api/requests/${requestId}/sellers/${sellerId}/contact?channel=${channel}`);
  }

  requestOfferCounts(ids: number[]): Observable<Record<string, number>> {
    return this.http.get<Record<string, number>>('/api/requests/offer-counts', { params: { ids: ids.join(',') } });
  }

  adminDispatch(): Observable<AdminDispatch> {
    return this.http.get<AdminDispatch>('/api/admin/dispatch');
  }

  adminDispatchSent(id: number): Observable<void> {
    return this.http.post<void>(`/api/admin/dispatch/${id}/sent`, {});
  }

  adminDispatchSkip(id: number): Observable<void> {
    return this.http.delete<void>(`/api/admin/dispatch/${id}`);
  }

  adminDispatchRefresh(): Observable<{ created: number }> {
    return this.http.post<{ created: number }>('/api/admin/dispatch/refresh', {});
  }

  quickSeller(token: string): Observable<QuickSeller> {
    return this.http.get<QuickSeller>(`/api/quick/${encodeURIComponent(token)}`);
  }

  startGuestSeller(body: { name: string; whatsapp: string; city?: string; shopName?: string; email?: string }): Observable<{ url: string; token: string }> {
    let source: string | undefined;
    try {
      source = sessionStorage.getItem('ferraille.src') ?? undefined;
    } catch {
      source = undefined;
    }
    return this.http.post<{ url: string; token: string }>('/api/quick/start', { ...body, source });
  }

  quickUpload(token: string, files: File[]): Observable<string[]> {
    return from(Promise.all(files.map((f) => shrinkImage(f)))).pipe(
      switchMap((small) => {
        const form = new FormData();
        small.forEach((f) => form.append('files', f));
        return this.http.post<{ urls: string[] }>(`/api/quick/${encodeURIComponent(token)}/uploads`, form);
      }),
      map((r) => r.urls),
    );
  }

  updateListingPhotos(id: number, photos: string[]): Observable<ListingDetail> {
    return this.http.put<ListingDetail>(`/api/listings/${id}/photos`, { photos });
  }

  quickUpdatePhotos(token: string, id: number, photos: string[]): Observable<ListingDetail> {
    return this.http.put<ListingDetail>(`/api/quick/${encodeURIComponent(token)}/listings/${id}/photos`, { photos });
  }

  quickPublish(token: string, body: ListingRequest): Observable<ListingDetail> {
    return this.http.post<ListingDetail>(`/api/quick/${encodeURIComponent(token)}/listings`, body);
  }

  quickIdentify(token: string, file: File): Observable<PartIdentification> {
    const form = new FormData();
    form.append('file', file);
    return this.http.post<PartIdentification>(`/api/quick/${encodeURIComponent(token)}/identify`, form);
  }

  identify(file: File): Observable<PartIdentification> {
    const form = new FormData();
    form.append('file', file);
    return this.http.post<PartIdentification>('/api/identify', form);
  }

  myPublishLink(): Observable<{ url: string; token: string }> {
    return this.http.get<{ url: string; token: string }>('/api/me/publish-link');
  }

  adminPublishLink(userId: number): Observable<{ url: string; token: string }> {
    return this.http.post<{ url: string; token: string }>(`/api/admin/users/${userId}/publish-link`, {});
  }

  vinLookup(vin: string): Observable<VinInfo> {
    return this.http.get<VinInfo>(`/api/vin/${encodeURIComponent(vin.replace(/[\s-]/g, ''))}`);
  }

  uploadRequestPhoto(file: File): Observable<string> {
    return from(shrinkImage(file)).pipe(
      switchMap((small) => {
        const form = new FormData();
        form.append('file', small);
        return this.http.post<{ urls: string[] }>('/api/uploads/demande', form);
      }),
      map((r) => r.urls[0]),
    );
  }

  createQuickRequest(body: PartRequestCreate & { name: string; whatsapp: string }): Observable<PartRequest> {
    return this.http.post<PartRequest>('/api/requests/quick', body);
  }

  plateYear(q: string): Observable<{ estimate: { series: number; year: number | null; month: number | null; precise: boolean; label: string } | null }> {
    return this.http.get<{ estimate: { series: number; year: number | null; month: number | null; precise: boolean; label: string } | null }>('/api/plaque', { params: { q } });
  }

  wantedForListing(listingId: number): Observable<WantedForListing[]> {
    return this.http.get<WantedForListing[]>(`/api/listings/${listingId}/demandes`);
  }

  convertListingToRequest(listingId: number): Observable<PartRequest> {
    return this.http.post<PartRequest>(`/api/listings/${listingId}/en-demande`, {});
  }

  createRequest(body: PartRequestCreate): Observable<PartRequest> {
    return this.http.post<PartRequest>('/api/requests', body);
  }

  closeRequest(id: number): Observable<void> {
    return this.http.post<void>(`/api/requests/${id}/close`, {});
  }

  seller(id: number): Observable<SellerProfile> {
    return this.http.get<SellerProfile>(`/api/sellers/${id}`);
  }

  reviews(sellerId: number): Observable<Review[]> {
    return this.http.get<Review[]>(`/api/sellers/${sellerId}/reviews`);
  }

  review(sellerId: number, rating: number, comment: string): Observable<Review> {
    return this.http.post<Review>(`/api/sellers/${sellerId}/reviews`, { rating, comment });
  }

  vehicles(): Observable<VehicleEntry[]> {
    return this.http.get<VehicleEntry[]>('/api/vehicles');
  }

  publishFor(userId: number, listings: ListingRequest[]): Observable<ListingDetail[]> {
    return this.http.post<ListingDetail[]>(`/api/admin/users/${userId}/listings/bulk`, { listings });
  }

  createManagedSeller(body: {
    fullName: string;
    shopName?: string;
    sellerType: SellerType;
    whatsapp?: string;
    phone?: string;
    city?: string;
    address?: string;
    consent: boolean;
  }): Observable<{ id: number; name: string }> {
    return this.http.post<{ id: number; name: string }>('/api/admin/sellers', body);
  }

  casses(city?: string): Observable<CasseCard[]> {
    const params = city ? new HttpParams().set('city', city) : undefined;
    return this.http.get<CasseCard[]>('/api/casses', { params });
  }

  alerts(): Observable<SavedSearch[]> {
    return this.http.get<SavedSearch[]>('/api/alerts');
  }

  alertCounts(): Observable<AlertCounts> {
    return this.http.get<AlertCounts>('/api/alerts/count');
  }

  createAlert(body: SavedSearchCreate): Observable<SavedSearch> {
    return this.http.post<SavedSearch>('/api/alerts', body);
  }

  alertSeen(id: number): Observable<void> {
    return this.http.post<void>(`/api/alerts/${id}/seen`, {});
  }

  deleteAlert(id: number): Observable<void> {
    return this.http.delete<void>(`/api/alerts/${id}`);
  }

  adminToggleVerified(userId: number): Observable<{ verified: boolean }> {
    return this.http.post<{ verified: boolean }>(`/api/admin/users/${userId}/verified`, {});
  }

  adminToggleFeatured(listingId: number): Observable<{ featured: boolean }> {
    return this.http.post<{ featured: boolean }>(`/api/admin/listings/${listingId}/featured`, {});
  }

  adminArchive(listingId: number): Observable<void> {
    return this.http.post<void>(`/api/admin/listings/${listingId}/archive`, {});
  }

  myRequest(token: string): Observable<MyRequest> {
    return this.http.get<MyRequest>(`/api/ma-demande/${encodeURIComponent(token)}`);
  }

  myRequestContact(token: string, sellerId: number, channel: 'whatsapp' | 'appel'): Observable<void> {
    return this.keepalivePost(`/api/ma-demande/${encodeURIComponent(token)}/contact/${sellerId}?channel=${channel}`);
  }

  unreachableFromMyRequest(token: string, sellerId: number): Observable<{ done: boolean }> {
    return this.http.post<{ done: boolean }>(`/api/ma-demande/${encodeURIComponent(token)}/injoignable/${sellerId}`, {});
  }

  reviewFromMyRequest(token: string, sellerId: number, rating: number, comment: string): Observable<{ saved: boolean }> {
    return this.http.post<{ saved: boolean }>(`/api/ma-demande/${encodeURIComponent(token)}/avis/${sellerId}`, { rating, comment });
  }

  closeMyRequest(token: string): Observable<{ closed: boolean }> {
    return this.http.post<{ closed: boolean }>(`/api/ma-demande/${encodeURIComponent(token)}/fermer`, {});
  }

  recordContact(id: number, channel: 'whatsapp' | 'appel' | 'messenger' = 'whatsapp'): Observable<void> {
    return this.keepalivePost(`/api/listings/${id}/contact?channel=${channel}`);
  }

  private keepalivePost(path: string): Observable<void> {
    const headers: Record<string, string> = {};
    let url = path;
    try {
      const src = sessionStorage.getItem('ferraille.src');
      if (src) {
        url += `${url.includes('?') ? '&' : '?'}src=${encodeURIComponent(src)}`;
      }
      const token = localStorage.getItem('ferraille.token');
      if (token) {
        headers['Authorization'] = `Bearer ${token}`;
      }
      if (localStorage.getItem('ferraille.staff') === '1') {
        headers['X-Ferraille-Staff'] = '1';
      }
    } catch {
      return this.http.post<void>(url, {});
    }
    if (typeof fetch === 'function') {
      return from(fetch(url, { method: 'POST', headers, keepalive: true }).then(() => undefined));
    }
    return this.http.post<void>(url, {});
  }


  sendMessage(listingId: number, body: MessageCreate): Observable<void> {
    return this.http.post<void>(`/api/listings/${listingId}/messages`, body);
  }

  favorite(listingId: number, key: string): Observable<{ favorites: number }> {
    return this.http.post<{ favorites: number }>(`/api/listings/${listingId}/favorite`, { key });
  }

  unfavorite(listingId: number, key: string): Observable<{ favorites: number }> {
    return this.http.post<{ favorites: number }>(`/api/listings/${listingId}/unfavorite`, { key });
  }

  inbox(): Observable<InboxMessage[]> {
    return this.http.get<InboxMessage[]>('/api/messages');
  }

  sellerDashboard(): Observable<SellerDashboard> {
    return this.http.get<SellerDashboard>('/api/me/tableau');
  }

  sellerRequests(): Observable<SellerRequest[]> {
    return this.http.get<SellerRequest[]>('/api/messages/requests');
  }

  notifications(): Observable<SiteNotification[]> {
    return this.http.get<SiteNotification[]>('/api/notifications');
  }

  notificationPageSeen(path: string): Observable<void> {
    return this.http.post<void>('/api/notifications/page-vue', { path });
  }

  markNotificationRead(id: number): Observable<void> {
    return this.http.post<void>(`/api/notifications/${id}/read`, {});
  }

  adminMessageBuyer(requestId: number, body: string): Observable<{ compte: boolean; email: boolean; notifications: boolean }> {
    return this.http.post<{ compte: boolean; email: boolean; notifications: boolean }>(`/api/admin/requests/${requestId}/message`, { body });
  }

  unreadMessages(): Observable<{ count: number }> {
    return this.http.get<{ count: number }>('/api/messages/unread');
  }

  markMessageRead(id: number): Observable<void> {
    return this.http.post<void>(`/api/messages/${id}/read`, {});
  }

  adminContacts(): Observable<AdminContacts> {
    return this.http.get<AdminContacts>('/api/admin/contacts');
  }

  paymentMethods(): Observable<PaymentMethod[]> {
    return this.http.get<PaymentMethod[]>('/api/pricing/payment-methods');
  }

  deliveryStatus(id: number, status: 'IN_TRANSIT' | 'DELIVERED'): Observable<OrderDetail> {
    return this.http.post<OrderDetail>(`/api/orders/${id}/delivery-status`, { status });
  }

  updateProfile(profile: ProfileUpdate): Observable<User> {
    return this.http.put<User>('/api/me', profile);
  }

  changePassword(currentPassword: string, newPassword: string): Observable<void> {
    return this.http.put<void>('/api/me/password', { currentPassword, newPassword });
  }

  wallet(): Observable<WalletSummary> {
    return this.http.get<WalletSummary>('/api/wallet');
  }

  requestPayout(amount: number, method: PayoutMethod, destination: string): Observable<WalletTransaction> {
    return this.http.post<WalletTransaction>('/api/wallet/payouts', { amount, method, destination });
  }
}

export function errorMessage(error: unknown): string {
  if (error instanceof HttpErrorResponse) {
    if (error.status === 0) {
      return 'Connexion impossible. Vérifie ta connexion internet.';
    }
    const body = error.error as { message?: string; fields?: Record<string, string> } | null;
    if (body?.fields) {
      const first = Object.values(body.fields)[0];
      if (first) {
        return `${body.message ?? 'Erreur'} : ${first}`;
      }
    }
    if (body?.message) {
      return body.message;
    }
  }
  return 'Une erreur est survenue. Réessaie.';
}
