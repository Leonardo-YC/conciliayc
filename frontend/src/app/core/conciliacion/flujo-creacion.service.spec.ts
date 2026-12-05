import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { API_BASE_URL } from '../api/api-config';
import type { DetalleConciliacionResponse } from '../api/conciliacion.models';
import { routes } from '../../app.routes';
import { CargarArchivos } from '../../pages/cargar-archivos/cargar-archivos';
import { Resultados } from '../../pages/resultados/resultados';
import { CLAVE_CREACION, FlujoCreacionService } from './flujo-creacion.service';

const BASE = 'http://api.test.invalid/api/v1';
const POST = `${BASE}/conciliaciones`;
const A = new File(['A'], 'a.csv');
const B = new File(['B'], 'b.csv');
const conteos = { COINCIDENTE: 1, DISCREPANTE: 0, SOLO_A: 0, SOLO_B: 0,
  AMBIGUA_A: 0, AMBIGUA_B: 0, INVALIDO_A: 0, INVALIDO_B: 0 };
const detalle = (id: number): DetalleConciliacionResponse => ({
  id, versionReglas: 'C01-RN-1.0', filasA: 1, filasB: 1, totalResultados: 1,
  conteos, creadaEn: '2026-11-25T12:00:00Z', nombreA: 'a.csv', nombreB: 'b.csv',
  hashA: 'a'.repeat(64), hashB: 'b'.repeat(64),
});

