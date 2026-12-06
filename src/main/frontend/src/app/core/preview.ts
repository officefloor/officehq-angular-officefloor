import { HttpInterceptorFn } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';

/**
 * The preview date this user's screen is shown at (yyyy-mm-dd; "" for none). While it is set the screen shows the
 * sheet's current records as if the sheet's today were that date — in every figure (overdue, late charges, holds,
 * deferrals, retirements, the grade and rate in force) — while every change still uses the sheet's real today and
 * nothing a change of today does happens. It belongs to this screen alone: nothing about it is stored.
 */
@Injectable({ providedIn: 'root' })
export class Preview {
  readonly date = signal('');
}

/** Sends the screen's preview date with every read, so the store answers as if its today were that date. */
export const previewInterceptor: HttpInterceptorFn = (req, next) => {
  const date = inject(Preview).date();
  return next(date && req.method === 'GET' ? req.clone({ setHeaders: { 'X-Preview': date } }) : req);
};
