import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { throwError } from 'rxjs';
import { AS_OF_REFUSAL, Session } from './session';

/** Loading a sheet by id (PUT /api/sheets/<id>): not a change, so allowed while an as-of date is set. */
const SHEET_LOAD = /^\/api\/sheets\/[^/]+$/;
/** Saving the user's locale (PUT /api/sheets/<id>/locales/<user>): not a change to the sheet, so allowed too. */
const LOCALE_SAVE = /^\/api\/sheets\/[^/]+\/locales\/[^/]+$/;

/**
 * While the screen shows the sheet as of a date, every read of the sheet asks for it as of that date,
 * and every change is refused here, before it reaches the store, as the store would refuse it (so each
 * form and action shows its own error and nothing is written).
 */
export const asOfInterceptor: HttpInterceptorFn = (req, next) => {
  const asOf = inject(Session).asOf();
  if (asOf === null || !req.url.startsWith('/api/sheets/')) return next(req);
  if (req.method === 'GET') return next(req.clone({ setParams: { asOf } }));
  if (req.method === 'PUT' && (SHEET_LOAD.test(req.url) || LOCALE_SAVE.test(req.url))) return next(req);
  return throwError(() => new HttpErrorResponse({ status: 409, statusText: 'Conflict', url: req.url, error: { error: AS_OF_REFUSAL } }));
};
