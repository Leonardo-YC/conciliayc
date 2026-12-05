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
import { CLAVE_CREACION } from '../../core/conciliacion/flujo-creacion.service';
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
    sessionStorage.removeItem(CLAVE_CREACION);
    await TestBed.configureTestingModule({
      imports: [Resultados],
      providers: [
        provideRouter([
          { path: 'conciliar', component: InicioPrueba },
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

  afterEach(() => { httpMock.verify({ ignoreCancelled: true }); sessionStorage.removeItem(CLAVE_CREACION); });

  it('P2-T01 presenta titulo, identificador y enlace de nueva conciliacion', async () => {
    await navegar('41');
    expect(dom().querySelector('h1')?.textContent).toContain('Conciliación #41');
    expect(dom().querySelector('section.resultados-pagina')).not.toBeNull();
    expect(dom().textContent).toContain('#41');
    expect(dom().querySelector('a[href="/conciliar"]')?.textContent).toContain('Nueva conciliación');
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
    expect(celdas.map((x) => x.querySelector('[data-kind]')?.getAttribute('data-kind'))).toEqual(todas);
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
    expect(dom().querySelector('a[href="/conciliar"]')).not.toBeNull();
    await router.navigateByUrl('/conciliar');
    expect(router.url).toBe('/conciliar');
  });
  it('REV-E09-P2-01 presenta los cinco escenarios OBS-B2-01 sin perder Unicode ni interpretar HTML', async () => {
    await navegar('41');
    const prefijo = 'obs_sintetico<img src=x onerror=alert(1)>';
    const original512 = prefijo + 'X'.repeat(159 - prefijo.length) + '🚀' + 'Z'.repeat(352);
    const fragmento = Array.from(original512).slice(0, 160).join('');
    const fechaInvalida = 'ENV-0001,2026-02-30,1,ENTREGADO';
    expect(Array.from(original512).length).toBe(512);
    expect(Array.from(fragmento).length).toBe(160);
    expect(fragmento.length).toBe(161);
    expect(fragmento.endsWith('🚀')).toBe(true);
    // Fixture de consumidor, no respuesta capturada ni prueba de persistencia.
    const invalido = (linea: number, codigoError: string, textoOriginal?: string): ResultadoConciliacionResponse => ({
      tipo: 'INVALIDO_A', referenciaEnvio: null, filaA: linea, filaB: null,
      camposDiferentes: null, b: null, motivo: null,
      a: { numeroLinea: linea, fechaRegistro: null, unidades: null, estado: null, codigoError,
        ...(textoOriginal === undefined ? {} : { textoOriginal }) },
    });
    const valido = fila('COINCIDENTE', { filaA: 2, filaB: 2,
      a: { numeroLinea: 2, fechaRegistro: '2026-10-01', unidades: 1, estado: 'ENTREGADO' },
      b: { numeroLinea: 2, fechaRegistro: '2026-10-01', unidades: 1, estado: 'ENTREGADO' } });
    const items = [valido, invalido(3, 'NUMERO_COLUMNAS'), invalido(4, 'NUMERO_COLUMNAS', fragmento),
      invalido(5, 'LONGITUD_LINEA'), invalido(6, 'FECHA_INVALIDA', fechaInvalida)];
    const info = { ...detalle(), filasA: 5, filasB: 1, totalResultados: 5,
      conteos: { ...vacios, COINCIDENTE: 1, INVALIDO_A: 4 } };
    responderInicial('41', info, pagina(items));
    const filas = Array.from(dom().querySelectorAll<HTMLTableRowElement>('tbody tr'));
    expect(filas.length).toBe(5);
    const valor = (celda: Element, etiqueta: string) => Array.from(celda.querySelectorAll('dt'))
      .find((dt) => dt.textContent?.trim() === etiqueta)?.nextElementSibling?.textContent;
    const celdaA = (i: number) => filas[i].cells[2];
    for (const registro of [valido.a!, valido.b!]) {
      expect(Object.hasOwn(registro, 'codigoError')).toBe(false);
      expect(Object.hasOwn(registro, 'textoOriginal')).toBe(false);
    }
    expect(valor(celdaA(0), 'Error')).toBeUndefined();
    expect(valor(filas[0].cells[3], 'Error')).toBeUndefined();
    expect(filas[0].querySelector('.texto-original')).toBeNull();
    const codigos = ['NUMERO_COLUMNAS', 'NUMERO_COLUMNAS', 'LONGITUD_LINEA', 'FECHA_INVALIDA'];
    for (let i = 1; i < filas.length; i++) {
      expect(valor(celdaA(i), 'Línea CSV')).toBe(String(i + 2));
      expect(valor(celdaA(i), 'Error')).toBe(codigos[i - 1]);
      expect(filas[i].cells[3].textContent).toContain('Sin registro B');
    }
    for (const i of [1, 3]) {
      expect(Object.hasOwn(items[i].a!, 'textoOriginal')).toBe(false);
      expect(celdaA(i).querySelector('.texto-original')).toBeNull();
      expect(celdaA(i).textContent).not.toContain('Fragmento del texto original');
    }
    expect(celdaA(2).querySelector('.texto-original')?.textContent).toBe(fragmento);
    expect(celdaA(2).textContent).toContain('Fragmento del texto original (máximo 160 puntos de código Unicode)');
    expect(celdaA(4).querySelector('.texto-original')?.textContent).toBe(fechaInvalida);
    expect(dom().querySelector('tbody img, tbody script')).toBeNull();
    httpMock.expectNone((r) => r.method === 'POST');
  });

  it('REV-E09-P2-02 aplica la misma etiqueta al lado B y omite NULL inesperado sin mostrar bloques vacios', async () => {
    await navegar('41');
    const texto = '<script>hostil</script>🚀';
    const bInvalido = fila('INVALIDO_B', { a: null, filaA: null, referenciaEnvio: null, filaB: 4,
      b: { numeroLinea: 4, fechaRegistro: null, unidades: null, estado: null,
        codigoError: 'NUMERO_COLUMNAS', textoOriginal: texto } });
    const bNulo = fila('INVALIDO_B', { a: null, filaA: null, referenciaEnvio: null, filaB: 5,
      b: { numeroLinea: 5, fechaRegistro: null, unidades: null, estado: null, codigoError: 'LONGITUD_LINEA' } });
    // Respuesta defensiva no nominal: conservar tipo contractual sin ampliarlo a null.
    const inesperado = { ...bNulo, b: { ...bNulo.b, textoOriginal: null } };
    peticionDetalle().flush(detalle());
    peticionResultados().flush({ items: [bInvalido, inesperado], pagina: 0, tamanio: 20, totalElementos: 2, totalPaginas: 1 });
    const celdas = Array.from(dom().querySelectorAll('tbody tr td:nth-child(4)'));
    expect(celdas[0].querySelector('.texto-original')?.textContent).toBe(texto);
    expect(celdas[0].textContent).toContain('Fragmento del texto original (máximo 160 puntos de código Unicode)');
    expect(celdas[1].textContent).toContain('LONGITUD_LINEA');
    expect(celdas[1].querySelector('.texto-original')).toBeNull();
    expect(dom().querySelector('tbody script')).toBeNull();
  });

  it('REV-E09-P2-03 diferencia ausencia total en pagina positiva sin recuperacion ficticia', async () => {
    await navegar('41');
    responderInicial('41', detalle(), pagina([fila('COINCIDENTE')], 0, 2, 21));
    componente.siguiente();
    const vacia = pagina([], 1, 0, 0);
    peticionResultados('41', 1).flush(vacia);
    expect(componente.paginaRespuesta()).toEqual(vacia);
    expect(componente.paginaFueraDeRango()).toBe(false);
    expect(componente.puedeAnterior()).toBe(false);
    expect(componente.puedeSiguiente()).toBe(false);
    expect(dom().textContent).toContain('No hay resultados');
    expect(dom().textContent).toContain('Sin páginas');
    httpMock.expectNone((r) => r.url.includes('/resultados'));
  });

  it('REV-E09-P2-04 conserva metadatos fuera de rango y recupera manualmente la ultima pagina', async () => {
    await navegar('41');
    responderInicial('41', detalle(), pagina([fila('COINCIDENTE')], 0, 3, 45));
    componente.cambiarFiltro('INVALIDO_A');
    peticionResultados('41', 0).flush(pagina([fila('INVALIDO_A')], 0, 3, 45));
    componente.siguiente();
    peticionResultados('41', 1).flush(pagina([fila('INVALIDO_A')], 1, 3, 45));
    componente.siguiente();
    const fuera = pagina([], 2, 1, 4);
    peticionResultados('41', 2).flush(fuera);
    expect(componente.paginaRespuesta()).toEqual(fuera);
    expect(componente.paginaActual()).toBe(2);
    expect(componente.paginaFueraDeRango()).toBe(true);
    expect(componente.puedeAnterior()).toBe(true);
    expect(componente.puedeSiguiente()).toBe(false);
    const raiz = dom();
    expect(raiz.textContent).toContain('fuera de rango');
    expect(raiz.textContent).toContain('4 resultados');
    expect(raiz.textContent).not.toContain('No hay resultados para el filtro seleccionado');
    expect(raiz.textContent).not.toContain('Página 3 de 1');
    httpMock.expectNone((r) => r.url.includes('/resultados'));
    const boton = raiz.querySelector('button[aria-label="Ir a la última página disponible"]') as HTMLButtonElement;
    expect(boton.disabled).toBe(false);
    boton.click();
    const recuperacion = peticionResultados('41', 0);
    expect(recuperacion.request.params.get('estado')).toBe('INVALIDO_A');
    expect(recuperacion.request.params.get('tamanio')).toBe('20');
    recuperacion.flush(pagina([fila('INVALIDO_A')], 0, 1, 4));
    expect(componente.paginaFueraDeRango()).toBe(false);
    expect(dom().textContent).toContain('Página 1 de 1');
    httpMock.expectNone((r) => r.url.startsWith(baseUrl));
  });
  it('B4-P2-01 calcula indicadores del DTO y no usa filas como denominador de distribución', async () => {
    await navegar('41');
    const info = { ...detalle(), filasA: 6, filasB: 5, totalResultados: 9,
      conteos: { COINCIDENTE: 1, DISCREPANTE: 1, SOLO_A: 1, SOLO_B: 1, AMBIGUA_A: 2, AMBIGUA_B: 1, INVALIDO_A: 1, INVALIDO_B: 1 } };
    responderInicial('41', info);
    expect(Array.from(dom().querySelectorAll('.resumen-numerico dd')).map(x => Number(x.textContent))).toEqual([11, 9, 2]);
    expect(dom().querySelectorAll('.conteos app-classification-badge')).toHaveLength(8);
    expect(dom().querySelector('.distribucion-etiqueta')?.textContent).toContain('9 resultados');
    expect(dom().querySelectorAll('.distribucion span')).toHaveLength(8);
  });
  it('B4-P2-02 no dibuja distribución con total cero', async () => {
    await navegar('41');
    responderInicial('41', { ...detalle(), totalResultados: 0, conteos: vacios }, pagina([]));
    expect(dom().querySelector('.distribucion')).toBeNull();
  });
});
