import { provideHttpClient } from '@angular/common/http';
import { API_BASE_URL, MODALIDAD_API, validarConfiguracion } from './core/api/api-config';
import { entorno } from './core/api/entorno';
import { ApplicationConfig, provideBrowserGlobalErrorListeners } from '@angular/core';
import { provideRouter } from '@angular/router';

import { routes } from './app.routes';

export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    provideHttpClient(), { provide: API_BASE_URL, useValue: validarConfiguracion(entorno.modalidad, entorno.api) }, { provide: MODALIDAD_API, useValue: entorno.modalidad }, provideRouter(routes)
  ]
};
