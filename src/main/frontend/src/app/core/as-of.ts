import { HttpInterceptorFn } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';

/**
 * The as-of date of this screen (yyyy-mm-dd; null: the sheet as it is now). While it is set, every read of the sheet
 * shows it as it stood at the end of that date, and the store refuses every change. It belongs to this screen only.
 */
@Injectable({ providedIn: 'root' })
export class AsOf {
  readonly date = signal<string | null>(null);
}

/** Sends the screen's as-of date with every request to the store. */
export const asOfInterceptor: HttpInterceptorFn = (req, next) => {
  const date = inject(AsOf).date();
  // a read that asks for a date of its own (e.g. a pool's cuts at the end of a period) keeps it
  if (req.headers.has('X-As-Of')) return next(req);
  return next(date ? req.clone({ setHeaders: { 'X-As-Of': date } }) : req);
};
