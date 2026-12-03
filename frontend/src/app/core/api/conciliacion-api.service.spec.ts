import { HttpErrorResponse, HttpHeaders, HttpResponse, provideHttpClient } from '@angular/common/http';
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
import { ConciliacionApiService, idDesdeLocation, interpretarErrorApi, resolverIdCreacion } from './conciliacion-api.service';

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
      expect(resultado.body?.id).toBe(1);
      expect(resultado.status).toBe(201);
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
  it('REV-E09-API-01 conserva Location y cuerpo sin cambiar el POST multipart', () => {
    const location = '/api/v1/conciliaciones/9223372036854775807';
    const respuesta: CrearConciliacionResponse = {
      id: Number('9223372036854775807'), versionReglas: 'C01-RN-1.0',
      filasA: 1, filasB: 1, totalResultados: 1, conteos: conteosVacios,
    };
    let recibido: string | null = null;
    servicio.crearConciliacion(new File(['A'], 'a.csv'), new File(['B'], 'b.csv'))
      .subscribe((r) => {
        expect(r.body).toEqual(respuesta);
        expect(r.headers.get('Location')).toBe(location);
        recibido = resolverIdCreacion(r);
      });
    httpMock.expectOne(`${baseUrl}/conciliaciones`).flush(respuesta, {
      status: 201, statusText: 'Created', headers: { Location: location },
    });
    expect(recibido).toBe('9223372036854775807');
  });

  it('REV-E09-API-02 valida Location relativa unica y decimal canonico dentro de Long', () => {
    const prefijo = '/api/v1/conciliaciones/';
    for (const id of ['1', '9007199254740993', '9223372036854775807']) {
      expect(idDesdeLocation(new HttpHeaders({ Location: prefijo + id }))).toBe(id);
    }
    for (const location of [
      '', 'https://externo.invalid' + prefijo + '1', '//externo.invalid' + prefijo + '1',
      '/conciliaciones/1', prefijo + '01', prefijo + '0', prefijo + '-1',
      prefijo + '+1', prefijo + '1.5', prefijo + '1e3', prefijo + '9223372036854775808',
      prefijo + '1?x=2', prefijo + '1#x', prefijo + '%31', prefijo + '1/',
      prefijo + '1\n', prefijo + '1 ', prefijo + '1, ' + prefijo + '2',
      '/api/v1/conciliaciones/../conciliaciones/1',
    ]) {
      expect(idDesdeLocation(new HttpHeaders({ Location: location }))).toBeNull();
    }
    expect(idDesdeLocation(new HttpHeaders())).toBeNull();
    expect(idDesdeLocation(new HttpHeaders({ Location: [prefijo + '1', prefijo + '1'] }))).toBeNull();
  });

  it('REV-E09-API-03 bloquea contradicciones cuerpo Location y conserva fallback seguro sin cabecera', () => {
    const resolver = (id: number, location?: string, status = 201) => resolverIdCreacion(
      new HttpResponse<CrearConciliacionResponse>({
        status, body: { id, versionReglas: 'C01-RN-1.0', filasA: 1, filasB: 1,
          totalResultados: 1, conteos: conteosVacios },
        headers: location === undefined ? new HttpHeaders() : new HttpHeaders({ Location: location }),
      }),
    );
    const prefijo = '/api/v1/conciliaciones/';
    expect(resolver(41)).toBe('41');
    expect(resolver(41, prefijo + '41')).toBe('41');
    expect(resolver(41, prefijo + '42')).toBeNull();
    expect(resolver(41, 'https://externo.invalid/41')).toBeNull();
    expect(resolver(Number('9007199254740993'), prefijo + '9007199254740993')).toBe('9007199254740993');
    expect(resolver(Number('9007199254740993'), prefijo + '9007199254740994')).toBeNull();
    expect(resolver(Number('9007199254740993'))).toBeNull();
    expect(resolver(41, prefijo + '41', 200)).toBeNull();
  });

  it('REV-E09-API-04 admite pagina Integer.MAX_VALUE con metadatos positivos fuera de rango', () => {
    const respuesta: PaginaResultadosResponse = {
      items: [], pagina: 2147483647, tamanio: 100, totalElementos: 4, totalPaginas: 1,
    };
    let recibido: PaginaResultadosResponse | undefined;
    servicio.obtenerResultados('41', { estado: 'INVALIDO_A', pagina: 2147483647, tamanio: 100 })
      .subscribe((r) => { recibido = r; });
    const solicitud = httpMock.expectOne((r) => r.url === `${baseUrl}/conciliaciones/41/resultados`);
    expect(solicitud.request.params.get('pagina')).toBe('2147483647');
    expect(solicitud.request.params.get('tamanio')).toBe('100');
    expect(solicitud.request.params.get('estado')).toBe('INVALIDO_A');
    solicitud.flush(respuesta);
    expect(recibido).toEqual(respuesta);
  });
});
