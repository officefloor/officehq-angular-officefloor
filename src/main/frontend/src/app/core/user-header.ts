import { HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { Session } from './session';

/** The header the server reads the signed-in user from (URI-encoded), for its audit records. */
export const USER_HEADER = 'X-User';

/** Sends the signed-in user's name with every request to the server. */
export const userHeaderInterceptor: HttpInterceptorFn = (req, next) => {
  const user = inject(Session).user();
  return next(user ? req.clone({ setHeaders: { [USER_HEADER]: encodeURIComponent(user) } }) : req);
};
