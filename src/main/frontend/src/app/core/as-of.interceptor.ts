import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { throwError } from 'rxjs';
import { Session } from './session';

/** The error every change gets while the screen shows the sheet as of a date. */
export const AS_OF_REFUSAL = 'The sheet is shown as of a date; clear the as-of date to change it.';

/**
 * While the signed-in user's screen shows the sheet as of a date, every request to the API carries the date
 * (X-As-Of) and every change is refused with its usual error, before anything reaches the server.
 */
export const asOfInterceptor: HttpInterceptorFn = (req, next) => {
  const asOf = inject(Session).asOf();
  if (!asOf || !req.url.startsWith('/api/')) return next(req);
  if (req.method !== 'GET') {
    return throwError(
      () => new HttpErrorResponse({ status: 400, statusText: 'Bad Request', url: req.url, error: AS_OF_REFUSAL }),
    );
  }
  return next(req.clone({ setHeaders: { 'X-As-Of': asOf } }));
};
