import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, DestroyRef, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { EMPTY, Subject, catchError, map, of, switchMap } from 'rxjs';
import { ConciliacionApiService, interpretarErrorApi } from '../../core/api/conciliacion-api.service';
import { FlujoCreacionService } from '../../core/conciliacion/flujo-creacion.service';
import { ClassificationBadge } from '../../shared/components/classification-badge/classification-badge';
import type {
  DetalleConciliacionResponse,
  OpcionesResultados,
  PaginaResultadosResponse,
  TipoResultado,
} from '../../core/api/conciliacion.models';

type EstadoConsulta = 'inicial' | 'cargando' | 'exito' | 'vacio' | 'error';
interface SolicitudDetalle { id: string; secuencia: number; }
interface SolicitudResultados {
  id: string;
  estado: TipoResultado | null;
  pagina: number;
  secuencia: number;
}

const MAX_JAVA_LONG = '9223372036854775807';
const TAMANIO_PAGINA = 20;
const CATEGORIAS: ReadonlyArray<{ codigo: TipoResultado; nombre: string }> = [
  { codigo: 'COINCIDENTE', nombre: 'Coincidente' },
  { codigo: 'DISCREPANTE', nombre: 'Discrepante' },
  { codigo: 'SOLO_A', nombre: 'Solo archivo A' },
  { codigo: 'SOLO_B', nombre: 'Solo archivo B' },
  { codigo: 'AMBIGUA_A', nombre: 'Ambigua A' },
  { codigo: 'AMBIGUA_B', nombre: 'Ambigua B' },
  { codigo: 'INVALIDO_A', nombre: 'Inválida A' },
  { codigo: 'INVALIDO_B', nombre: 'Inválida B' },
];

/** Validar como texto preserva el rango completo de Java Long sin redondeo. */
function validarIdRuta(id: string | null): string | null {
  if (id === null || !/^[1-9][0-9]*$/.test(id)) return null;
  if (id.length > MAX_JAVA_LONG.length) return null;
  if (id.length === MAX_JAVA_LONG.length && id > MAX_JAVA_LONG) return null;
  return id;
}

