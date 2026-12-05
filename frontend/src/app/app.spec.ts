import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { App } from './app';
import { API_BASE_URL } from './core/api/api-config';
import { routes } from './app.routes';

const BASE = 'http://api.test.invalid/api/v1';

describe('App B2+B3', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [App],
      providers: [provideRouter(routes), provideHttpClient(), provideHttpClientTesting(), { provide: API_BASE_URL, useValue: BASE }],
    }).compileComponents();
  });
  afterEach(() => TestBed.inject(HttpTestingController).verify());

  it('crea el layout compartido y el enlace de salto', () => {
    const fixture = TestBed.createComponent(App);
    fixture.detectChanges();
    const dom = fixture.nativeElement as HTMLElement;
    expect(fixture.componentInstance).toBeTruthy();
    expect(dom.querySelector('main router-outlet')).not.toBeNull();
    expect(dom.querySelector('app-navbar nav')).not.toBeNull();
    expect(dom.querySelector('app-footer footer')).not.toBeNull();
    expect(dom.querySelector('a[href="#contenido-principal"]')).not.toBeNull();
    expect(dom.querySelector('main')?.getAttribute('tabindex')).toBe('-1');
  });

  it('Inicio, Acerca de y Demo no disparan peticiones API al entrar', async () => {
    const fetchMock = vi.spyOn(globalThis, 'fetch').mockRejectedValue(new Error('offline'));
    try {
    const harness = await RouterTestingHarness.create('/');
    const http = TestBed.inject(HttpTestingController);
    expect(harness.routeNativeElement?.querySelector('h1')?.textContent).toContain('Compara registros.');
    expect(harness.routeNativeElement?.textContent).toContain('Ejemplo ilustrativo · no ejecutado');
    expect(harness.routeNativeElement?.querySelectorAll('.classes-grid app-classification-badge').length).toBe(8);
    expect(harness.routeNativeElement?.querySelector('a[href="/demo"]')).not.toBeNull();
    await harness.navigateByUrl('/acerca-de');
    expect(harness.routeNativeElement?.querySelector('h1')?.textContent).toContain('Acerca del proyecto');
    expect(harness.routeNativeElement?.querySelectorAll('.architecture li').length).toBe(4);
    await harness.navigateByUrl('/demo');
    expect(harness.routeNativeElement?.textContent).toContain('Demostración interactiva');
    expect(harness.routeNativeElement?.querySelector('button[disabled]')).not.toBeNull();
    http.expectNone(() => true);
    } finally { fetchMock.mockRestore(); }
  });

  it('preserva las dos rutas operativas y evita GET ante ID inválido', async () => {
    const harness = await RouterTestingHarness.create('/conciliar');
    expect(harness.routeNativeElement?.querySelector('input#archivo-a')).not.toBeNull();
    expect(harness.routeNativeElement?.querySelector('input#archivo-b')).not.toBeNull();
    await harness.navigateByUrl('/conciliaciones/0');
    expect(harness.routeNativeElement?.textContent).toContain('Identificador de conciliación inválido');
    expect(harness.routeNativeElement?.querySelector('a[href="/conciliar"]')).not.toBeNull();
    expect(harness.routeNativeElement?.querySelector('a[href="/demo"]')).not.toBeNull();
    TestBed.inject(HttpTestingController).expectNone(() => true);
  });

  it('redirige rutas inexistentes a Inicio con aviso contextual', async () => {
    const harness = await RouterTestingHarness.create('/ruta-no-existente');
    expect(TestBed.inject(Router).url).toBe('/?rutaNoEncontrada=1');
    expect(harness.routeNativeElement?.textContent).toContain('La página solicitada no existe');
  });
});
