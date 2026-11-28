import { HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { Session } from './session';

/**
 * While this user's as-of date is set, every API request carries it: a read is answered from the sheet
 * as it stood at the end of that date, and a change is refused by the server with its reason.
 */
export const asOfInterceptor: HttpInterceptorFn = (req, next) => {
  const asOf = inject(Session).asOf();
  if (asOf === null || !req.url.startsWith('/api/')) return next(req);
  return next(req.clone({ params: req.params.set('asof', asOf) }));
};
