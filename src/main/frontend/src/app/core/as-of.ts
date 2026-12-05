import { HttpInterceptorFn } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';

/**
 * The as-of date this user's screen is shown at (yyyy-mm-dd; "" for none). While it is set the screen reads the
 * sheet as it stood at the end of that date, the date stands in for the sheet's today in every figure, and the
 * store refuses every change the screen asks for. It belongs to this screen alone: nothing about it is stored.
 */
@Injectable({ providedIn: 'root' })
export class AsOf {
  readonly date = signal('');
}

/** Sends the screen's as-of date with every request, so the store answers as of it and refuses changes. */
export const asOfInterceptor: HttpInterceptorFn = (req, next) => {
  const date = inject(AsOf).date();
  return next(date ? req.clone({ setHeaders: { 'X-As-Of': date } }) : req);
};
