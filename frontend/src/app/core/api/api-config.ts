import { InjectionToken } from '@angular/core';
export type Modalidad = 'local' | 'publica';
export const API_BASE_URL = new InjectionToken<string>('API_BASE_URL');
export const MODALIDAD_API = new InjectionToken<Modalidad>('MODALIDAD_API', { providedIn: 'root', factory: () => 'local' });
export function validarConfiguracion(modo: Modalidad, url: string): string {
  if (modo === 'publica' && url === '/api/v1') return url;
  if (modo === 'local' && url === 'http://127.0.0.1:8080/api/v1') return url;
  throw new Error('Configuración de API no admitida; no se aplicará un fallback.');
}
