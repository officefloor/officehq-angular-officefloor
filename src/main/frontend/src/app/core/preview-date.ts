import { HttpInterceptorFn } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';

/** The header that tells the server this screen's preview date (yyyy-MM-dd). */
export const PREVIEW_HEADER = 'X-Preview-Date';

// The preview date of the signed-in user's screen ('' when off). While set, every figure the server
// works out for this screen is shown as if the sheet's today were that date, over the sheet's current
// records; every change still uses the sheet's real today. It belongs to this screen only.
@Injectable({ providedIn: 'root' })
export class PreviewDate {
  readonly date = signal('');
}

// Send the screen's preview date, when one is set, with every request to the server.
export const previewHeaderInterceptor: HttpInterceptorFn = (req, next) => {
  const date = inject(PreviewDate).date();
  return next(date ? req.clone({ setHeaders: { [PREVIEW_HEADER]: date } }) : req);
};
