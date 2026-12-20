import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError, throwError } from 'rxjs';
import { isApiRequest } from './api-config';
import { FeedbackService } from './feedback.service';

export const jwtInterceptor: HttpInterceptorFn = (request, next) => {
  const token = sessionStorage.getItem('roundforge.accessToken');
  if (!token || !isApiRequest(request.url)) {
    return next(request);
  }
  return next(request.clone({
    setHeaders: { Authorization: `Bearer ${token}` },
  }));
};

export const correlationInterceptor: HttpInterceptorFn = (request, next) => {
  if (!isApiRequest(request.url)) {
    return next(request);
  }
  const correlationId = globalThis.crypto?.randomUUID?.() ?? `${Date.now()}-${Math.random()}`;
  return next(request.clone({
    setHeaders: { 'X-Correlation-ID': correlationId },
  }));
};

export const apiErrorInterceptor: HttpInterceptorFn = (request, next) => {
  if (!isApiRequest(request.url)) {
    return next(request);
  }

  const requestPath = new URL(request.url, window.location.origin).pathname;
  const isAuthRequest = requestPath.startsWith('/api/auth/login')
    || requestPath.startsWith('/api/auth/register');
  if (isAuthRequest) {
    return next(request);
  }

  const feedback = inject(FeedbackService);
  return next(request).pipe(catchError((error: unknown) => {
    feedback.showToast(apiErrorMessage(error));
    return throwError(() => error);
  }));
};

function apiErrorMessage(error: unknown): string {
  if (!(error instanceof HttpErrorResponse)) {
    return 'The request failed. Please try again.';
  }
  if (error.status === 0) {
    return 'Unable to reach the server. Check your connection and try again.';
  }
  if (error.status === 401) {
    return 'Your session may have expired. Please sign in again.';
  }
  if (error.status === 403) {
    return 'You are not allowed to perform this action.';
  }
  if (error.status === 404) {
    return 'The requested information could not be found.';
  }
  if (error.status === 429) {
    return 'Too many requests. Please wait a moment and try again.';
  }
  if (error.status >= 500) {
    return 'The server could not complete the request. Please try again.';
  }
  const detail = error.error?.detail;
  return typeof detail === 'string' && detail.length <= 240
    ? detail
    : 'The request could not be completed. Check your information and try again.';
}
