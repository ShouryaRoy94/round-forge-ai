import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { provideZonelessChangeDetection } from '@angular/core';
import { bootstrapApplication } from '@angular/platform-browser';
import { provideRouter } from '@angular/router';
import { AppComponent } from './app/app.component';
import { routes } from './app/app.routes';
import { apiErrorInterceptor, correlationInterceptor, jwtInterceptor } from './app/core/http-interceptors';

bootstrapApplication(AppComponent, {
  providers: [
    provideZonelessChangeDetection(),
    provideRouter(routes),
    provideHttpClient(withInterceptors([
      correlationInterceptor,
      jwtInterceptor,
      apiErrorInterceptor,
    ])),
  ],
}).catch((error: unknown) => console.error('Round Forge AI failed to bootstrap', error));
