import { HttpErrorResponse, HttpResponse } from '@angular/common/http';
import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  computed,
  inject,
  signal,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { Router, RouterLink } from '@angular/router';

import {
  ConciliacionApiService,
  interpretarErrorApi,
  idDesdeLocation,
  resolverIdCreacion,
} from '../../core/api/conciliacion-api.service';
import type { CrearConciliacionResponse } from '../../core/api/conciliacion.models';

type LadoArchivo = 'A' | 'B';
type EstadoCarga =
  | 'inicial'
  | 'parcial'
  | 'invalida'
  | 'lista'
  | 'enviando'
  | 'error'
  | 'incierto'
  | 'exito';

const MAX_ARCHIVO_BYTES = 1_048_576;

@Component({
  selector: 'app-cargar-archivos',
  standalone: true,
  imports: [RouterLink],
  templateUrl: './cargar-archivos.html',
  styleUrl: './cargar-archivos.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class CargarArchivos {
  private readonly api = inject(ConciliacionApiService);
  private readonly router = inject(Router);
  private readonly destroyRef = inject(DestroyRef);

  readonly archivoA = signal<File | null>(null);
  readonly archivoB = signal<File | null>(null);
  readonly enviando = signal(false);
  readonly creacionConfirmada = signal(false);
  readonly resultadoIncierto = signal(false);
  readonly navegando = signal(false);
  readonly errorEnvio = signal<string | null>(null);
  readonly errorNavegacion = signal(false);
  readonly idCreado = signal<string | null>(null);
  readonly envioBloqueado = computed(() => this.creacionConfirmada() || this.resultadoIncierto());

  readonly errorArchivoA = computed(() => this.validarArchivo(this.archivoA()));
  readonly errorArchivoB = computed(() => this.validarArchivo(this.archivoB()));

  readonly puedeEnviar = computed(() =>
    this.archivoA() !== null &&
    this.archivoB() !== null &&
    this.errorArchivoA() === null &&
    this.errorArchivoB() === null &&
    !this.enviando() &&
    !this.envioBloqueado(),
  );

  readonly estadoPantalla = computed<EstadoCarga>(() => {
    if (this.resultadoIncierto()) return 'incierto';
    if (this.creacionConfirmada()) return 'exito';
    if (this.enviando()) return 'enviando';
    if (this.errorEnvio() !== null) return 'error';
    if (this.errorArchivoA() !== null || this.errorArchivoB() !== null) {
      return 'invalida';
    }
    if (this.archivoA() === null && this.archivoB() === null) return 'inicial';
    if (this.archivoA() === null || this.archivoB() === null) return 'parcial';
    return 'lista';
  });

  readonly mensajeEstado = computed(() => {
    if (this.enviando()) return 'Enviando archivos para conciliación.';
    if (this.navegando()) return 'Conciliación creada. Abriendo resultados.';
    if (this.resultadoIncierto()) return 'Resultado de creación incierto; envío bloqueado.';
    if (this.creacionConfirmada()) return 'Creación confirmada por el servidor.';
    if (this.estadoPantalla() === 'lista') return 'Archivos listos para conciliar.';
    if (this.estadoPantalla() === 'parcial') return 'Seleccione el archivo restante.';
    if (this.estadoPantalla() === 'invalida') return 'Corrija los archivos indicados.';
    return 'Seleccione los dos archivos CSV.';
  });

  seleccionarArchivo(lado: LadoArchivo, evento: Event): void {
    if (this.enviando() || this.envioBloqueado()) return;

    const entrada = evento.target;
    if (!(entrada instanceof HTMLInputElement)) return;

    // Cancelar el selector normalmente no emite change: se conserva el archivo.
    // Un change real sin File representa una seleccion vacia.
    const archivo = entrada.files?.item(0) ?? null;

    if (lado === 'A') {
      this.archivoA.set(archivo);
    } else {
      this.archivoB.set(archivo);
    }

    // Un cambio de seleccion invalida el mensaje de la solicitud anterior.
    this.errorEnvio.set(null);
  }

  enviar(evento: Event): void {
    evento.preventDefault();

    // Guardia sincrona; se ejecuta antes de crear o suscribir el POST.
    if (!this.puedeEnviar()) return;

    const a = this.archivoA();
    const b = this.archivoB();
    if (a === null || b === null) return;

    this.enviando.set(true);
    this.errorEnvio.set(null);

    this.api.crearConciliacion(a, b)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (respuesta) => this.procesarRespuesta(respuesta),
        error: (error: unknown) => this.procesarError(error),
      });
  }

  private validarArchivo(archivo: File | null): string | null {
    if (archivo === null) return null;
    if (!/\.csv$/i.test(archivo.name)) {
      return 'El archivo debe tener extensión .csv.';
    }
    if (archivo.size > MAX_ARCHIVO_BYTES) {
      return 'El archivo supera el máximo de 1 MiB (1048576 bytes).';
    }
    return null;
  }

  private procesarRespuesta(respuesta: HttpResponse<CrearConciliacionResponse>): void {
    this.enviando.set(false);
    if (respuesta.status !== 201) {
      this.registrarResultadoIncierto(null);
      return;
    }
    // Un cuerpo ausente o sin ID no permite interpretar el DTO; Location aún
    // puede identificar el recurso para consulta manual, no para reenviar.
    const cuerpo: unknown = respuesta.body;
    if (cuerpo === null || typeof cuerpo !== 'object' || Array.isArray(cuerpo) ||
        !Object.hasOwn(cuerpo, 'id')) {
      this.registrarResultadoIncierto(idDesdeLocation(respuesta.headers));
      return;
    }

    // HTTP 201 confirma creación; un ID no fiable nunca habilita otro POST.
    this.creacionConfirmada.set(true);
    const id = resolverIdCreacion(respuesta);
    if (id === null) {
      this.errorEnvio.set(
        'El servidor confirmó la creación, pero no devolvió un identificador fiable. ' +
        'No vuelva a enviar los archivos: podría crear otra conciliación.',
      );
      return;
    }

    this.idCreado.set(id);
    this.navegando.set(true);

    try {
      void this.router.navigate(['/conciliaciones', id])
        .then((navego) => {
          if (!navego) this.registrarFalloNavegacion();
        })
        .catch(() => this.registrarFalloNavegacion())
        .finally(() => this.navegando.set(false));
    } catch {
      this.registrarFalloNavegacion();
      this.navegando.set(false);
    }
  }

  private registrarFalloNavegacion(): void {
    this.errorNavegacion.set(true);
    this.errorEnvio.set(
      'La conciliación fue creada, pero no se pudo abrir la pantalla de resultados. ' +
      'Use el enlace disponible; no vuelva a enviar los archivos.',
    );
  }

  private procesarError(error: unknown): void {
    this.enviando.set(false);
    // HttpClient puede emitir un error de interpretación conservando el 2xx.
    // No confundir esa rama con un rechazo contractual ni reenviar el POST.
    if (error instanceof HttpErrorResponse && error.status >= 200 && error.status < 300) {
      this.registrarResultadoIncierto(error.status === 201 ? idDesdeLocation(error.headers) : null);
      return;
    }
    this.errorEnvio.set(this.obtenerMensajeError(error));
  }

  private registrarResultadoIncierto(id: string | null): void {
    this.resultadoIncierto.set(true);
    this.idCreado.set(id);
    this.errorEnvio.set(
      'El servidor indicó éxito, pero no se pudo interpretar o confirmar la respuesta contractual. ' +
      'No vuelva a enviar los archivos: podría crear otra conciliación.' +
      (id === null ? '' : ' Puede consultar el identificador recibido mediante el enlace.'),
    );
  }

  private obtenerMensajeError(error: unknown): string {
    if (!(error instanceof HttpErrorResponse)) {
      return 'No fue posible completar la solicitud. Puede intentar nuevamente.';
    }

    if (error.status === 0) {
      return 'No se pudo confirmar el resultado de la solicitud. ' +
        'Es posible que el servidor la haya procesado. ' +
        'Reintentar podría crear una nueva conciliación.';
    }

    const contractual = interpretarErrorApi(error);
    const mensaje = contractual?.mensaje.trim();
    if (mensaje) return mensaje.slice(0, 500);

    switch (error.status) {
      case 400: return 'La solicitud no es válida.';
      case 413: return 'Uno de los archivos supera el limite permitido.';
      case 415: return 'El formato o codificación no es admitido.';
      case 422: return 'La estructura de uno de los CSV no es válida.';
      case 503: return 'El servicio no está disponible temporalmente.';
      case 500: return 'No se pudo completar la conciliación.';
      default: return 'No fue posible completar la solicitud.';
    }
  }
}