describe('B4 FlujoCreacionService compartido', () => {
  beforeEach(() => {
    sessionStorage.removeItem(CLAVE_CREACION);
    vi.spyOn(globalThis, 'fetch').mockRejectedValue(new Error('offline'));
    TestBed.configureTestingModule({ providers: [provideRouter(routes), provideHttpClient(),
      provideHttpClientTesting(), { provide: API_BASE_URL, useValue: BASE }] });
  });
  afterEach(() => {
    TestBed.inject(HttpTestingController).verify();
    vi.restoreAllMocks();
    sessionStorage.removeItem(CLAVE_CREACION);
  });

  it('B4-F01 mantiene un único POST al destruir Conciliar, ir a Demo y regresar', async () => {
    const harness = await RouterTestingHarness.create();
    const carga = await harness.navigateByUrl('/conciliar', CargarArchivos);
    const flujo = TestBed.inject(FlujoCreacionService);
    const http = TestBed.inject(HttpTestingController);
    carga.archivoA.set(A); carga.archivoB.set(B);
    carga.enviar(new Event('submit'));
    const solicitud = http.expectOne(POST);
    expect(flujo.iniciar(A, B)).toBe(false);
    await harness.navigateByUrl('/demo');
    expect(solicitud.cancelled).toBe(false);
    expect(flujo.iniciar(A, B)).toBe(false);
    const otraCarga = await harness.navigateByUrl('/conciliar', CargarArchivos);
    expect(otraCarga).not.toBe(carga);
    expect(otraCarga.enviando()).toBe(true);
    expect(otraCarga.envioBloqueado()).toBe(true);
    expect(otraCarga.archivoA()).toBeNull(); // No retención global de archivos privados.
    expect(flujo.iniciar(A, B)).toBe(false);
    solicitud.error(new ProgressEvent('error'));
    expect(otraCarga.resultadoIncierto()).toBe(true);
    expect(flujo.nuevaIntencion()).toBe(false);
    expect(flujo.iniciar(A, B)).toBe(false);
    await harness.navigateByUrl('/acerca-de');
    const tercera = await harness.navigateByUrl('/conciliar', CargarArchivos);
    expect(tercera.resultadoIncierto()).toBe(true);
    http.expectNone(POST);
  });

  it('B4-F02 no cambia la ruta elegida si el POST termina después de salir de Conciliar', async () => {
    const harness = await RouterTestingHarness.create('/conciliar');
    const flujo = TestBed.inject(FlujoCreacionService);
    const http = TestBed.inject(HttpTestingController);
    expect(flujo.iniciar(A, B)).toBe(true);
    const solicitud = http.expectOne(POST);
    await harness.navigateByUrl('/acerca-de');
    solicitud.flush(detalle(41), { status: 201, statusText: 'Created', headers: { Location: '/api/v1/conciliaciones/41' } });
    expect(TestBed.inject(Router).url).toBe('/acerca-de');
    expect(flujo.idCreado()).toBe('41'); expect(flujo.creacionConfirmada()).toBe(true);
    expect(flujo.iniciar(A, B)).toBe(false);
    http.expectNone(POST);
    const carga = await harness.navigateByUrl('/conciliar', CargarArchivos);
    expect(carga.puedeNuevaIntencion()).toBe(true);
    expect(harness.routeNativeElement?.querySelector('.carga__recuperacion a')?.getAttribute('href')).toBe('/conciliaciones/41');
    const boton = Array.from(harness.routeNativeElement?.querySelectorAll('button') ?? [])
      .find(b => b.textContent?.includes('Iniciar otra conciliación'));
    expect(boton).toBeDefined(); boton?.click(); harness.detectChanges();
    expect(flujo.bloqueado()).toBe(false);
    expect(flujo.iniciar(A, B)).toBe(true); // RN-14: mismos bytes, nueva intención explícita.
    http.expectOne(POST).flush(null, { status: 422, statusText: 'Unprocessable Entity' });
  });

  it('B4-F03 recupera solo el ID fiable exacto mediante GET; un 404 no libera el bloqueo', async () => {
    const id = '9223372036854775807';
    const harness = await RouterTestingHarness.create('/conciliar');
    const flujo = TestBed.inject(FlujoCreacionService);
    const http = TestBed.inject(HttpTestingController);
    expect(flujo.iniciar(A, B)).toBe(true);
    http.expectOne(POST).flush(null, { status: 201, statusText: 'Created', headers: { Location: '/api/v1/conciliaciones/' + id } });
    expect(flujo.resultadoIncierto()).toBe(true); expect(flujo.idCreado()).toBe(id);
    expect(flujo.nuevaIntencion()).toBe(false);
    // Un GET de otro recurso, aunque exitoso, no recupera la intención.
    await harness.navigateByUrl('/conciliaciones/12', Resultados);
    http.expectOne(`${POST}/12`).flush(detalle(12));
    http.expectOne(r => r.url === `${POST}/12/resultados`).flush({ items: [], pagina: 0, tamanio: 20, totalElementos: 0, totalPaginas: 0 });
    expect(flujo.resultadoIncierto()).toBe(true);
    const resultados = await harness.navigateByUrl(`/conciliaciones/${id}`, Resultados);
    http.expectOne(`${POST}/${id}`).flush(null, { status: 404, statusText: 'Not Found' });
    http.expectOne(r => r.url === `${POST}/${id}/resultados`).flush(null, { status: 404, statusText: 'Not Found' });
    expect(flujo.resultadoIncierto()).toBe(true);
    resultados.recargarDetalle();
    http.expectOne(`${POST}/${id}`).flush(detalle(Number(id)));
    expect(flujo.creacionConfirmada()).toBe(true); expect(flujo.idCreado()).toBe(id);
    expect(flujo.iniciar(A, B)).toBe(false);
    expect(flujo.nuevaIntencion()).toBe(true);
    http.expectNone(POST);
  });

  it('B4-F04 restaura una marca de envío pendiente como incierta sin POST automático', () => {
    sessionStorage.setItem(CLAVE_CREACION, JSON.stringify({ fase: 'enviando', id: null }));
    const flujo = TestBed.inject(FlujoCreacionService);
    expect(flujo.resultadoIncierto()).toBe(true);
    expect(flujo.iniciar(A, B)).toBe(false);
    expect(flujo.nuevaIntencion()).toBe(false);
    TestBed.inject(HttpTestingController).expectNone(POST);
  });

  it('B4-F05 una marca ilegible no desbloquea la intención', () => {
    sessionStorage.setItem(CLAVE_CREACION, '{');
    const flujo = TestBed.inject(FlujoCreacionService);
    expect(flujo.resultadoIncierto()).toBe(true);
    expect(flujo.iniciar(A, B)).toBe(false);
    TestBed.inject(HttpTestingController).expectNone(POST);
  });

  it('B4-F06 conserva únicamente fase e ID en storage; sin File ni nombre ni datos CSV', () => {
    const flujo = TestBed.inject(FlujoCreacionService);
    const http = TestBed.inject(HttpTestingController);
    expect(flujo.iniciar(A, B)).toBe(true);
    expect(JSON.parse(sessionStorage.getItem(CLAVE_CREACION) ?? '{}')).toEqual({ fase: 'enviando', id: null });
    http.expectOne(POST).flush(null, { status: 413, statusText: 'Payload Too Large' });
    expect(sessionStorage.getItem(CLAVE_CREACION)).toBeNull(); expect(flujo.bloqueado()).toBe(false);
    http.expectNone(POST);
  });
});
