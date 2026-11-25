import { HttpErrorResponse, HttpInterceptorFn, HttpParams } from '@angular/common/http';
import { inject } from '@angular/core';
import { throwError } from 'rxjs';
import { Session } from './session';

/** The message every change is refused with while the screen shows the sheet as of a date. */
export const AS_OF_REFUSAL = 'The sheet is shown as of a date: clear the as-of date to make changes.';

/** Opening a sheet (PUT /api/sheets/{id}), signing in and choosing a locale are not changes to a sheet. */
function isRead(method: string, url: string): boolean {
  if (method === 'GET') return true;
  if (method === 'POST' && /^\/api\/signin\/?$/.test(url)) return true;
  if (method === 'PUT' && /^\/api\/locale\/?$/.test(url)) return true;
  return method === 'PUT' && /^\/api\/sheets\/[^/]+$/.test(url);
}

/**
 * While this user's screen shows the sheet as of a date, every read of a sheet asks for it as it
 * stood then (`asOf`), and every change is refused before it reaches the store, with the error the
 * action shows for any refusal.
 */
export const asOfInterceptor: HttpInterceptorFn = (req, next) => {
  const asOf = inject(Session).asOf();
  if (!asOf || !req.url.startsWith('/api/')) return next(req);
  const path = req.url.split('?')[0];
  if (!isRead(req.method, path)) {
    return throwError(() => new HttpErrorResponse({
      error: { error: AS_OF_REFUSAL },
      status: 409,
      statusText: 'Conflict',
      url: req.url,
    }));
  }
  if (!path.startsWith('/api/sheets/')) return next(req);
  const params: HttpParams = req.params.set('asOf', asOf);
  return next(req.clone({ params }));
};
