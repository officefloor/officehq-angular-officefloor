import { HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { Session } from './session';

/** The header that tells the server who is signed in (URI-encoded), so changes are audited by them. */
export const USER_HEADER = 'X-User';

// Send the signed-in user with every request to the server.
export const userHeaderInterceptor: HttpInterceptorFn = (req, next) => {
  const user = inject(Session).user();
  return next(user ? req.clone({ setHeaders: { [USER_HEADER]: encodeURIComponent(user) } }) : req);
};
