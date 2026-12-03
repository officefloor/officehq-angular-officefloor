import { HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { Session } from './session';

/** The header the server reads the signed-in user from (URI-encoded), for its audit records. */
export const USER_HEADER = 'X-User';

/** Sends the signed-in user's name with every request to the server. */
/** The header carrying the date the screen shows the sheet as of, while one is set. */
export const AS_OF_HEADER = 'X-As-Of';

/** Sends the signed-in user's name, and the screen's as-of date while one is set, with every request. */
export const userHeaderInterceptor: HttpInterceptorFn = (req, next) => {
  const session = inject(Session);
  const user = session.user();
  const asOf = session.asOf();
  const headers: Record<string, string> = {};
  if (user) headers[USER_HEADER] = encodeURIComponent(user);
  if (asOf) headers[AS_OF_HEADER] = asOf;
  return next(Object.keys(headers).length ? req.clone({ setHeaders: headers }) : req);
};
