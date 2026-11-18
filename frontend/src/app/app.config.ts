import { provideHttpClient } from '@angular/common/http';
import { API_BASE_URL } from './core/api/api-config';
import { ApplicationConfig, provideBrowserGlobalErrorListeners } from '@angular/core';
import { provideRouter } from '@angular/router';

import { routes } from './app.routes';

export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    provideHttpClient(), { provide: API_BASE_URL, useValue: 'http://127.0.0.1:8080/api/v1' }, provideRouter(routes)
  ]
};
