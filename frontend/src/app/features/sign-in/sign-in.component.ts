import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { HttpErrorResponse } from '@angular/common/http';
import { AuthService } from '../../core/auth.service';
import { FeedbackService } from '../../core/feedback.service';

type AuthMode = 'login' | 'register';

@Component({
  standalone: true,
  imports: [FormsModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <main class="page" style="max-width:520px">
      <section class="card">
        <h1>{{ mode() === 'register' ? 'Create your Round Forge account' : 'Welcome back' }}</h1>
        <p class="muted">
          {{ mode() === 'register'
            ? 'Create an account to save your interview practice and reports.'
            : 'Sign in to continue your interview practice.' }}
        </p>

        @if (mode() === 'register') {
          <label class="field">Full name
            <input [ngModel]="fullName()" (ngModelChange)="fullName.set($event)"
              name="fullName" autocomplete="name" maxlength="200">
          </label>
        }
        <label class="field">Email
          <input [ngModel]="email()" (ngModelChange)="email.set($event)"
            name="email" type="email" autocomplete="email" maxlength="320">
        </label>
        <label class="field">Password
          <input [ngModel]="password()" (ngModelChange)="password.set($event)"
            name="password" type="password"
            [autocomplete]="mode() === 'register' ? 'new-password' : 'current-password'"
            maxlength="72" (keydown.enter)="submit()">
        </label>
        @if (mode() === 'register') {
          <p class="muted">Use at least 12 characters. Passwords are hashed before they are stored.</p>
        }
        <button class="button" (click)="submit()" [disabled]="busy()">
          {{ busy() ? 'Please wait…' : (mode() === 'register' ? 'Create account' : 'Sign in') }}
        </button>
        <p class="muted" style="margin-top:1rem">
          {{ mode() === 'register' ? 'Already registered?' : 'New to Round Forge?' }}
          <button class="button secondary" style="padding:.35rem .65rem" (click)="toggleMode()" [disabled]="busy()">
            {{ mode() === 'register' ? 'Sign in' : 'Create account' }}
          </button>
        </p>
      </section>
    </main>
  `,
})
export class SignInComponent {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly feedback = inject(FeedbackService);
  readonly mode = signal<AuthMode>('login');
  readonly fullName = signal('');
  readonly email = signal('');
  readonly password = signal('');
  readonly busy = signal(false);

  toggleMode() {
    this.mode.update(value => value === 'login' ? 'register' : 'login');
  }

  submit() {
    const email = this.email().trim();
    const password = this.password();
    const fullName = this.fullName().trim();
    if (!email || !password) {
      this.feedback.showDialog('Missing information', 'Enter your email and password.');
      return;
    }
    if (email.length > 320 || !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) {
      this.feedback.showDialog('Check your email', 'Enter a valid email address (up to 320 characters).');
      return;
    }
    if (this.mode() === 'register' && !fullName) {
      this.feedback.showDialog('Name required', 'Enter your full name to create an account.');
      return;
    }
    if (this.mode() === 'register' && fullName.length > 200) {
      this.feedback.showDialog('Name is too long', 'Your full name must be 200 characters or fewer.');
      return;
    }
    if (this.mode() === 'register' && password.length < 12) {
      this.feedback.showDialog('Password is too short', 'Choose a password with at least 12 characters.');
      return;
    }
    if (new TextEncoder().encode(password).length > 72) {
      this.feedback.showDialog('Password is too long', 'Your password must be no more than 72 UTF-8 bytes.');
      return;
    }

    this.busy.set(true);
    const request = this.mode() === 'register'
      ? this.auth.register(email, password, fullName)
      : this.auth.login(email, password);
    request.subscribe({
      next: () => void this.router.navigate(['/dashboard']),
      error: (error: unknown) => {
        this.feedback.showDialog(
          this.mode() === 'register' ? 'Unable to create account' : 'Unable to sign in',
          this.errorMessage(error),
        );
        this.busy.set(false);
      },
      complete: () => this.busy.set(false),
    });
  }

  private errorMessage(error: unknown): string {
    if (!(error instanceof HttpErrorResponse)) return 'The request could not be completed. Try again.';
    if (error.status === 401) return 'Email or password is incorrect.';
    if (error.status === 409) return 'An account with that email already exists.';
    if (error.status === 429) return 'Too many attempts. Please wait before trying again.';
    if (error.status === 0) return 'Unable to reach the backend. Check that it is running.';
    if (error.status >= 500) {
      return 'The server could not complete the request. Please try again in a moment.';
    }
    const detail = error.error?.detail;
    return typeof detail === 'string'
      ? detail
      : 'Check your information and try again.';
  }
}
