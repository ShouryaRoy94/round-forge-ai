import { HttpClient } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { tap } from 'rxjs';
import { apiUrl } from './api-config';

export interface AuthResponse {
  accessToken: string;
  tokenType: 'Bearer';
  expiresInSeconds: number;
  user: { id: string; email: string; fullName: string };
}

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  readonly signedIn = signal(Boolean(sessionStorage.getItem('roundforge.accessToken')));
  readonly displayName = signal(this.readStoredName());

  register(email: string, password: string, fullName: string) {
    return this.http.post<AuthResponse>(apiUrl('/api/auth/register'), {
      email,
      password,
      fullName,
    }).pipe(tap(response => this.save(response)));
  }

  login(email: string, password: string) {
    return this.http.post<AuthResponse>(apiUrl('/api/auth/login'), {
      email,
      password,
    }).pipe(tap(response => this.save(response)));
  }

  logout() {
    sessionStorage.removeItem('roundforge.accessToken');
    sessionStorage.removeItem('roundforge.user');
    sessionStorage.removeItem('roundforge.fullName');
    this.signedIn.set(false);
    this.displayName.set('');
  }

  private save(response: AuthResponse) {
    sessionStorage.setItem('roundforge.accessToken', response.accessToken);
    sessionStorage.setItem('roundforge.user', JSON.stringify(response.user));
    sessionStorage.setItem('roundforge.fullName', response.user.fullName);
    this.signedIn.set(true);
    this.displayName.set(response.user.fullName);
  }

  private readStoredName(): string {
    const savedName = sessionStorage.getItem('roundforge.fullName');
    if (savedName) return savedName;
    const savedUser = sessionStorage.getItem('roundforge.user');
    if (!savedUser) return '';
    try {
      const user: unknown = JSON.parse(savedUser);
      if (user && typeof user === 'object' && 'fullName' in user
        && typeof user.fullName === 'string') {
        return user.fullName;
      }
    } catch {
      sessionStorage.removeItem('roundforge.user');
    }
    return '';
  }
}
