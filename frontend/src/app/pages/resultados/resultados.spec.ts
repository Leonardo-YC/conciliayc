import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, TestRequest, provideHttpClientTesting } from '@angular/common/http/testing';
import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';

import { API_BASE_URL } from '../../core/api/api-config';
import type {
  DetalleConciliacionResponse,
  PaginaResultadosResponse,
  ResultadoConciliacionResponse,
  TipoResultado,
} from '../../core/api/conciliacion.models';
import { Resultados } from './resultados';

@Component({ standalone: true, template: '<p>Inicio</p>' })
class InicioPrueba {}

describe('Resultados P2 - E09.6', () => {
  const baseUrl = 'http://api.test.invalid/api/v1';
  const todas: TipoResultado[] = [
    'COINCIDENTE', 'DISCREPANTE', 'SOLO_A', 'SOLO_B',
    'AMBIGUA_A', 'AMBIGUA_B', 'INVALIDO_A', 'INVALIDO_B',
  ];
  const vacios = {
    COINCIDENTE: 0, DISCREPANTE: 0, SOLO_A: 0, SOLO_B: 0,
    AMBIGUA_A: 0, AMBIGUA_B: 0, INVALIDO_A: 0, INVALIDO_B: 0,
  };
  let harness: RouterTestingHarness;
  let componente: Resultados;
  let httpMock: HttpTestingController;
  let router: Router;

  function detalle(id = 41): DetalleConciliacionResponse {
    return {
      id, creadaEn: '2026-11-17T09:30:00Z', nombreA: 'interno.csv',
      nombreB: 'operador.csv', hashA: 'abc123', hashB: 'def456',
      versionReglas: 'C01-RN-1.0', filasA: 3, filasB: 2,
      totalResultados: 5,
      conteos: { ...vacios, COINCIDENTE: 2, DISCREPANTE: 1, SOLO_A: 1, SOLO_B: 1 },
    };
  }

  function fila(tipo: TipoResultado, extras: Partial<ResultadoConciliacionResponse> = {}): ResultadoConciliacionResponse {
    return {
      tipo, referenciaEnvio: 'ENV-0001', filaA: 2, filaB: 3,
      camposDiferentes: null,
      a: { numeroLinea: 2, fechaRegistro: '2026-11-16', unidades: 1, estado: 'ENTREGADO' },
      b: { numeroLinea: 3, fechaRegistro: '2026-11-16', unidades: 1, estado: 'ENTREGADO' },
      motivo: null, ...extras,
    };
  }

  function pagina(
    items: ResultadoConciliacionResponse[] = [fila('COINCIDENTE')],
    numero = 0,
    totalPaginas = 1,
    totalElementos = items.length,
  ): PaginaResultadosResponse {
    return { items, pagina: numero, tamanio: 20, totalElementos, totalPaginas };
  }

  async function navegar(id: string): Promise<void> {
    componente = await harness.navigateByUrl(`/conciliaciones/${id}`, Resultados);
    harness.detectChanges();
  }

  function dom(): HTMLElement {
    harness.detectChanges();
    const elemento = harness.routeNativeElement;
    if (elemento === null) throw new Error('No se renderizo la ruta P2');
    return elemento as HTMLElement;
  }

  function peticionDetalle(id = '41'): TestRequest {
    return httpMock.expectOne(`${baseUrl}/conciliaciones/${id}`);
  }

  function peticionResultados(id = '41', numero = 0): TestRequest {
    return httpMock.expectOne((solicitud) => solicitud.url ===
      `${baseUrl}/conciliaciones/${id}/resultados` &&
      solicitud.params.get('pagina') === String(numero));
  }

  function responderInicial(id = '41', respuesta = detalle(), listado = pagina()): void {
    peticionDetalle(id).flush(respuesta);
    peticionResultados(id).flush(listado);
    harness.detectChanges();
  }

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [Resultados],
      providers: [
        provideRouter([
          { path: '', component: InicioPrueba },
          { path: 'conciliaciones/:id', component: Resultados },
        ]),
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: API_BASE_URL, useValue: baseUrl },
      ],
    }).compileComponents();
    httpMock = TestBed.inject(HttpTestingController);
    router = TestBed.inject(Router);
    harness = await RouterTestingHarness.create();
  });

  afterEach(() => httpMock.verify({ ignoreCancelled: true }));

  it('P2-T01 presenta titulo, identificador y enlace de nueva conciliacion', async () => {
    await navegar('41');
    expect(dom().querySelector('h1')?.textContent).toContain('Resultados de conciliación');
    expect(dom().querySelector('section.resultados-pagina')).not.toBeNull();
    expect(dom().textContent).toContain('#41');
    expect(dom().querySelector('a[href="/"]')?.textContent).toContain('Nueva conciliación');
    responderInicial();
  });

  it('P2-T02 emite exactamente dos GET para un ID positivo, nunca POST', async () => {
    await navegar('41');
    const a = peticionDetalle();
    const b = peticionResultados();
    expect(a.request.method).toBe('GET');
    expect(b.request.method).toBe('GET');
    httpMock.expectNone((req) => req.method === 'POST');
    a.flush(detalle());
    b.flush(pagina());
  });

  it('P2-T03 rechaza ID no canonicos, nulos equivalentes y fuera de rango sin GET', async () => {
    for (const id of ['0', '001', '-1', '1.5', '1e3', '9223372036854775808', '99999999999999999999999']) {
      await navegar(id);
      expect(componente.idActual()).toBeNull();
      expect(dom().textContent).toContain('Identificador de conciliación inválido');
      httpMock.expectNone((req) => req.url.startsWith(baseUrl));
    }
  });

  it('P2-T04 conserva intacto el valor maximo Java Long como cadena', async () => {
    const id = '9223372036854775807';
    await navegar(id);
    expect(componente.idActual()).toBe(id);
    peticionDetalle(id).flush(detalle());
    peticionResultados(id).flush(pagina());
    expect(dom().textContent).toContain(id);
  });

  it('P2-T05 muestra metadatos de GET detalle sin depender del GET de resultados', async () => {
    await navegar('41');
    peticionDetalle().flush(detalle());
    const raiz = dom();
    expect(raiz.textContent).toContain('interno.csv');
    expect(raiz.textContent).toContain('operador.csv');
    expect(raiz.textContent).toContain('C01-RN-1.0');
    expect(raiz.textContent).toContain('2026-11-17T09:30:00Z');
    expect(componente.estadoResultados()).toBe('cargando');
    peticionResultados().flush(pagina());
  });

  it('P2-T06 consulta resultados con pagina 0 y tamanio 20', async () => {
    await navegar('41');
    const req = peticionResultados();
    expect(req.request.params.get('pagina')).toBe('0');
    expect(req.request.params.get('tamanio')).toBe('20');
    expect(req.request.params.has('estado')).toBe(false);
    req.flush(pagina());
    peticionDetalle().flush(detalle());
  });

  it('P2-T07 muestra exactamente los ocho conteos entregados y no los recalcula de la pagina', async () => {
    await navegar('41');
    const info = detalle();
    info.conteos = { COINCIDENTE: 6, DISCREPANTE: 4, SOLO_A: 3, SOLO_B: 2,
      AMBIGUA_A: 5, AMBIGUA_B: 7, INVALIDO_A: 8, INVALIDO_B: 9 };
    peticionDetalle().flush(info);
    peticionResultados().flush(pagina([fila('COINCIDENTE')]));
    const conteos = dom().querySelectorAll('.conteos > div');
    expect(conteos.length).toBe(8);
    expect(Array.from(conteos).map((div) => Number(div.querySelector('dd')?.textContent?.trim())))
      .toEqual([6, 4, 3, 2, 5, 7, 8, 9]);
  });

  it('P2-T08 presenta los ocho tipos contractuales sin reclasificar', async () => {
    await navegar('41');
    peticionDetalle().flush(detalle());
    peticionResultados().flush(pagina(todas.map((tipo) => fila(tipo))));
    const celdas = Array.from(dom().querySelectorAll('tbody tr td:first-child'));
    expect(celdas.map((x) => x.textContent?.trim())).toEqual(todas);
  });

  it('P2-T09 representa lados y referencias nulos con textos comprensibles', async () => {
    await navegar('41');
    peticionDetalle().flush(detalle());
    peticionResultados().flush(pagina([
      fila('SOLO_A', { b: null, filaB: null }),
      fila('SOLO_B', { a: null, filaA: null }),
      fila('INVALIDO_A', { referenciaEnvio: null, a: {
        numeroLinea: 4, fechaRegistro: null, unidades: null, estado: null,
      }, b: null }),
      fila('AMBIGUA_A', { b: null, filaB: null, motivo: 'Duplicado en A' }),
      fila('AMBIGUA_B', { a: null, filaA: null, motivo: 'Duplicado en B' }),
      fila('INVALIDO_B', { a: null, filaA: null, referenciaEnvio: null }),
    ]));
    const contenido = dom().textContent ?? '';
    expect(contenido).toContain('Sin registro B');
    expect(contenido).toContain('Sin registro A');
    expect(contenido).toContain('Sin referencia válida');
    expect(contenido).toContain('No disponible');
    expect(contenido).toContain('Duplicado en A');
    expect(contenido).toContain('Duplicado en B');
  });

  it('P2-T10 conserva cero, campos diferentes, motivo y texto original escapado', async () => {
    await navegar('41');
    peticionDetalle().flush(detalle());
    peticionResultados().flush(pagina([
      fila('DISCREPANTE', { camposDiferentes: ['fecha_registro', 'unidades'], motivo: 'Diferencia confirmada',
        a: { numeroLinea: 3, fechaRegistro: null, unidades: 0, estado: '',
          codigoError: 'CAMPO_INVALIDO', textoOriginal: '<script>malicioso</script>' },
      }),
      fila('COINCIDENTE', { camposDiferentes: [], motivo: null }),
    ]));
    const raiz = dom();
    expect(raiz.textContent).toContain('fecha_registro');
    expect(raiz.textContent).toContain('unidades');
    expect(raiz.textContent).toContain('Diferencia confirmada');
    expect(raiz.textContent).toContain('CAMPO_INVALIDO');
    expect(raiz.textContent).toContain('<script>malicioso</script>');
    expect(raiz.querySelector('script')).toBeNull();
    expect(raiz.querySelector('tbody')?.textContent).toMatch(/Unidades\s*0/);
    expect(raiz.textContent).toContain('Sin información adicional');
  });

  it('P2-T11 cambia el filtro enviando el codigo contractual exacto', async () => {
    await navegar('41');
    responderInicial();
    const selector = dom().querySelector('#filtro-tipo') as HTMLSelectElement;
    selector.value = 'DISCREPANTE';
    selector.dispatchEvent(new Event('change', { bubbles: true }));
    const req = peticionResultados();
    expect(req.request.params.get('estado')).toBe('DISCREPANTE');
    req.flush(pagina([fila('DISCREPANTE')]));
    expect(componente.filtro()).toBe('DISCREPANTE');
  });

  it('P2-T12 omite totalmente estado al volver a Todos', async () => {
    await navegar('41');
    responderInicial();
    componente.cambiarFiltro('SOLO_A');
    peticionResultados().flush(pagina([fila('SOLO_A')]));
    componente.cambiarFiltro(null);
    const req = peticionResultados();
    expect(req.request.params.has('estado')).toBe(false);
    expect(req.request.params.get('pagina')).toBe('0');
    req.flush(pagina());
  });

  it('P2-T13 reinicia la pagina a cero al cambiar categoria', async () => {
    await navegar('41');
    responderInicial('41', detalle(), pagina([fila('COINCIDENTE')], 0, 3, 45));
    componente.siguiente();
    peticionResultados('41', 1).flush(pagina([fila('COINCIDENTE')], 1, 3, 45));
    expect(componente.paginaActual()).toBe(1);
    componente.cambiarFiltro('DISCREPANTE');
    const req = peticionResultados('41', 0);
    expect(req.request.params.get('estado')).toBe('DISCREPANTE');
    expect(componente.paginaActual()).toBe(0);
    req.flush(pagina([fila('DISCREPANTE')], 0, 1));
  });

  it('P2-T14 respeta limites de paginacion de 0, 1 y varias paginas', async () => {
    await navegar('41');
    responderInicial('41', detalle(), pagina([fila('COINCIDENTE')], 0, 3, 45));
    expect(componente.puedeAnterior()).toBe(false);
    expect(componente.puedeSiguiente()).toBe(true);
    componente.siguiente();
    peticionResultados('41', 1).flush(pagina([fila('COINCIDENTE')], 1, 3, 45));
    expect(componente.puedeAnterior()).toBe(true);
    componente.siguiente();
    peticionResultados('41', 2).flush(pagina([fila('COINCIDENTE')], 2, 3, 45));
    expect(componente.puedeSiguiente()).toBe(false);
    componente.siguiente();
    httpMock.expectNone((req) => req.url.includes('/resultados'));
    componente.anterior();
    peticionResultados('41', 1).flush(pagina([fila('COINCIDENTE')], 1, 3, 45));
    expect(componente.paginaActual()).toBe(1);
    componente.cambiarFiltro('SOLO_B');
    peticionResultados('41', 0).flush(pagina([fila('SOLO_B')], 0, 1, 1));
    expect(componente.puedeAnterior()).toBe(false);
    expect(componente.puedeSiguiente()).toBe(false);
  });

  it('P2-T15 distingue lista vacia y totalPaginas cero sin errores', async () => {
    await navegar('41');
    responderInicial('41', detalle(), pagina([], 0, 0, 0));
    expect(componente.estadoResultados()).toBe('vacio');
    expect(componente.puedeAnterior()).toBe(false);
    expect(componente.puedeSiguiente()).toBe(false);
    expect(dom().textContent).toContain('No hay resultados');
    expect(dom().textContent).toContain('Sin páginas');
    expect(dom().querySelector('tbody')).toBeNull();
  });

  it('P2-T16 maneja errores HTTP 400, 404 y 503 con texto seguro', async () => {
    await navegar('41');
    peticionDetalle().flush({ codigo: 'NO_EXISTE', mensaje: '<b>No existe</b>',
      fecha: 'hoy', traceId: '123', detalles: [] }, { status: 404, statusText: 'Not Found' });
    peticionResultados().flush(null, { status: 400, statusText: 'Bad Request' });
    expect(componente.estadoDetalle()).toBe('error');
    expect(componente.estadoResultados()).toBe('error');
    expect(dom().textContent).toContain('<b>No existe</b>');
    expect(dom().querySelector('b')).toBeNull();
    expect(dom().textContent).toContain('La solicitud no es válida');
    componente.recargarResultados();
    peticionResultados().flush(null, { status: 503, statusText: 'Service Unavailable' });
    expect(dom().textContent).toContain('temporalmente no disponible');
  });

  it('P2-T17 conserva datos validos solo del ID actual ante fallos parciales y de red', async () => {
    await navegar('41');
    peticionDetalle().flush(detalle());
    peticionResultados().flush(null, { status: 503, statusText: 'Unavailable' });
    expect(componente.detalle()?.nombreA).toBe('interno.csv');
    expect(componente.estadoResultados()).toBe('error');
    await navegar('42');
    expect(componente.detalle()).toBeNull();
    peticionDetalle('42').flush(null, { status: 503, statusText: 'Unavailable' });
    peticionResultados('42').flush(pagina([fila('SOLO_B')]));
    expect(componente.estadoDetalle()).toBe('error');
    expect(componente.paginaRespuesta()?.items[0].tipo).toBe('SOLO_B');
    componente.recargarDetalle();
    peticionDetalle('42').error(new ProgressEvent('error'));
    expect(componente.errorDetalle()).toContain('conectar con el servidor');
    expect(componente.paginaRespuesta()?.items[0].tipo).toBe('SOLO_B');
  });

  it('P2-T18 cancela respuestas obsoletas por filtro, pagina e ID y permite volver a P1', async () => {
    await navegar('41');
    const detalleAntiguo = peticionDetalle();
    const resultadosAntiguos = peticionResultados();
    componente.cambiarFiltro('DISCREPANTE');
    expect(resultadosAntiguos.cancelled).toBe(true);
    const resultadosFiltrados = peticionResultados();
    componente.cambiarFiltro('SOLO_A');
    expect(resultadosFiltrados.cancelled).toBe(true);
    const resultadosSoloA = peticionResultados();
    expect(resultadosSoloA.request.params.get('estado')).toBe('SOLO_A');
    resultadosSoloA.flush(pagina([fila('SOLO_A')], 0, 2, 35));
    componente.siguiente();
    const paginaUno = peticionResultados('41', 1);
    await navegar('42');
    expect(detalleAntiguo.cancelled).toBe(true);
    expect(paginaUno.cancelled).toBe(true);
    expect(componente.idActual()).toBe('42');
    expect(componente.filtro()).toBeNull();
    expect(componente.paginaActual()).toBe(0);
    expect(componente.paginaRespuesta()).toBeNull();
    peticionDetalle('42').flush(detalle(42));
    const actual = peticionResultados('42', 0);
    expect(actual.request.params.has('estado')).toBe(false);
    actual.flush(pagina([fila('COINCIDENTE')]));
    expect(componente.paginaRespuesta()?.items[0].tipo).toBe('COINCIDENTE');
    expect(dom().querySelector('a[href="/"]')).not.toBeNull();
    await router.navigateByUrl('/');
    expect(router.url).toBe('/');
  });
});
