import { HttpClient, HttpInterceptorFn, HttpResponse } from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError, map, of, switchMap } from 'rxjs';
import { Session, type Sheet } from './session';

function isSheet(v: unknown): v is Sheet {
  if (typeof v !== 'object' || v === null) return false;
  const o = v as Record<string, unknown>;
  return typeof o['id'] === 'string' && typeof o['today'] === 'string' && Array.isArray(o['people']);
}

/**
 * While the signed-in user's screen previews a date, every read of the API carries it (X-Preview), so the figures
 * come back as if the sheet's today were that date. A change goes through as usual (on the sheet's real today); the
 * sheet it returns is then read again with the preview date, so the screen keeps showing the preview's figures.
 */
export const previewInterceptor: HttpInterceptorFn = (req, next) => {
  const preview = inject(Session).preview();
  if (!preview || !req.url.startsWith('/api/')) return next(req);
  if (req.method === 'GET') return next(req.clone({ setHeaders: { 'X-Preview': preview } }));
  const http = inject(HttpClient);
  return next(req).pipe(
    switchMap((event) => {
      if (!(event instanceof HttpResponse)) return of(event);
      const body: unknown = event.body;
      const nested = typeof body === 'object' && body !== null ? (body as Record<string, unknown>)['sheet'] : undefined;
      const sheet = isSheet(body) ? body : isSheet(nested) ? nested : null;
      if (!sheet) return of(event);
      return http
        .get<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}`, {
          headers: { 'X-User': req.headers.get('X-User') ?? '' },
        })
        .pipe(
          map((shown) => event.clone({ body: sheet === body ? shown : { ...(body as object), sheet: shown } })),
          catchError(() => of(event)),
        );
    }),
  );
};
