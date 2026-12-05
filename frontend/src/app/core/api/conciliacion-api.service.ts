import { HttpClient, HttpErrorResponse, HttpHeaders, HttpParams, HttpResponse } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { catchError, switchMap, throwError, type Observable } from 'rxjs';
import { API_BASE_URL, MODALIDAD_API } from './api-config';
import type {
  ApiErrorResponse,
  CrearConciliacionResponse,
  DetalleConciliacionResponse,
  OpcionesResultados,
  PaginaResultadosResponse,
  TipoResultado,
} from './conciliacion.models';

const MAX_JAVA_LONG = '9223372036854775807';
const TIPOS_RESULTADO: readonly TipoResultado[] = [
  'COINCIDENTE',
  'DISCREPANTE',
  'SOLO_A',
  'SOLO_B',
  'AMBIGUA_A',
  'AMBIGUA_B',
  'INVALIDO_A',
  'INVALIDO_B',
];

function validarId(id: number | string): string {
  if (typeof id === 'number') {
    if (!Number.isSafeInteger(id) || id <= 0) {
      throw new RangeError('El ID debe ser un entero positivo seguro.');
    }
    return String(id);
  }

  if (!/^[1-9][0-9]*$/.test(id)) {
    throw new RangeError('El ID debe ser una cadena decimal positiva canonica.');
  }

  if (
    id.length > MAX_JAVA_LONG.length ||
    (id.length === MAX_JAVA_LONG.length && id > MAX_JAVA_LONG)
  ) {
    throw new RangeError('El ID supera el rango positivo de Java long.');
  }

  return id;
}

function validarPagina(pagina: number): void {
  if (!Number.isSafeInteger(pagina) || pagina < 0 || pagina > 2147483647) {
    throw new RangeError('La pagina debe ser un entero entre 0 y 2147483647.');
  }
}

function validarTamanio(tamanio: number): void {
  if (!Number.isSafeInteger(tamanio) || tamanio < 1 || tamanio > 100) {
    throw new RangeError('El tamanio debe estar entre 1 y 100.');
  }
}

function esObjeto(valor: unknown): valor is Record<string, unknown> {
  return typeof valor === 'object' && valor !== null && !Array.isArray(valor);
}

/** Solo una Location relativa contractual, sin normalizar ni aceptar otras URL. */
export function idDesdeLocation(headers: HttpHeaders): string | null {
  const valores = headers.getAll('Location');
  if (valores === null || valores.length !== 1) return null;
  const location = valores[0];
  const coincidencia = /^\/api\/v1\/conciliaciones\/([1-9][0-9]*)$/.exec(location);
  if (coincidencia === null || coincidencia[0] !== location) return null;
  try {
    return validarId(coincidencia[1]);
  } catch {
    return null;
  }
}

/** El cuerpo JSON sigue siendo numérico; el ID de navegación siempre es texto. */
export function resolverIdCreacion(respuesta: HttpResponse<CrearConciliacionResponse>): string | null {
  if (respuesta.status !== 201) return null;
  const cuerpo: unknown = respuesta.body;
  const id = esObjeto(cuerpo) ? cuerpo['id'] : undefined;
  const location = idDesdeLocation(respuesta.headers);

  if (respuesta.headers.has('Location')) {
    // Una Location presente pero inválida o contradictoria no se ignora.
    if (location === null) return null;
    if (typeof id !== 'number' || !Number.isInteger(id) || id <= 0) return null;
    if (Number.isSafeInteger(id)) return String(id) === location ? location : null;
    // Solo se contrasta la representación redondeada del cuerpo; jamás se usa
    // para navegar. Location conserva el decimal exacto incluso en Long.MAX_VALUE.
    return Number(location) === id ? location : null;
  }

  // Compatibilidad histórica cuando no se dispone de Location: solo ID seguro.
  return typeof id === 'number' && Number.isSafeInteger(id) && id > 0 ? String(id) : null;
}

