import { HttpClient, HttpErrorResponse, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import type { Observable } from 'rxjs';
import { API_BASE_URL } from './api-config';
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

@Injectable({ providedIn: 'root' })
export class ConciliacionApiService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = inject(API_BASE_URL).replace(/\/+$/, '');

  crearConciliacion(
    archivoA: File,
    archivoB: File,
  ): Observable<CrearConciliacionResponse> {
    const cuerpo = new FormData();
    cuerpo.append('archivoA', archivoA);
    cuerpo.append('archivoB', archivoB);

    // No fijar Content-Type: el navegador asigna el boundary multipart.
    return this.http.post<CrearConciliacionResponse>(
      `${this.baseUrl}/conciliaciones`,
      cuerpo,
    );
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
