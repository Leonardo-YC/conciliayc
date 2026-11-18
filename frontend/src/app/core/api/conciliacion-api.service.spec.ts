import { HttpErrorResponse, provideHttpClient } from '@angular/common/http';
import {
  HttpTestingController,
  provideHttpClientTesting,
} from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { API_BASE_URL } from './api-config';
import type {
  CrearConciliacionResponse,
  DetalleConciliacionResponse,
  PaginaResultadosResponse,
} from './conciliacion.models';
import { ConciliacionApiService, interpretarErrorApi } from './conciliacion-api.service';

describe('ConciliacionApiService', () => {
  const baseUrl = 'http://api.test.invalid/api/v1';
  let servicio: ConciliacionApiService;
  let httpMock: HttpTestingController;

  const conteosVacios = {
    COINCIDENTE: 0,
    DISCREPANTE: 0,
    SOLO_A: 0,
    SOLO_B: 0,
    AMBIGUA_A: 0,
    AMBIGUA_B: 0,
    INVALIDO_A: 0,
    INVALIDO_B: 0,
  };

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: API_BASE_URL, useValue: baseUrl },
      ],
    });
    servicio = TestBed.inject(ConciliacionApiService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => httpMock.verify());

  it('envia dos archivos por POST multipart sin Content-Type manual', () => {
    const archivoA = new File(['A'], 'a.csv', { type: 'text/csv' });
    const archivoB = new File(['B'], 'b.csv', { type: 'text/csv' });
    const respuesta: CrearConciliacionResponse = {
      id: 1,
      versionReglas: 'C01-RN-1.0',
      filasA: 1,
      filasB: 1,
      totalResultados: 1,
      conteos: { ...conteosVacios, COINCIDENTE: 1 },
    };
    let respuestaRecibida = false;

    servicio.crearConciliacion(archivoA, archivoB).subscribe((resultado) => {
      expect(resultado.id).toBe(1);
      respuestaRecibida = true;
    });

    const solicitud = httpMock.expectOne(`${baseUrl}/conciliaciones`);
    expect(solicitud.request.method).toBe('POST');
    expect(solicitud.request.body).toBeInstanceOf(FormData);
    expect(solicitud.request.body.get('archivoA')).toBe(archivoA);
    expect(solicitud.request.body.get('archivoB')).toBe(archivoB);
    expect(solicitud.request.headers.has('Content-Type')).toBe(false);
    solicitud.flush(respuesta, { status: 201, statusText: 'Created' });
    expect(respuestaRecibida).toBe(true);
  });

  it('consulta detalle con ID seguro', () => {
    const respuesta: DetalleConciliacionResponse = {
      id: 12,
      versionReglas: 'C01-RN-1.0',
      filasA: 0,
      filasB: 0,
      totalResultados: 0,
      conteos: conteosVacios,
      creadaEn: '2026-11-16T00:00:00Z',
      nombreA: 'a.csv',
      nombreB: 'b.csv',
      hashA: 'hash-a',
      hashB: 'hash-b',
    };
    let respuestaRecibida = false;
    servicio.obtenerConciliacion(12).subscribe((detalle) => {
      expect(detalle.id).toBe(12);
      respuestaRecibida = true;
    });
    const solicitud = httpMock.expectOne(`${baseUrl}/conciliaciones/12`);
    expect(solicitud.request.method).toBe('GET');
    solicitud.flush(respuesta);
    expect(respuestaRecibida).toBe(true);
  });

  it('acepta ID long maximo como cadena sin convertirlo a number', () => {
    const id = '9223372036854775807';
    servicio.obtenerConciliacion(id).subscribe();
    const solicitud = httpMock.expectOne(`${baseUrl}/conciliaciones/${id}`);
    expect(solicitud.request.method).toBe('GET');
    solicitud.flush({});
  });

  it('usa pagina=0 y tamanio=20 cuando no se indican opciones', () => {
    servicio.obtenerResultados(1).subscribe();
    const solicitud = httpMock.expectOne(
      (req) => req.url === `${baseUrl}/conciliaciones/1/resultados`,
    );
    expect(solicitud.request.method).toBe('GET');
    expect(solicitud.request.params.get('pagina')).toBe('0');
    expect(solicitud.request.params.get('tamanio')).toBe('20');
    expect(solicitud.request.params.has('estado')).toBe(false);
    const respuesta: PaginaResultadosResponse = {
      items: [], pagina: 0, tamanio: 20, totalElementos: 0, totalPaginas: 0,
    };
    solicitud.flush(respuesta);
  });

  it('envia estado, pagina y tamanio explicitos', () => {
    servicio.obtenerResultados('12', {
      estado: 'DISCREPANTE', pagina: 2, tamanio: 10,
    }).subscribe();
    const solicitud = httpMock.expectOne(
      (req) => req.url === `${baseUrl}/conciliaciones/12/resultados`,
    );
    expect(solicitud.request.params.get('estado')).toBe('DISCREPANTE');
    expect(solicitud.request.params.get('pagina')).toBe('2');
    expect(solicitud.request.params.get('tamanio')).toBe('10');
    solicitud.flush({
      items: [], pagina: 2, tamanio: 10, totalElementos: 0, totalPaginas: 0,
    } as PaginaResultadosResponse);
  });

  it('rechaza ID no canonico, decimal, negativo o fuera de rango', () => {
    for (const id of [0, -1, 1.5, Number.MAX_SAFE_INTEGER + 1, '01', '0',
      '+1', ' 1', '1 ', '1/2', '9223372036854775808']) {
      expect(() => servicio.obtenerConciliacion(id)).toThrow(RangeError);
    }
  });

  it('rechaza paginacion y filtros invalidos', () => {
    expect(() => servicio.obtenerResultados(1, { pagina: -1 })).toThrow(RangeError);
    expect(() => servicio.obtenerResultados(1, { pagina: 1.5 })).toThrow(RangeError);
    expect(() => servicio.obtenerResultados(1, { tamanio: 0 })).toThrow(RangeError);
    expect(() => servicio.obtenerResultados(1, { tamanio: 101 })).toThrow(RangeError);
    expect(() => servicio.obtenerResultados(1, { estado: 'INVALIDO' as never }))
      .toThrow(RangeError);
  });

  it('rechaza pagina superior al maximo de Java Integer', () => {
    expect(() => servicio.obtenerResultados(1, { pagina: 2147483648 }))
      .toThrow(RangeError);
  });

  it('propaga error HTTP 422 con cuerpo contractual intacto', () => {
    const cuerpo = {
      codigo: 'CSV_CABECERA_INVALIDA',
      mensaje: 'Cabecera invalida',
      fecha: '2026-11-16T00:00:00Z',
      traceId: 'test-001',
      detalles: [],
    };
    let recibioError = false;
    const a = new File(['A'], 'a.csv');
    const b = new File(['B'], 'b.csv');
    servicio.crearConciliacion(a, b).subscribe({
      error: (error: unknown) => {
        expect(error).toBeInstanceOf(HttpErrorResponse);
        const httpError = error as HttpErrorResponse;
        expect(httpError.status).toBe(422);
        expect(httpError.error).toEqual(cuerpo);
        expect(interpretarErrorApi(httpError)).toEqual(cuerpo);
        recibioError = true;
      },
    });
    httpMock.expectOne(`${baseUrl}/conciliaciones`).flush(cuerpo, {
      status: 422, statusText: 'Unprocessable Entity',
    });
    expect(recibioError).toBe(true);
  });

  it('conserva HTTP 503 aun sin cuerpo contractual', () => {
    let recibioError = false;
    servicio.obtenerConciliacion(1).subscribe({
      error: (error: unknown) => {
        const httpError = error as HttpErrorResponse;
        expect(httpError.status).toBe(503);
        expect(interpretarErrorApi(httpError)).toBeNull();
        recibioError = true;
      },
    });
    httpMock.expectOne(`${baseUrl}/conciliaciones/1`).flush(null, {
      status: 503, statusText: 'Service Unavailable',
    });
    expect(recibioError).toBe(true);
  });

  it('distingue fallo de red con estado HTTP 0', () => {
    let recibioError = false;
    servicio.obtenerConciliacion(1).subscribe({
      error: (error: unknown) => {
        const httpError = error as HttpErrorResponse;
        expect(httpError.status).toBe(0);
        expect(interpretarErrorApi(httpError)).toBeNull();
        recibioError = true;
      },
    });
    httpMock.expectOne(`${baseUrl}/conciliaciones/1`).error(new ProgressEvent('error'));
    expect(recibioError).toBe(true);
  });

  it('rechaza interpretarErrorApi para JSON incompleto', () => {
    const incompleto = new HttpErrorResponse({
      status: 400,
      error: { codigo: 'ERROR', mensaje: 'Incompleto', detalles: null },
    });
    expect(interpretarErrorApi(incompleto)).toBeNull();
  });
});
