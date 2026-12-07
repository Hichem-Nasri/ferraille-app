import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

export type ChatRole = 'BUYER' | 'SELLER' | 'ADMIN';
export type ChatAuthor = 'BUYER' | 'SELLER' | 'TEAM' | 'SYSTEM';

export interface ChatMessage {
  id: number;
  author: ChatAuthor;
  body: string;
  createdAt: string;
}

export interface ConversationView {
  id: number;
  role: ChatRole;
  status: 'OPEN' | 'SOLD';
  soldBy: 'BUYER' | 'SELLER' | 'BOTH' | null;
  listingId: number;
  listingTitle: string;
  listingSlug: string;
  price: number | null;
  photo: string | null;
  sellerName: string;
  buyerName: string;
  buyerPhone: string | null;
  messages: ChatMessage[];
  escalated?: Escalation | null;
}

export interface Escalation {
  id: number;
  make: string;
  model: string;
  year?: number | null;
  description: string;
}

export interface ConversationSummary {
  id: number;
  listingId: number;
  listingTitle: string;
  buyerName: string;
  lastBody: string;
  lastAuthor: ChatAuthor;
  lastMessageAt: string;
  unread: boolean;
  status: 'OPEN' | 'SOLD';
}

export interface AdminConversation {
  id: number;
  listingId: number;
  listingTitle: string;
  sellerId: number;
  sellerName: string;
  sellerPhone: string | null;
  buyerName: string;
  buyerPhone: string;
  sellerToken: string;
  buyerToken: string;
  status: 'OPEN' | 'SOLD';
  soldBy: 'BUYER' | 'SELLER' | 'BOTH' | null;
  messages: number;
  sellerMessages: number;
  lastBody: string;
  lastAuthor: ChatAuthor;
  lastMessageAt: string;
  sellerRead: boolean;
  sellerLinkSentAt: string | null;
  createdAt: string;
  test: boolean;
}

export interface SavedChat {
  id: number;
  k: string;
  listingId: number;
  title: string;
  at: number;
}

export interface BuyerIdentity {
  name: string;
  phone: string;
}

const CHATS_KEY = 'ferraille.chats';
const BUYER_KEY = 'ferraille.buyer';

function read<T>(key: string, fallback: T): T {
  try {
    const raw = localStorage.getItem(key);
    return raw ? (JSON.parse(raw) as T) : fallback;
  } catch {
    return fallback;
  }
}

function write(key: string, value: unknown): void {
  try {
    localStorage.setItem(key, JSON.stringify(value));
  } catch {
    return;
  }
}

@Injectable({ providedIn: 'root' })
export class ChatService {
  private readonly http = inject(HttpClient);

  start(listingId: number, body: { name: string; phone: string; body: string; source: string | null }): Observable<{ id: number; token: string }> {
    return this.http.post<{ id: number; token: string }>(`/api/listings/${listingId}/conversations`, body);
  }

  view(id: number, k: string | null): Observable<ConversationView> {
    return this.http.get<ConversationView>(`/api/conversations/${id}`, { params: k ? { k } : {} });
  }

  post(id: number, k: string | null, body: string): Observable<void> {
    return this.http.post<void>(`/api/conversations/${id}/messages`, { body }, { params: k ? { k } : {} });
  }

  sold(id: number, k: string | null): Observable<void> {
    return this.http.post<void>(`/api/conversations/${id}/sold`, {}, { params: k ? { k } : {} });
  }

  escalate(id: number, k: string | null): Observable<Escalation> {
    return this.http.post<Escalation>(`/api/conversations/${id}/escalate`, {}, { params: k ? { k } : {} });
  }

  mine(): Observable<ConversationSummary[]> {
    return this.http.get<ConversationSummary[]>('/api/my/conversations');
  }

  admin(): Observable<AdminConversation[]> {
    return this.http.get<AdminConversation[]>('/api/admin/conversations');
  }

  linkSent(id: number): Observable<void> {
    return this.http.post<void>(`/api/admin/conversations/${id}/link-sent`, {});
  }

  saved(): SavedChat[] {
    return read<SavedChat[]>(CHATS_KEY, []);
  }

  savedFor(listingId: number): SavedChat | null {
    return this.saved().find((c) => c.listingId === listingId) ?? null;
  }

  remember(chat: SavedChat): void {
    const list = this.saved().filter((c) => c.id !== chat.id);
    list.unshift(chat);
    write(CHATS_KEY, list.slice(0, 30));
  }

  buyer(): BuyerIdentity {
    return read<BuyerIdentity>(BUYER_KEY, { name: '', phone: '' });
  }

  rememberBuyer(identity: BuyerIdentity): void {
    write(BUYER_KEY, identity);
  }
}
