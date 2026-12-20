declare global {
  interface Window {
    __ROUND_FORGE_CONFIG__?: {
      apiBaseUrl?: string;
    };
  }
}

const apiBaseUrl = window.__ROUND_FORGE_CONFIG__?.apiBaseUrl?.replace(/\/+$/, '') ?? '';
const apiOrigin = new URL(apiBaseUrl || window.location.origin).origin;

export function apiUrl(path: string): string {
  return `${apiBaseUrl}${path.startsWith('/') ? path : `/${path}`}`;
}

export function isApiRequest(url: string): boolean {
  try {
    const requestUrl = new URL(url, window.location.origin);
    return requestUrl.origin === apiOrigin && requestUrl.pathname.startsWith('/api/');
  } catch {
    return false;
  }
}
