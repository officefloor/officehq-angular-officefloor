import { HttpInterceptorFn } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';

/**
 * The preview date of this screen (yyyy-mm-dd; null: none). While it is set, every figure the screen shows is shown
 * as if the sheet's today were that date, over the sheet's current records; every change still uses the sheet's real
 * today. It belongs to this screen only.
 */
@Injectable({ providedIn: 'root' })
export class Preview {
  readonly date = signal<string | null>(null);
}

/** Sends the screen's preview date with every request to the store (the store applies it to reads only). */
export const previewInterceptor: HttpInterceptorFn = (req, next) => {
  const date = inject(Preview).date();
  return next(date ? req.clone({ setHeaders: { 'X-Preview': date } }) : req);
};
