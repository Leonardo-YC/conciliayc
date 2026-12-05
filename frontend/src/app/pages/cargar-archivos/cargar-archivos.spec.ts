import { HttpBackend, HttpErrorResponse, HttpHeaders, provideHttpClient } from '@angular/common/http';
import {
  HttpTestingController,
  provideHttpClientTesting,
} from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { vi } from 'vitest';
import { throwError } from 'rxjs';

import { API_BASE_URL } from '../../core/api/api-config';
import type { CrearConciliacionResponse } from '../../core/api/conciliacion.models';
import { CLAVE_CREACION } from '../../core/conciliacion/flujo-creacion.service';
import { CargarArchivos } from './cargar-archivos';

describe('CargarArchivos P1 - E09.5', () => {
  const baseUrl = 'http://api.test.invalid/api/v1';
  const urlCreacion = `${baseUrl}/conciliaciones`;
  const archivoA = new File(['referencia_envio,fecha_registro,unidades,estado\n'], 'a.csv');
  const archivoB = new File(['referencia_envio,fecha_registro,unidades,estado\n'], 'b.csv');
  const conteos = {
    COINCIDENTE: 0, DISCREPANTE: 0, SOLO_A: 0, SOLO_B: 0,
    AMBIGUA_A: 0, AMBIGUA_B: 0, INVALIDO_A: 0, INVALIDO_B: 0,
  };

  let fixture: ComponentFixture<CargarArchivos>;
  let componente: CargarArchivos;
  let httpMock: HttpTestingController;
  let router: Router;

  function crearComponente(): void {
    fixture = TestBed.createComponent(CargarArchivos);
    componente = fixture.componentInstance;
    fixture.detectChanges();
  }

  function seleccionar(id: 'archivo-a' | 'archivo-b', archivo: File | null): void {
    const input = fixture.nativeElement.querySelector(`#${id}`) as HTMLInputElement;
    Object.defineProperty(input, 'files', {
      configurable: true,
      value: { length: archivo === null ? 0 : 1, item: () => archivo },
    });
    input.dispatchEvent(new Event('change', { bubbles: true }));
    fixture.detectChanges();
  }

  function seleccionarAmbos(a: File = archivoA, b: File = archivoB): void {
    seleccionar('archivo-a', a);
    seleccionar('archivo-b', b);
  }

  function enviar(): void {
    const form = fixture.nativeElement.querySelector('form') as HTMLFormElement;
    form.dispatchEvent(new Event('submit', { bubbles: true, cancelable: true }));
    fixture.detectChanges();
  }

  function crearRespuesta(id: number): CrearConciliacionResponse {
    return {
      id,
      versionReglas: 'C01-RN-1.0',
      filasA: 1,
      filasB: 1,
      totalResultados: 0,
      conteos,
    };
  }

  beforeEach(async () => {
    sessionStorage.removeItem(CLAVE_CREACION);
    await TestBed.configureTestingModule({
      imports: [CargarArchivos],
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: API_BASE_URL, useValue: baseUrl },
      ],
    }).compileComponents();

    httpMock = TestBed.inject(HttpTestingController);
    router = TestBed.inject(Router);
    crearComponente();
  });

  afterEach(() => {
    httpMock.verify();
    vi.restoreAllMocks();
    fixture.destroy();
    sessionStorage.removeItem(CLAVE_CREACION);
  });

  it('P1-T01 muestra etiquetas y requisitos de archivos', () => {
    const raiz = fixture.nativeElement as HTMLElement;
    expect(raiz.querySelector('h1')?.textContent).toContain('Nueva conciliación');
    expect(raiz.querySelector('label[for="archivo-a"]')).not.toBeNull();
    expect(raiz.querySelector('label[for="archivo-b"]')).not.toBeNull();
    expect(raiz.textContent).toContain('referencia_envio,fecha_registro,unidades,estado');
  });

  it('P1-T02 mantiene deshabilitado el envio sin archivos', () => {
    expect(componente.estadoPantalla()).toBe('inicial');
    expect(componente.puedeEnviar()).toBe(false);
    enviar();
    httpMock.expectNone(urlCreacion);
  });

  it('P1-T03 con solo archivo A no permite enviar', () => {
    seleccionar('archivo-a', archivoA);
    expect(componente.estadoPantalla()).toBe('parcial');
    expect(componente.puedeEnviar()).toBe(false);
    enviar();
    httpMock.expectNone(urlCreacion);
  });

  it('P1-T04 habilita el formulario con dos CSV validos', () => {
    seleccionarAmbos();
    expect(componente.estadoPantalla()).toBe('lista');
    expect(componente.puedeEnviar()).toBe(true);
  });

  it('P1-T05 acepta extension CSV en mayusculas y MIME vacio', () => {
    seleccionarAmbos(new File(['A'], 'A.CSV'), new File(['B'], 'B.CsV'));
    expect(componente.puedeEnviar()).toBe(true);
  });

  it('P1-T06 rechaza extensiones incorrectas y dobles', () => {
    seleccionarAmbos(new File(['A'], 'A.csv.exe'), archivoB);
    expect(componente.estadoPantalla()).toBe('invalida');
    expect(componente.errorArchivoA()).toContain('.csv');
    enviar();
    httpMock.expectNone(urlCreacion);
  });

  it('P1-T07 admite exactamente 1048576 bytes', () => {
    seleccionarAmbos(new File(['a'.repeat(1_048_576)], 'a.csv'), archivoB);
    expect(componente.puedeEnviar()).toBe(true);
  });

  it('P1-T08 rechaza mas de 1048576 bytes', () => {
    seleccionarAmbos(new File(['a'.repeat(1_048_577)], 'a.csv'), archivoB);
    expect(componente.errorArchivoA()).toContain('1 MiB');
    expect(componente.puedeEnviar()).toBe(false);
  });

  it('P1-T09 corrige archivo invalido sin borrar la otra seleccion', () => {
    seleccionarAmbos(new File(['A'], 'a.txt'), archivoB);
    expect(componente.puedeEnviar()).toBe(false);
    seleccionar('archivo-a', archivoA);
    expect(componente.archivoB()).toBe(archivoB);
    expect(componente.errorArchivoA()).toBeNull();
    expect(componente.puedeEnviar()).toBe(true);
  });

  it('P1-T10 conserva seleccion al cancelar y limpia errores al reemplazar', () => {
    seleccionarAmbos();
    enviar();
    httpMock.expectOne(urlCreacion).flush(null, {
      status: 422,
      statusText: 'Unprocessable Entity',
    });
    fixture.detectChanges();
    expect(componente.errorEnvio()).not.toBeNull();

    const input = fixture.nativeElement.querySelector('#archivo-a') as HTMLInputElement;
    input.dispatchEvent(new Event('cancel'));
    fixture.detectChanges();
    expect(componente.archivoA()).toBe(archivoA);
    expect(componente.errorEnvio()).not.toBeNull();

    seleccionar('archivo-a', new File(['A2'], 'otro.csv'));
    expect(componente.errorEnvio()).toBeNull();
    expect(componente.archivoB()).toBe(archivoB);
    expect(componente.puedeEnviar()).toBe(true);
  });

  it('P1-T11 envia exactamente un multipart con las partes A y B', () => {
    seleccionarAmbos();
    enviar();
    const peticion = httpMock.expectOne(urlCreacion);
    expect(peticion.request.method).toBe('POST');
    expect(peticion.request.body).toBeInstanceOf(FormData);
    expect(peticion.request.body.get('archivoA')).toBe(archivoA);
    expect(peticion.request.body.get('archivoB')).toBe(archivoB);
    expect(peticion.request.headers.has('Content-Type')).toBe(false);
    peticion.flush(null, { status: 400, statusText: 'Bad Request' });
  });

  it('P1-T12 impide el doble POST sincrono mientras la solicitud esta pendiente', () => {
    seleccionarAmbos();
    enviar();
    enviar();
    expect(componente.enviando()).toBe(true);
    expect(componente.puedeEnviar()).toBe(false);
    const peticion = httpMock.expectOne(urlCreacion);
    peticion.flush(null, { status: 400, statusText: 'Bad Request' });
    httpMock.expectNone(urlCreacion);
  });

  it('P1-T13 navega con ID seguro y bloquea otro POST tras el exito', async () => {
    const completarNavegacion = vi.fn();
    const navegacionPendiente = new Promise<boolean>((resolve) => {
      completarNavegacion.mockImplementation(() => resolve(true));
    });
    const navegar = vi.spyOn(router, 'navigate').mockReturnValue(navegacionPendiente);

    seleccionarAmbos();
    enviar();
    httpMock.expectOne(urlCreacion).flush(crearRespuesta(41), {
      status: 201, statusText: 'Created',
    });
    fixture.detectChanges();
    expect(navegar).toHaveBeenCalledWith(['/conciliaciones', '41']);
    expect(componente.creacionConfirmada()).toBe(true);
    expect(componente.navegando()).toBe(true);
    expect(componente.puedeEnviar()).toBe(false);
    enviar();
    httpMock.expectNone(urlCreacion);

    completarNavegacion();
    await navegacionPendiente;
    await Promise.resolve();
    await Promise.resolve();
    expect(componente.puedeEnviar()).toBe(false);
  });

  it.each([null, 0, -2, 2.5, Number.MAX_SAFE_INTEGER + 1])('P1-T14 bloquea ID no fiable %s', (id) => {
    const navegar = vi.spyOn(router, 'navigate').mockResolvedValue(true);
    seleccionarAmbos(); enviar();
    httpMock.expectOne(urlCreacion).flush({ ...crearRespuesta(1), id }, { status: 201, statusText: 'Created' });
    fixture.detectChanges();
    expect(componente.creacionConfirmada()).toBe(true);
    expect(componente.idCreado()).toBeNull();
    expect(componente.puedeEnviar()).toBe(false);
    expect(componente.puedeNuevaIntencion()).toBe(false);
    enviar(); httpMock.expectNone(urlCreacion);
    expect(navegar).not.toHaveBeenCalled();
  });

  it('P1-T15 presenta mensaje contractual 422 como texto, nunca como HTML', () => {
    seleccionarAmbos();
    enviar();
    const mensaje = '<img src=x onerror=alert(1)> Cabecera incorrecta';
    httpMock.expectOne(urlCreacion).flush({
      codigo: 'CSV_CABECERA_INVALIDA', mensaje,
      fecha: '2026-11-16T00:00:00Z', traceId: 'test', detalles: [],
    }, { status: 422, statusText: 'Unprocessable Entity' });
    fixture.detectChanges();

    const raiz = fixture.nativeElement as HTMLElement;
    expect(componente.errorEnvio()).toBe(mensaje);
    expect(raiz.querySelector('img')).toBeNull();
    expect(raiz.querySelector('[role="alert"]')?.textContent).toContain('<img');
  });

  it.each([0, 500, 503])('P1-T16/B4 conserva bloqueo con resultado incierto HTTP %s', (status) => {
    seleccionarAmbos(); enviar();
    const peticion = httpMock.expectOne(urlCreacion);
    if (status === 0) peticion.error(new ProgressEvent('error'));
    else peticion.flush(null, { status, statusText: 'Fallo de servicio' });
    expect(componente.errorEnvio()).toContain('Es posible que el servidor');
    expect(componente.resultadoIncierto()).toBe(true);
    expect(componente.puedeEnviar()).toBe(false);
    enviar(); httpMock.expectNone(urlCreacion);
  });

  it('P1-T17 conserva archivos tras rechazo contractual y permite otro envío manual', () => {
    seleccionarAmbos(); enviar();
    httpMock.expectOne(urlCreacion).flush(null, { status: 422, statusText: 'Unprocessable Entity' });
    expect(componente.archivoA()).toBe(archivoA);
    expect(componente.archivoB()).toBe(archivoB);
    expect(componente.puedeEnviar()).toBe(true);
    httpMock.expectNone(urlCreacion);
    enviar();
    const segunda = httpMock.expectOne(urlCreacion);
    expect(segunda.request.method).toBe('POST');
    segunda.flush(null, { status: 400, statusText: 'Bad Request' });
  });

  it.each(['false', 'rechazo'] as const)('P1-T18 conserva ID y bloqueo ante navegación %s', async (modo) => {
    const navegar = vi.spyOn(router, 'navigate');
    if (modo === 'false') navegar.mockResolvedValue(false);
    else navegar.mockRejectedValue(new Error('Navegacion fallida'));
    seleccionarAmbos(); enviar();
    httpMock.expectOne(urlCreacion).flush(crearRespuesta(77), { status: 201, statusText: 'Created' });
    await Promise.resolve(); await Promise.resolve(); await Promise.resolve();
    fixture.detectChanges();
    expect(componente.idCreado()).toBe('77');
    expect(componente.creacionConfirmada()).toBe(true);
    expect(componente.errorNavegacion()).toBe(true);
    expect(componente.puedeEnviar()).toBe(false);
    expect(fixture.nativeElement.querySelector('.carga__recuperacion a')?.getAttribute('href')).toContain('/conciliaciones/77');
    enviar(); httpMock.expectNone(urlCreacion);
  });
  it('REV-E09-P1-01 navega con el Long textual exacto de Location y bloquea otro POST', () => {
    const navegar = vi.spyOn(router, 'navigate').mockResolvedValue(true);
    const id = '9223372036854775807';
    seleccionarAmbos();
    enviar();
    httpMock.expectOne(urlCreacion).flush(crearRespuesta(Number(id)), {
      status: 201, statusText: 'Created', headers: { Location: '/api/v1/conciliaciones/' + id },
    });
    expect(navegar).toHaveBeenCalledWith(['/conciliaciones', id]);
    expect(componente.idCreado()).toBe(id);
    expect(componente.creacionConfirmada()).toBe(true);
    expect(componente.resultadoIncierto()).toBe(false);
    enviar();
    httpMock.expectNone(urlCreacion);
  });

  it.each(['/api/v1/conciliaciones/42', 'https://externo.invalid/41'])('REV-E09-P1-02 bloquea Location no fiable %s', (location) => {
    const navegar = vi.spyOn(router, 'navigate').mockResolvedValue(true);
    seleccionarAmbos(); enviar();
    httpMock.expectOne(urlCreacion).flush(crearRespuesta(41), { status: 201, statusText: 'Created', headers: { Location: location } });
    fixture.detectChanges();
    expect(componente.creacionConfirmada()).toBe(true);
    expect(componente.idCreado()).toBeNull();
    expect(componente.puedeEnviar()).toBe(false);
    expect(fixture.nativeElement.querySelector('.carga__recuperacion a')).toBeNull();
    enviar(); httpMock.expectNone(urlCreacion);
    expect(navegar).not.toHaveBeenCalled();
  });

  it.each([
    { status: 201, location: '/api/v1/conciliaciones/9007199254740993', esperado: '9007199254740993' },
    { status: 201, location: 'https://externo.invalid/41', esperado: null },
    { status: 201, location: null, esperado: null },
    { status: 200, location: '/api/v1/conciliaciones/9007199254740993', esperado: null },
    { status: 299, location: null, esperado: null },
  ])('REV-E09-P1-03 error de interpretación $status, $location', (variante) => {
    const navegar = vi.spyOn(router, 'navigate').mockResolvedValue(true);
    const transporte = vi.spyOn(TestBed.inject(HttpBackend), 'handle');
    const error = new HttpErrorResponse({
      status: variante.status, statusText: 'Respuesta 2xx no interpretable', url: urlCreacion,
      headers: variante.location === null ? new HttpHeaders() : new HttpHeaders({ Location: variante.location }),
      error: { error: new SyntaxError('JSON inválido'), text: '{' },
    });
    transporte.mockReturnValue(throwError(() => error));
    seleccionarAmbos(); enviar();
    expect(transporte.mock.calls.length).toBe(1);
    expect(transporte.mock.calls[0][0].method).toBe('POST');
    expect(transporte.mock.calls[0][0].url).toBe(urlCreacion);
    expect(componente.resultadoIncierto()).toBe(true);
    expect(componente.creacionConfirmada()).toBe(false);
    expect(componente.estadoPantalla()).toBe('incierto');
    expect(componente.idCreado()).toBe(variante.esperado);
    expect(componente.enviando()).toBe(false);
    expect(componente.puedeEnviar()).toBe(false);
    expect(componente.errorEnvio()).toContain('No vuelva a enviar');
    const raiz = fixture.nativeElement as HTMLElement;
    expect((raiz.querySelector('#archivo-a') as HTMLInputElement).disabled).toBe(true);
    expect((raiz.querySelector('#archivo-b') as HTMLInputElement).disabled).toBe(true);
    const enlace = raiz.querySelector('.carga__recuperacion a');
    if (variante.esperado === null) expect(enlace).toBeNull();
    else expect(enlace?.getAttribute('href')).toBe('/conciliaciones/' + variante.esperado);
    enviar(); expect(transporte.mock.calls.length).toBe(1);
    httpMock.expectNone(urlCreacion); expect(navegar).not.toHaveBeenCalled();
  });

  it('REV-E09-P1-04 bloquea 201 sin cuerpo y ofrece consulta manual por Location fiable', () => {
    const navegar = vi.spyOn(router, 'navigate').mockResolvedValue(true);
    seleccionarAmbos();
    enviar();
    httpMock.expectOne(urlCreacion).flush(null, {
      status: 201, statusText: 'Created', headers: { Location: '/api/v1/conciliaciones/41' },
    });
    fixture.detectChanges();
    expect(componente.resultadoIncierto()).toBe(true);
    expect(componente.creacionConfirmada()).toBe(false);
    expect(componente.idCreado()).toBe('41');
    expect(componente.puedeEnviar()).toBe(false);
    expect(navegar).not.toHaveBeenCalled();
    expect(fixture.nativeElement.querySelector('.carga__recuperacion a')?.getAttribute('href'))
      .toBe('/conciliaciones/41');
    enviar();
    httpMock.expectNone(urlCreacion);
  });

  it('REV-E09-P1-05 bloquea un 2xx distinto de 201 incluso con cuerpo JSON interpretable', () => {
    const navegar = vi.spyOn(router, 'navigate').mockResolvedValue(true);
    seleccionarAmbos();
    enviar();
    httpMock.expectOne(urlCreacion).flush(crearRespuesta(41), { status: 200, statusText: 'OK' });
    expect(componente.resultadoIncierto()).toBe(true);
    expect(componente.creacionConfirmada()).toBe(false);
    expect(componente.idCreado()).toBeNull();
    expect(componente.puedeEnviar()).toBe(false);
    expect(navegar).not.toHaveBeenCalled();
    enviar();
    httpMock.expectNone(urlCreacion);
  });
  it('B4-P1-01 aplica validación al soltar y rechaza varios archivos; quitar conserva el otro lado', () => {
    seleccionarAmbos();
    const input = fixture.nativeElement.querySelector('#archivo-a') as HTMLInputElement;
    const drop = (archivos: File[]) => ({ preventDefault: () => {}, dataTransfer: { files: { length: archivos.length, item: (i: number) => archivos[i] ?? null } } } as unknown as DragEvent);
    componente.soltar('A', drop([archivoA, archivoB]), input);
    expect(componente.errorArchivoA()).toContain('un solo archivo'); expect(componente.puedeEnviar()).toBe(false);
    componente.soltar('A', drop([new File(['x'], 'x.txt')]), input);
    expect(componente.errorArchivoA()).toContain('.csv');
    componente.soltar('A', drop([archivoA]), input);
    expect(componente.puedeEnviar()).toBe(true);
    componente.quitar('A', input);
    expect(componente.archivoA()).toBeNull(); expect(componente.archivoB()).toBe(archivoB);
    expect(componente.puedeEnviar()).toBe(false); httpMock.expectNone(urlCreacion);
  });
});