/** Interpreta el cuerpo contractual; no reemplaza el HttpErrorResponse. */
export function interpretarErrorApi(error: unknown): ApiErrorResponse | null {
  if (!(error instanceof HttpErrorResponse) || !esObjeto(error.error)) {
    return null;
  }

  const cuerpo = error.error;
  if (
    typeof cuerpo['codigo'] !== 'string' ||
    typeof cuerpo['mensaje'] !== 'string' ||
    typeof cuerpo['fecha'] !== 'string' ||
    typeof cuerpo['traceId'] !== 'string' ||
    !Array.isArray(cuerpo['detalles'])
  ) {
    return null;
  }

  return {
    codigo: cuerpo['codigo'],
    mensaje: cuerpo['mensaje'],
    fecha: cuerpo['fecha'],
    traceId: cuerpo['traceId'],
    detalles: cuerpo['detalles'],
  };
}

export class SinEnvioPublico extends Error {}

@Injectable({ providedIn: 'root' })
export class ConciliacionApiService {
  private readonly modalidad = inject(MODALIDAD_API);
  private readonly http = inject(HttpClient);
  private readonly baseUrl = inject(API_BASE_URL).replace(/\/+$/, '');

  crearConciliacion(
    archivoA: File,
    archivoB: File,
    intencion?: string,
  ): Observable<HttpResponse<CrearConciliacionResponse>> {
    const cuerpo = new FormData();
    cuerpo.append('archivoA', archivoA);
    cuerpo.append('archivoB', archivoB);

    if (this.modalidad === 'publica') {
      if (!intencion || this.baseUrl !== '/api/v1') return throwError(() => new SinEnvioPublico());
      // Capturar fallos únicamente antes de comenzar el POST, nunca después.
      return this.http.get<{ csrf: string }>(`${this.baseUrl}/demo/session`, { headers: { 'X-C01-Session': '1' } }).pipe(
        catchError(() => throwError(() => new SinEnvioPublico())),
        switchMap(sesion => {
          if (!sesion || typeof sesion.csrf !== 'string' || !/^[a-f0-9]{64}$/.test(sesion.csrf)) {
            return throwError(() => new SinEnvioPublico());
          }
          return this.http.post<CrearConciliacionResponse>(`${this.baseUrl}/conciliaciones`, cuerpo,
            { observe: 'response', headers: { 'X-C01-CSRF': sesion.csrf, 'X-C01-Intencion': intencion } });
        }),
      );
    }
    // No fijar Content-Type: el navegador asigna el boundary multipart.
    return this.http.post<CrearConciliacionResponse>(
      `${this.baseUrl}/conciliaciones`,
      cuerpo,
      { observe: 'response' },
    );
  }

  recuperarIntencion(intencion: string): Observable<{ id: string }> {
    if (this.modalidad !== 'publica' || this.baseUrl !== '/api/v1' || !/^[a-f0-9-]{36}$/.test(intencion)) {
      return throwError(() => new Error('Recuperación pública no disponible.'));
    }
    return this.http.get<{ id: string }>(`${this.baseUrl}/demo/intenciones/${intencion}`);
  }

  obtenerConciliacion(id: number | string): Observable<DetalleConciliacionResponse> {
    const idValido = validarId(id);
    return this.http.get<DetalleConciliacionResponse>(
      `${this.baseUrl}/conciliaciones/${idValido}`,
    );
  }

  obtenerResultados(
    id: number | string,
    opciones: OpcionesResultados = {},
  ): Observable<PaginaResultadosResponse> {
    const idValido = validarId(id);
    const pagina = opciones.pagina ?? 0;
    const tamanio = opciones.tamanio ?? 20;
    validarPagina(pagina);
    validarTamanio(tamanio);

    let params = new HttpParams()
      .set('pagina', String(pagina))
      .set('tamanio', String(tamanio));

    if (opciones.estado !== undefined) {
      if (!TIPOS_RESULTADO.includes(opciones.estado)) {
        throw new RangeError('El filtro estado no corresponde a TipoResultado.');
      }
      params = params.set('estado', opciones.estado);
    }

    return this.http.get<PaginaResultadosResponse>(
      `${this.baseUrl}/conciliaciones/${idValido}/resultados`,
      { params },
    );
  }
}
