import { HttpClient } from '@angular/common/http';
import { Injectable, signal } from '@angular/core';
import { Observable, catchError, of, switchMap, tap, timeout } from 'rxjs';
import { environment } from '../../../environments/environment';
import { AccountProfile, AccountProfileUpdate, AuthResponse } from '../models/user.model';

interface CsrfResponse {
  headerName: string;
  token: string;
}

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly currentSession = signal<AuthResponse | null>(null);
  readonly session = this.currentSession.asReadonly();

  constructor(private readonly http: HttpClient) {}

  restoreSession(): Observable<AuthResponse | null> {
    return this.getWithSession<AuthResponse>('/auth/session').pipe(
      timeout(5000),
      catchError(() => of(null)),
      tap(session => this.currentSession.set(session))
    );
  }

  getWithSession<T>(path: string, headers?: Record<string, string>): Observable<T> {
    return this.http.get<T>(`${environment.apiUrl}${path}`, { withCredentials: true, headers });
  }

  accountHeaders(session: AuthResponse): Record<string, string> {
    return { 'X-Expected-Account': encodeURIComponent(session.username) };
  }

  login(username: string, password: string): Observable<AuthResponse> {
    return this.writeWithSession<AuthResponse>('POST', '/auth/login', { username: username.trim(), password }, { 'X-Auth-Mode': 'session' })
      .pipe(tap(session => this.currentSession.set(session)));
  }

  register(username: string, password: string, email: string, fullName: string, phone: string): Observable<AuthResponse> {
    return this.writeWithSession<AuthResponse>('POST', '/auth/register', {
      username: username.trim(), password, email: email.trim(), fullName: fullName.trim(), phone: phone.trim()
    }, { 'X-Auth-Mode': 'session' });
  }

  postWithSession<T>(path: string, body: object): Observable<T> {
    return this.writeWithSession<T>('POST', path, body);
  }

  profile(): Observable<AccountProfile> {
    return this.getWithSession<AccountProfile>('/auth/profile');
  }

  updateProfile(update: AccountProfileUpdate): Observable<AccountProfile> {
    const session = this.session();
    return this.writeWithSession<AccountProfile>('PATCH', '/auth/profile', update,
      session ? this.accountHeaders(session) : undefined).pipe(tap(profile => {
        if (session && this.session() === session && profile.username !== session.username) {
          this.currentSession.set({ username: profile.username, role: profile.role });
        }
      }));
  }

  changePassword(currentPassword: string, newPassword: string): Observable<void> {
    return this.writeWithSession<void>('PATCH', '/auth/password', { currentPassword, newPassword })
      .pipe(tap(() => this.clearSession()));
  }

  writeWithSession<T>(method: 'POST' | 'PATCH' | 'DELETE', path: string, body?: object,
                      headers?: Record<string, string>): Observable<T> {
    return this.http.get<CsrfResponse>(`${environment.apiUrl}/auth/csrf`, { withCredentials: true }).pipe(
      switchMap(csrf => this.http.request<T>(method, `${environment.apiUrl}${path}`, {
        body,
        headers: { ...headers, [csrf.headerName]: csrf.token },
        withCredentials: true
      }))
    );
  }

  getUsername(): string | null {
    return this.session()?.username ?? null;
  }

  isLoggedIn(): boolean {
    return this.session() !== null;
  }

  getRole(): AuthResponse['role'] | null {
    return this.session()?.role ?? null;
  }

  homeForRole(role: AuthResponse['role']): string {
    if (role === 'ROLE_ADMIN') return '/admin/dashboard';
    if (role === 'ROLE_SELLER') return '/seller/pos';
    return '/shop';
  }

  logout(): Observable<void> {
    return this.postWithSession<void>('/auth/logout', {}).pipe(tap(() => this.clearSession()));
  }

  clearSession(): void {
    this.currentSession.set(null);
  }
}
