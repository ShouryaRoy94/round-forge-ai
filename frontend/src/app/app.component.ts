import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { AuthService } from './core/auth.service';
import { FeedbackOutletComponent } from './core/feedback-outlet.component';

@Component({
  selector: 'pg-root',
  standalone: true,
  imports: [FeedbackOutletComponent, RouterLink, RouterLinkActive, RouterOutlet],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="app-shell">
      <header class="topbar">
        <a class="brand" routerLink="/dashboard">Round Forge <span style="color:#a5b4fc">AI</span></a>
        @if (auth.signedIn()) {
          <span class="welcome-message">Hi {{ auth.displayName() || 'there' }}!</span>
        }
        <nav class="nav-links">
          <a routerLink="/dashboard" routerLinkActive="active">Dashboard</a>
          <a routerLink="/interviews/new" routerLinkActive="active">New interview</a>
          @if (auth.signedIn()) {
            <button class="button secondary" (click)="signOut()">Sign out</button>
          } @else {
            <a routerLink="/sign-in" routerLinkActive="active">Sign in</a>
          }
        </nav>
      </header>
      <main><router-outlet /></main>
      <footer class="app-footer">Created By: <span>Shourya Roy</span></footer>
      <pg-feedback-outlet />
    </div>
  `,
})
export class AppComponent {
  readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  signOut() {
    this.auth.logout();
    void this.router.navigate(['/sign-in']);
  }
}
