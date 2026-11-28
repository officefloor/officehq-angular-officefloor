import { HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { Session } from './session';

/**
 * While this user's as-of date is set, every API request carries it: a read is answered from the sheet
 * as it stood at the end of that date, and a change is refused by the server with its reason.
 */
export const asOfInterceptor: HttpInterceptorFn = (req, next) => {
  const session = inject(Session);
  const asOf = session.asOf();
  if (!req.url.startsWith('/api/')) return next(req);
  if (asOf !== null) return next(req.clone({ params: req.params.set('asof', asOf) }));
  // While this user's preview date is set, every read is answered as if the sheet's today were that date;
  // a change never carries it, so it uses the sheet's real today.
  const preview = session.preview();
  if (preview !== null && req.method === 'GET') return next(req.clone({ params: req.params.set('preview', preview) }));
  return next(req);
};