@Component({
  selector: 'app-resultados',
  standalone: true,
  imports: [RouterLink, ClassificationBadge],
  templateUrl: './resultados.html',
  styleUrl: './resultados.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Resultados {
  private readonly api = inject(ConciliacionApiService);
  private readonly flujo = inject(FlujoCreacionService);
  private readonly route = inject(ActivatedRoute);
  private readonly destroyRef = inject(DestroyRef);
  private readonly solicitudesDetalle = new Subject<SolicitudDetalle | null>();
  private readonly solicitudesResultados = new Subject<SolicitudResultados | null>();
  private secuenciaDetalle = 0;
  private secuenciaResultados = 0;

  readonly categorias = CATEGORIAS;
  readonly idActual = signal<string | null>(null);
  readonly errorId = signal<string | null>(null);
  readonly detalle = signal<DetalleConciliacionResponse | null>(null);
  readonly estadoDetalle = signal<EstadoConsulta>('inicial');
  readonly errorDetalle = signal<string | null>(null);
  readonly paginaRespuesta = signal<PaginaResultadosResponse | null>(null);
  readonly estadoResultados = signal<EstadoConsulta>('inicial');
  readonly errorResultados = signal<string | null>(null);
  readonly filtro = signal<TipoResultado | null>(null);
  readonly paginaActual = signal(0);
  readonly tamanio = TAMANIO_PAGINA;

  readonly distribucionDisponible = computed(() => {
    const info = this.detalle();
    if (!info || !Number.isSafeInteger(info.totalResultados) || info.totalResultados <= 0) return false;
    const valores = CATEGORIAS.map(c => info.conteos[c.codigo]);
    return valores.every(n => Number.isSafeInteger(n) && n >= 0) &&
      valores.reduce((a, b) => a + b, 0) === info.totalResultados;
  });

  readonly paginaFueraDeRango = computed(() => {
    const respuesta = this.paginaRespuesta();
    return this.estadoResultados() === 'vacio' && respuesta !== null &&
      respuesta.totalElementos > 0 && respuesta.totalPaginas > 0 &&
      respuesta.pagina >= respuesta.totalPaginas;
  });

  readonly puedeAnterior = computed(() => {
    const respuesta = this.paginaRespuesta();
    return (this.estadoResultados() === 'exito' || this.estadoResultados() === 'vacio') &&
      respuesta !== null && (this.paginaFueraDeRango() ||
        (respuesta.totalPaginas > 1 && this.paginaActual() > 0));
  });
  readonly puedeSiguiente = computed(() => {
    const respuesta = this.paginaRespuesta();
    return (this.estadoResultados() === 'exito' || this.estadoResultados() === 'vacio') &&
      respuesta !== null && respuesta.totalPaginas > 1 &&
      this.paginaActual() + 1 < respuesta.totalPaginas;
  });

  constructor() {
    // Cada flujo cancela su GET anterior al recibir una nueva solicitud o null.
    this.solicitudesDetalle.pipe(
      switchMap((solicitud) => solicitud === null ? EMPTY :
        this.api.obtenerConciliacion(solicitud.id).pipe(
          map((dato) => ({ solicitud, exito: true as const, dato })),
          catchError((error: unknown) => of({ solicitud, exito: false as const, error })),
        )),
      takeUntilDestroyed(this.destroyRef),
    ).subscribe((evento) => {
      if (evento.solicitud.secuencia !== this.secuenciaDetalle ||
          evento.solicitud.id !== this.idActual()) return;
      if (evento.exito) {
        this.detalle.set(evento.dato);
        this.estadoDetalle.set('exito');
        this.flujo.confirmarConsulta(evento.solicitud.id, evento.dato);
      } else {
        this.errorDetalle.set(this.mensajeError(evento.error));
        this.estadoDetalle.set('error');
      }
    });

    this.solicitudesResultados.pipe(
      switchMap((solicitud) => {
        if (solicitud === null) return EMPTY;
        // El filtro Todos se representa por ausencia de propiedad, nunca null.
        const opciones: OpcionesResultados = {
          pagina: solicitud.pagina,
          tamanio: TAMANIO_PAGINA,
          ...(solicitud.estado === null ? {} : { estado: solicitud.estado }),
        };
        return this.api.obtenerResultados(solicitud.id, opciones).pipe(
          map((dato) => ({ solicitud, exito: true as const, dato })),
          catchError((error: unknown) => of({ solicitud, exito: false as const, error })),
        );
      }),
      takeUntilDestroyed(this.destroyRef),
    ).subscribe((evento) => {
      const solicitud = evento.solicitud;
      if (solicitud.secuencia !== this.secuenciaResultados ||
          solicitud.id !== this.idActual() ||
          solicitud.estado !== this.filtro() ||
          solicitud.pagina !== this.paginaActual()) return;
      if (evento.exito) {
        this.paginaRespuesta.set(evento.dato);
        this.estadoResultados.set(evento.dato.items.length === 0 ? 'vacio' : 'exito');
      } else {
        this.errorResultados.set(this.mensajeError(evento.error));
        this.estadoResultados.set('error');
      }
    });

    this.route.paramMap.pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe((parametros) => this.actualizarId(parametros.get('id')));
  }

  private actualizarId(idRecibido: string | null): void {
    const idValido = validarIdRuta(idRecibido);
    if (idValido !== null && idValido === this.idActual()) return;

    // Invalidar ANTES de cancelar; todas las respuestas antiguas dejan de ser vigentes.
    this.secuenciaDetalle++;
    this.secuenciaResultados++;
    this.solicitudesDetalle.next(null);
    this.solicitudesResultados.next(null);
    this.idActual.set(idValido);
    this.errorId.set(idValido === null ? 'Identificador de conciliación inválido.' : null);
    this.filtro.set(null);
    this.paginaActual.set(0);
    this.detalle.set(null);
    this.paginaRespuesta.set(null);
    this.errorDetalle.set(null);
    this.errorResultados.set(null);
    this.estadoDetalle.set('inicial');
    this.estadoResultados.set('inicial');

    if (idValido !== null) {
      this.recargarDetalle();
      this.recargarResultados();
    }
  }

  recargarDetalle(): void {
    const id = this.idActual();
    if (id === null) return;
    this.detalle.set(null);
    this.errorDetalle.set(null);
    this.estadoDetalle.set('cargando');
    this.solicitudesDetalle.next({ id, secuencia: ++this.secuenciaDetalle });
  }

  recargarResultados(): void {
    const id = this.idActual();
    if (id === null) return;
    this.paginaRespuesta.set(null);
    this.errorResultados.set(null);
    this.estadoResultados.set('cargando');
    this.solicitudesResultados.next({
      id,
      estado: this.filtro(),
      pagina: this.paginaActual(),
      secuencia: ++this.secuenciaResultados,
    });
  }

  seleccionarFiltro(evento: Event): void {
    const elemento = evento.target;
    if (!(elemento instanceof HTMLSelectElement)) return;
    const valor = elemento.value;
    if (valor !== '' && !CATEGORIAS.some((categoria) => categoria.codigo === valor)) return;
    this.cambiarFiltro(valor === '' ? null : valor as TipoResultado);
  }

  cambiarFiltro(estado: TipoResultado | null): void {
    if (this.idActual() === null || this.filtro() === estado) return;
    this.filtro.set(estado);
    this.paginaActual.set(0);
    this.recargarResultados();
  }

  anterior(): void {
    if (!this.puedeAnterior()) return;
    const respuesta = this.paginaRespuesta();
    if (this.paginaFueraDeRango() && respuesta !== null) {
      // Recuperación explícita del usuario; no disparar consultas desde computed.
      this.paginaActual.set(respuesta.totalPaginas - 1);
    } else {
      this.paginaActual.update((pagina) => pagina - 1);
    }
    this.recargarResultados();
  }

  siguiente(): void {
    if (!this.puedeSiguiente()) return;
    this.paginaActual.update((pagina) => pagina + 1);
    this.recargarResultados();
  }

  mostrarValor(valor: string | number | null): string {
    if (valor === null) return 'No disponible';
    if (typeof valor === 'string' && valor.trim() === '') return 'Vacío';
    return String(valor);
  }

  private mensajeError(error: unknown): string {
    if (!(error instanceof HttpErrorResponse)) {
      return 'No fue posible completar la consulta. Intente nuevamente.';
    }
    if (error.status === 0) {
      return 'No fue posible conectar con el servidor. Compruebe la conexión e intente nuevamente.';
    }
    const contractual = interpretarErrorApi(error);
    const mensaje = contractual?.mensaje.trim();
    if (mensaje) return mensaje.slice(0, 500);
    switch (error.status) {
      case 400: return 'La solicitud no es válida.';
      case 401:
      case 403: return 'No se dispone de autorización para consultar esta conciliación.';
      case 404: return 'No se encontró la conciliación solicitada.';
      case 503: return 'El servicio está temporalmente no disponible.';
      case 500: return 'Ocurrió un error inesperado en el servidor.';
      default: return 'No fue posible completar la consulta. Intente nuevamente.';
    }
  }
}
