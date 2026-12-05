import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { MODALIDAD_API } from '../../core/api/api-config';
import { RouterLink } from '@angular/router';
import { FlujoCreacionService, validarArchivoCsv } from '../../core/conciliacion/flujo-creacion.service';

type LadoArchivo = 'A' | 'B';
type EstadoCarga = 'inicial' | 'parcial' | 'invalida' | 'lista' | 'enviando' | 'error' | 'incierto' | 'exito';

@Component({
  selector: 'app-cargar-archivos', standalone: true, imports: [RouterLink],
  templateUrl: './cargar-archivos.html', styleUrl: './cargar-archivos.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class CargarArchivos {
  readonly publica = inject(MODALIDAD_API) === 'publica';
  private readonly flujo = inject(FlujoCreacionService);
  readonly archivoA = signal<File | null>(null);
  readonly archivoB = signal<File | null>(null);
  readonly avisoA = signal<string | null>(null);
  readonly avisoB = signal<string | null>(null);
  readonly enviando = this.flujo.enviando;
  readonly creacionConfirmada = this.flujo.creacionConfirmada;
  readonly resultadoIncierto = this.flujo.resultadoIncierto;
  readonly navegando = this.flujo.navegando;
  readonly errorEnvio = this.flujo.errorEnvio;
  readonly errorNavegacion = this.flujo.errorNavegacion;
  readonly idCreado = this.flujo.idCreado;
  readonly envioBloqueado = this.flujo.bloqueado;
  readonly puedeNuevaIntencion = this.flujo.puedeNuevaIntencion;
  readonly errorArchivoA = computed(() => this.avisoA() ?? validarArchivoCsv(this.archivoA()));
  readonly errorArchivoB = computed(() => this.avisoB() ?? validarArchivoCsv(this.archivoB()));
  readonly puedeEnviar = computed(() => this.archivoA() !== null && this.archivoB() !== null &&
    this.errorArchivoA() === null && this.errorArchivoB() === null && !this.envioBloqueado());
  readonly estadoPantalla = computed<EstadoCarga>(() => {
    if (this.resultadoIncierto()) return 'incierto';
    if (this.creacionConfirmada()) return 'exito';
    if (this.enviando()) return 'enviando';
    if (this.errorEnvio() !== null) return 'error';
    if (this.errorArchivoA() !== null || this.errorArchivoB() !== null) return 'invalida';
    if (this.archivoA() === null && this.archivoB() === null) return 'inicial';
    if (this.archivoA() === null || this.archivoB() === null) return 'parcial';
    return 'lista';
  });
  readonly mensajeEstado = computed(() => {
    if (this.enviando()) return 'Procesando la conciliación. No inicie otro envío, aunque cambie de página.';
    if (this.navegando()) return 'Conciliación creada. Abriendo resultados.';
    if (this.resultadoIncierto()) return 'Resultado de creación incierto; envío bloqueado.';
    if (this.creacionConfirmada()) return 'Creación confirmada por el servidor.';
    if (this.estadoPantalla() === 'lista') return 'Archivos listos para conciliar.';
    if (this.estadoPantalla() === 'parcial') return 'Seleccione el archivo restante.';
    if (this.estadoPantalla() === 'invalida') return 'Corrija los archivos indicados.';
    return 'Seleccione los dos archivos CSV.';
  });

  seleccionarArchivo(lado: LadoArchivo, evento: Event): void {
    if (this.envioBloqueado() || !(evento.target instanceof HTMLInputElement)) return;
    const archivos = evento.target.files;
    this.establecer(lado, archivos?.item(0) ?? null, (archivos?.length ?? 0) > 1);
  }

  permitirSoltar(evento: DragEvent): void {
    evento.preventDefault();
    if (evento.dataTransfer) evento.dataTransfer.dropEffect = this.envioBloqueado() ? 'none' : 'copy';
  }

  soltar(lado: LadoArchivo, evento: DragEvent, entrada: HTMLInputElement): void {
    evento.preventDefault();
    if (this.envioBloqueado() || !evento.dataTransfer) return;
    const archivos = evento.dataTransfer.files;
    if (archivos.length === 0) return;
    entrada.value = '';
    this.establecer(lado, archivos.item(0), archivos.length !== 1);
  }

  quitar(lado: LadoArchivo, entrada: HTMLInputElement): void {
    if (this.envioBloqueado()) return;
    entrada.value = '';
    this.establecer(lado, null, false);
    entrada.focus();
  }

  nuevaIntencion(a: HTMLInputElement, b: HTMLInputElement): void {
    if (!this.flujo.nuevaIntencion()) return;
    a.value = ''; b.value = '';
    this.archivoA.set(null); this.archivoB.set(null);
    this.avisoA.set(null); this.avisoB.set(null);
    // Los inputs se habilitan en el siguiente render; el foco puede volver al formulario por teclado.
  }

  enviar(evento: Event): void {
    evento.preventDefault();
    const a = this.archivoA(), b = this.archivoB();
    if (!this.publica && this.puedeEnviar() && a !== null && b !== null) this.flujo.iniciar(a, b);
  }

  private establecer(lado: LadoArchivo, archivo: File | null, multiple: boolean): void {
    const seleccion = lado === 'A' ? this.archivoA : this.archivoB;
    const aviso = lado === 'A' ? this.avisoA : this.avisoB;
    seleccion.set(multiple ? null : archivo);
    aviso.set(multiple ? 'Seleccione un solo archivo para este lado.' : null);
    this.flujo.limpiarError();
  }
}
