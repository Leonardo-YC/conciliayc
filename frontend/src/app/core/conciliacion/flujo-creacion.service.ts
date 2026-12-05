import { HttpErrorResponse, HttpResponse } from '@angular/common/http';
import { DestroyRef, Injectable, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { NavigationStart, Router } from '@angular/router';
import { ConciliacionApiService, SinEnvioPublico, idDesdeLocation, interpretarErrorApi, resolverIdCreacion } from '../api/conciliacion-api.service';
import { MODALIDAD_API } from '../api/api-config';
import type { CrearConciliacionResponse, DetalleConciliacionResponse } from '../api/conciliacion.models';

export const MAX_ARCHIVO_BYTES = 1_048_576;
export const CLAVE_CREACION = 'conciliayc.creacion.v1';
type Fase = 'libre' | 'enviando' | 'incierto' | 'confirmado';
interface Estado { fase: Fase; id: string | null; mensaje: string | null; }
const LIBRE: Estado = { fase: 'libre', id: null, mensaje: null };
const INCIERTO = 'No se pudo confirmar el resultado. Es posible que el servidor lo haya procesado. No vuelva a enviar los archivos.';

export function validarArchivoCsv(archivo: File | null): string | null {
  if (archivo === null) return null;
  if (!/\.csv$/i.test(archivo.name)) return 'El archivo debe tener extensión .csv.';
  if (archivo.size > MAX_ARCHIVO_BYTES) return 'El archivo supera el máximo de 1 MiB (1048576 bytes).';
  return null;
}

function idValido(id: unknown): id is string {
  return typeof id === 'string' && /^[1-9][0-9]*$/.test(id) &&
    (id.length < 19 || (id.length === 19 && id <= '9223372036854775807'));
}

/** Una sola intención activa por instancia SPA. No retiene los File ni reintenta POST.
 * sessionStorage conserva únicamente el bloqueo y el ID de recuperación ante recarga de esta pestaña.
 * No constituye idempotencia del servidor ni coordinación entre pestañas. */
@Injectable({ providedIn: 'root' })
export class FlujoCreacionService {
  private readonly modalidad = inject(MODALIDAD_API);
  private readonly clave = this.modalidad === 'publica' ? CLAVE_CREACION + '.publica' : CLAVE_CREACION;
  private intencion: string | null = null;
  private readonly recuperandoInterno = signal(false);
  readonly recuperando = this.recuperandoInterno.asReadonly();
  private readonly api = inject(ConciliacionApiService);
  private readonly router = inject(Router);
  private readonly destroyRef = inject(DestroyRef);
  private readonly estado = signal<Estado>(this.restaurar());
  private readonly navegandoInterno = signal(false);
  private readonly falloNav = signal(false);
  private revisionRuta = 0;
  readonly enviando = computed(() => this.estado().fase === 'enviando');
  readonly resultadoIncierto = computed(() => this.estado().fase === 'incierto');
  readonly creacionConfirmada = computed(() => this.estado().fase === 'confirmado');
  readonly idCreado = computed(() => this.estado().id);
  readonly errorEnvio = computed(() => this.estado().mensaje);
  readonly navegando = this.navegandoInterno.asReadonly();
  readonly errorNavegacion = this.falloNav.asReadonly();
  readonly bloqueado = computed(() => this.estado().fase !== 'libre' || this.navegando());
  readonly puedeRecuperarIntencion = computed(() => this.modalidad === 'publica' && this.resultadoIncierto() && this.idCreado() === null && this.intencion !== null && !this.recuperando());
  readonly puedeNuevaIntencion = computed(() => this.creacionConfirmada() && this.idCreado() !== null && !this.navegando());

  constructor() {
    this.router.events.pipe(takeUntilDestroyed(this.destroyRef)).subscribe(evento => {
      if (evento instanceof NavigationStart) this.revisionRuta++;
    });
  }

  iniciar(a: File, b: File): boolean {
    if (this.bloqueado() || validarArchivoCsv(a) !== null || validarArchivoCsv(b) !== null) return false;
    if (this.modalidad === 'publica') {
      try {
        this.intencion = crypto.randomUUID();
        // Sin una marca persistida no se comienza una escritura pública.
        sessionStorage.setItem(this.clave, JSON.stringify({ fase: 'enviando', id: null, intencion: this.intencion }));
      } catch {
        this.intencion = null;
        this.cambiar({ fase: 'libre', id: null, mensaje: 'No se pudo guardar la intención. No se envió la solicitud.' });
        return false;
      }
    }
    const revision = this.revisionRuta;
    this.falloNav.set(false);
    this.cambiar({ fase: 'enviando', id: null, mensaje: null });
    try {
      (this.modalidad === 'publica' ? this.api.crearConciliacion(a, b, this.intencion!) : this.api.crearConciliacion(a, b)).pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
        next: respuesta => this.procesarRespuesta(respuesta, revision),
        error: (error: unknown) => this.procesarError(error),
        complete: () => { if (this.enviando()) this.incierto(null); },
      });
    } catch {
      this.incierto(null);
    }
    return true;
  }

  recuperarIntencion(): void {
    if (!this.puedeRecuperarIntencion() || this.intencion === null) return;
    this.recuperandoInterno.set(true);
    this.api.recuperarIntencion(this.intencion).pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: resultado => {
        if (this.resultadoIncierto() && idValido(resultado?.id)) this.incierto(resultado.id);
        else this.incierto(null);
      },
      error: () => { this.recuperandoInterno.set(false); this.cambiar({ fase: 'incierto', id: null, mensaje: 'No se ha podido recuperar la intención. La ausencia de referencia no confirma que no se haya creado. No se reenviará el POST.' }); },
      complete: () => this.recuperandoInterno.set(false),
    });
  }

  limpiarError(): void {
    if (!this.bloqueado()) this.cambiar(LIBRE);
  }

  /** Accion explicita distinta; jamás se desbloquea una intención incierta sin referencia confirmada. */
  nuevaIntencion(): boolean {
    if (!this.puedeNuevaIntencion()) return false;
    this.falloNav.set(false);
    this.cambiar(LIBRE);
    return true;
  }

  /** Solo el GET del mismo recurso fiable puede resolver incertidumbre. No se deriva ID de un JSON redondeado. */
  confirmarConsulta(id: string, detalle: DetalleConciliacionResponse): void {
    if (!this.resultadoIncierto() || this.idCreado() !== id || !idValido(id) || !detalle ||
        typeof detalle.id !== 'number' || !Number.isInteger(detalle.id) || detalle.id <= 0 ||
        (Number.isSafeInteger(detalle.id) ? String(detalle.id) !== id : Number(id) !== detalle.id) ||
        detalle.versionReglas !== 'C01-RN-1.0' || !Number.isSafeInteger(detalle.totalResultados) ||
        detalle.totalResultados < 0 || !detalle.conteos ||
        ![detalle.filasA, detalle.filasB].every(n => Number.isSafeInteger(n) && n >= 0) ||
        ![detalle.creadaEn, detalle.nombreA, detalle.nombreB, detalle.hashA, detalle.hashB].every(v => typeof v === 'string' && v.length > 0)) return;
    const categorias = ['COINCIDENTE', 'DISCREPANTE', 'SOLO_A', 'SOLO_B', 'AMBIGUA_A', 'AMBIGUA_B', 'INVALIDO_A', 'INVALIDO_B'] as const;
    const cantidades = categorias.map(c => detalle.conteos[c]);
    if (!cantidades.every(n => Number.isSafeInteger(n) && n >= 0) || cantidades.reduce((a,b) => a+b, 0) !== detalle.totalResultados) return;
    this.cambiar({ fase: 'confirmado', id, mensaje: null });
  }

  private procesarRespuesta(respuesta: HttpResponse<CrearConciliacionResponse>, revision: number): void {
    if (respuesta.status !== 201) { this.incierto(null); return; }
    const cuerpo: unknown = respuesta.body;
    if (cuerpo === null || typeof cuerpo !== 'object' || Array.isArray(cuerpo) || !Object.hasOwn(cuerpo, 'id')) {
      this.incierto(this.modalidad === 'publica' ? null : idDesdeLocation(respuesta.headers)); return;
    }
    const id = resolverIdCreacion(respuesta);
    if (id === null && this.modalidad === 'publica') { this.incierto(null); return; }
    this.cambiar({ fase: 'confirmado', id, mensaje: id === null ?
      'El servidor confirmó la creación, pero no devolvió un identificador fiable. No vuelva a enviar los archivos.' : null });
    // Si el usuario ya cambió de ruta, no secuestrar su navegación. El enlace permanece disponible.
    if (id === null || revision !== this.revisionRuta) return;
    this.navegandoInterno.set(true);
    try {
      void this.router.navigate(['/conciliaciones', id]).then(ok => {
        if (!ok) this.registrarFalloNavegacion();
      }).catch(() => this.registrarFalloNavegacion()).finally(() => this.navegandoInterno.set(false));
    } catch {
      this.registrarFalloNavegacion(); this.navegandoInterno.set(false);
    }
  }

  private registrarFalloNavegacion(): void {
    this.falloNav.set(true);
    this.cambiar({ ...this.estado(), mensaje: 'La conciliación fue creada, pero no se pudo abrir la pantalla de resultados. Use el enlace disponible; no vuelva a enviar los archivos.' });
  }

  private procesarError(error: unknown): void {
    if (error instanceof SinEnvioPublico) {
      this.cambiar({ fase: 'libre', id: null, mensaje: 'API pública no disponible o sesión no obtenida. No se envió el POST.' }); return;
    }
    if (this.modalidad === 'publica' && error instanceof HttpErrorResponse) {
      const cuerpo = interpretarErrorApi(error);
      const rechazos: Record<string, number> = { DEMO_CSRF: 403, DEMO_SESION: 403, DEMO_ARCHIVOS: 422, DEMO_INTENCION: 400, DEMO_CUOTA: 429, DEMO_OCUPADA: 429 };
      if (cuerpo && rechazos[cuerpo.codigo] === error.status) {
        this.cambiar({ fase: 'libre', id: null, mensaje: cuerpo.mensaje }); return;
      }
      this.incierto(null); return;
    }
    // Solo rechazos de entrada explícitos permiten otro envío manual. Fallos de transporte,
    // 5xx, respuestas 2xx ilegibles y otros códigos no acreditan ausencia de persistencia.
    if (!(error instanceof HttpErrorResponse) || ![400, 413, 415, 422].includes(error.status)) {
      this.incierto(error instanceof HttpErrorResponse && error.status === 201 ? idDesdeLocation(error.headers) : null);
      return;
    }
    const mensajes: Record<number, string> = { 400: 'La solicitud no es válida.', 413: 'Uno de los archivos supera el límite permitido.', 415: 'El formato o codificación no es admitido.', 422: 'La estructura de uno de los CSV no es válida.' };
    const mensaje = interpretarErrorApi(error)?.mensaje.trim().slice(0, 500) || mensajes[error.status];
    this.cambiar({ fase: 'libre', id: null, mensaje });
  }

  private incierto(id: string | null): void {
    this.cambiar({ fase: 'incierto', id, mensaje: INCIERTO + (id === null ? ' No hay una referencia fiable para consultar.' : ' Puede consultar el identificador recibido.') });
  }

  private cambiar(estado: Estado): void {
    this.estado.set(estado);
    try {
      if (estado.fase === 'libre') { this.intencion = null; sessionStorage.removeItem(this.clave); }
      else sessionStorage.setItem(this.clave, JSON.stringify({ fase: estado.fase, id: estado.id, ...(this.modalidad === 'publica' ? { intencion: this.intencion } : {}) }));
    } catch { /* El bloqueo en memoria sigue vigente. */ }
  }

  private restaurar(): Estado {
    let valor: string | null;
    try { valor = sessionStorage.getItem(this.clave); } catch { return LIBRE; }
    if (valor === null) return LIBRE;
    try {
      const previo = JSON.parse(valor) as Partial<Estado> & { intencion?: unknown };
      if (this.modalidad === 'publica' && typeof previo?.intencion === 'string' && /^[a-f0-9-]{36}$/.test(previo.intencion)) this.intencion = previo.intencion;
      const id = idValido(previo?.id) ? previo.id : null;
      if (previo?.fase === 'confirmado' && id !== null) return { fase: 'confirmado', id, mensaje: null };
      return { fase: 'incierto', id, mensaje: INCIERTO };
    } catch {
      // Una marca presente pero ilegible no autoriza repetir una operación.
      return { fase: 'incierto', id: null, mensaje: INCIERTO };
    }
  }
}
