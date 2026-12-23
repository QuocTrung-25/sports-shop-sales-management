import { HttpClient } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { Observable, tap } from 'rxjs';
import { environment } from '../../../environments/environment';
import { AuthResponse } from '../models/user.model';

@Injectable({ providedIn: 'root' })
export class AuthService {
  constructor(private readonly http: HttpClient) {}

  login(username: string, password: string): Observable<AuthResponse> {
    return this.http.post<AuthResponse>(`${environment.apiUrl}/auth/login`, { username, password })
      .pipe(tap((session) => this.saveSession(session)));
  }

  register(username: string, password: string, fullName: string, phone: string, email: string): Observable<AuthResponse> {
    return this.http.post<AuthResponse>(`${environment.apiUrl}/auth/register`, { username, password, fullName, phone, email })
      .pipe(tap((session) => this.saveSession(session)));
  }

  getRole(): string | null {
    return localStorage.getItem('role');
  }

  getUsername(): string | null {
    return localStorage.getItem('username');
  }

  isLoggedIn(): boolean {
    return !!localStorage.getItem('token');
  }

  logout(): void {
    localStorage.removeItem('role');
    localStorage.removeItem('token');
    localStorage.removeItem('username');
  }

  private saveSession(session: AuthResponse): void {
    localStorage.setItem('role', session.role);
    localStorage.setItem('token', session.token);
    localStorage.setItem('username', session.username);
  }
}
