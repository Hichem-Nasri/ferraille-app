import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Observable, tap } from 'rxjs';
import { AuthConfig, AuthResponse, SellerType, User } from './models';

const TOKEN_KEY = 'ferraille.token';
const USER_KEY = 'ferraille.user';

export interface RegisterPayload {
  fullName: string;
  email: string;
  phone?: string;
  password: string;
  city?: string;
  sellerType: SellerType;
  shopName?: string;
}

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly currentUser = signal<User | null>(readUser());

  readonly user = this.currentUser.asReadonly();
  readonly isLoggedIn = computed(() => this.currentUser() !== null);

  get token(): string | null {
    return localStorage.getItem(TOKEN_KEY);
  }

  login(email: string, password: string): Observable<AuthResponse> {
    return this.http.post<AuthResponse>('/api/auth/login', { email, password }).pipe(tap((r) => this.store(r)));
  }

  loginWithLink(token: string): Observable<AuthResponse> {
    return this.http.post<AuthResponse>('/api/auth/lien', { token }).pipe(tap((r) => this.store(r)));
  }

  forgotPassword(email: string): Observable<void> {
    return this.http.post<void>('/api/auth/mot-de-passe-oublie', { email });
  }

  resetPassword(token: string, password: string): Observable<AuthResponse> {
    return this.http.post<AuthResponse>('/api/auth/nouveau-mot-de-passe', { token, password }).pipe(tap((r) => this.store(r)));
  }

  facebookLogin(accessToken: string): Observable<AuthResponse> {
    return this.http.post<AuthResponse>('/api/auth/facebook', { accessToken }).pipe(tap((r) => this.store(r)));
  }

  config(): Observable<AuthConfig> {
    return this.http.get<AuthConfig>('/api/auth/config');
  }

  deleteAccount(): Observable<void> {
    return this.http.delete<void>('/api/me');
  }

  register(payload: RegisterPayload): Observable<AuthResponse> {
    return this.http.post<AuthResponse>('/api/auth/register', payload).pipe(tap((r) => this.store(r)));
  }

  setUser(user: User): void {
    localStorage.setItem(USER_KEY, JSON.stringify(user));
    this.currentUser.set(user);
  }

  logout(): void {
    localStorage.removeItem(TOKEN_KEY);
    localStorage.removeItem(USER_KEY);
    this.currentUser.set(null);
  }

  private store(response: AuthResponse): void {
    localStorage.setItem(TOKEN_KEY, response.token);
    localStorage.setItem(USER_KEY, JSON.stringify(response.user));
    this.currentUser.set(response.user);
  }
}

function readUser(): User | null {
  try {
    const raw = localStorage.getItem(USER_KEY);
    return raw && localStorage.getItem(TOKEN_KEY) ? (JSON.parse(raw) as User) : null;
  } catch {
    return null;
  }
}
