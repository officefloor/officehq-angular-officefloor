import { ApplicationConfig, provideBrowserGlobalErrorListeners } from '@angular/core';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { provideRouter } from '@angular/router';
import { routes } from './app.routes';
import { userHeaderInterceptor } from './core/user-header';
import { previewHeaderInterceptor } from './core/preview-date';

// The app's wiring: the router and the HTTP client (which tells the server who is signed in and the screen's preview date).
export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    provideRouter(routes),
    provideHttpClient(withInterceptors([userHeaderInterceptor, previewHeaderInterceptor])),
  ],
};
