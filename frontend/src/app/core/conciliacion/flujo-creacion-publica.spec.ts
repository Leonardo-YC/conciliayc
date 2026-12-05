import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { API_BASE_URL, MODALIDAD_API } from '../api/api-config';
import { CLAVE_CREACION, FlujoCreacionService } from './flujo-creacion.service';
const BASE = '/api/v1';
const A = new File(['A'], 'a.csv'), B = new File(['B'], 'b.csv');
const CLAVE = CLAVE_CREACION + '.publica';
describe('B5 creación pública', () => {
  beforeEach(() => {
    sessionStorage.removeItem(CLAVE);
    TestBed.configureTestingModule({ providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting(),
      { provide: API_BASE_URL, useValue: BASE }, { provide: MODALIDAD_API, useValue: 'publica' }] });
  });
  afterEach(() => { TestBed.inject(HttpTestingController).verify(); sessionStorage.removeItem(CLAVE); });
  it('sin sesión no envía ningún POST y permite otra intención explícita', () => {
    const flujo = TestBed.inject(FlujoCreacionService), http = TestBed.inject(HttpTestingController);
    expect(flujo.iniciar(A,B)).toBe(true);
    const sesion = http.expectOne(BASE + '/demo/session'); expect(sesion.request.headers.get('X-C01-Session')).toBe('1');
    sesion.flush(null,{status:503,statusText:'Unavailable'});
    http.expectNone(BASE + '/conciliaciones'); expect(flujo.bloqueado()).toBe(false);
    expect(flujo.errorEnvio()).toContain('No se envió el POST');
  });
  it('envía una sola intención con CSRF y recupera por GET el ID exacto tras perder la respuesta', () => {
    const flujo = TestBed.inject(FlujoCreacionService), http = TestBed.inject(HttpTestingController);
    expect(flujo.iniciar(A,B)).toBe(true); expect(flujo.iniciar(A,B)).toBe(false);
    http.expectOne(BASE + '/demo/session').flush({csrf:'a'.repeat(64)});
    const post = http.expectOne(BASE + '/conciliaciones');
    const clave = post.request.headers.get('X-C01-Intencion')!;
    expect(clave).toMatch(/^[a-f0-9-]{36}$/); expect(post.request.headers.get('X-C01-CSRF')).toBe('a'.repeat(64));
    expect(JSON.parse(sessionStorage.getItem(CLAVE) ?? '{}').intencion).toBe(clave);
    post.error(new ProgressEvent('error')); expect(flujo.resultadoIncierto()).toBe(true);
    flujo.recuperarIntencion(); http.expectOne(BASE + '/demo/intenciones/' + clave).flush(null,{status:404,statusText:'Not Found'});
    expect(flujo.bloqueado()).toBe(true);
    flujo.recuperarIntencion(); http.expectOne(BASE + '/demo/intenciones/' + clave).flush({id:'9223372036854775807'});
    expect(flujo.idCreado()).toBe('9223372036854775807'); expect(flujo.resultadoIncierto()).toBe(true);
    http.expectNone(BASE + '/conciliaciones');
  });
  it('una cuota contractual explícita libera; un 429 ajeno al contrato no acredita ausencia de persistencia', () => {
    const flujo = TestBed.inject(FlujoCreacionService), http = TestBed.inject(HttpTestingController);
    flujo.iniciar(A,B); http.expectOne(BASE + '/demo/session').flush({csrf:'a'.repeat(64)});
    http.expectOne(BASE + '/conciliaciones').flush({codigo:'DEMO_CUOTA',mensaje:'Cuota alcanzada',fecha:'x',traceId:'x',detalles:[]},{status:429,statusText:'Too Many Requests'});
    expect(flujo.bloqueado()).toBe(false);
    flujo.iniciar(A,B); http.expectOne(BASE + '/demo/session').flush({csrf:'a'.repeat(64)});
    http.expectOne(BASE + '/conciliaciones').flush(null,{status:429,statusText:'Too Many Requests'});
    expect(flujo.resultadoIncierto()).toBe(true); expect(flujo.bloqueado()).toBe(true);
  });
});
