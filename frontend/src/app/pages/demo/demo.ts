import { Component, DestroyRef, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { FlujoCreacionService } from '../../core/conciliacion/flujo-creacion.service';
import { ClassificationBadge } from '../../shared/components/classification-badge/classification-badge';
import type { TipoResultado } from '../../core/api/conciliacion.models';
import { MODALIDAD_API } from '../../core/api/api-config';

const NOMBRES = ['entregas-almacen.csv', 'entregas-distribucion.csv'] as const;
const HASHES = ['1a64fb69d64299b4d156bdd3a9197e2b61650c1f40261158f215c2534973f129', 'b18f7fd2cab7941d6ef2fd4aa19838cfedf62f895a9d9d69b511f3ee848e3ac8'];
const CABECERA = 'referencia_envio,fecha_registro,unidades,estado';
interface Recurso { nombre: string; archivo: File; filas: string[][]; url: string; }
export function filasVistaPrevia(texto: string): string[][] {
  const lineas = texto.split(/\r?\n/); if (lineas.at(-1) === '') lineas.pop();
  if (lineas.shift() !== CABECERA) throw new Error('Cabecera inesperada.');
  const filas = lineas.map(l => l.split(','));
  if (filas.some(f => f.length !== 4)) throw new Error('Recurso inválido.');
  return filas;
}
@Component({ selector: 'app-demo', standalone: true, imports: [RouterLink, ClassificationBadge], templateUrl: './demo.html', styleUrl: './demo.css' })
export class Demo {
  readonly flujo = inject(FlujoCreacionService);
  readonly publica = inject(MODALIDAD_API) === 'publica';
  readonly recursos = signal<Recurso[]>([]);
  readonly cargando = signal(false);
  readonly errorRecursos = signal('');
  readonly lista = computed(() => this.recursos().length === 2 && !this.cargando() && !this.errorRecursos());
  readonly expectativas: readonly { tipo: TipoResultado; cantidad: number }[] = [
    { tipo: 'COINCIDENTE', cantidad: 1 }, { tipo: 'DISCREPANTE', cantidad: 1 }, { tipo: 'SOLO_A', cantidad: 1 }, { tipo: 'SOLO_B', cantidad: 1 },
    { tipo: 'AMBIGUA_A', cantidad: 2 }, { tipo: 'AMBIGUA_B', cantidad: 1 }, { tipo: 'INVALIDO_A', cantidad: 1 }, { tipo: 'INVALIDO_B', cantidad: 1 },
  ];
  private readonly abort = new AbortController();
  private destruido = false;
  constructor() {
    inject(DestroyRef).onDestroy(() => { this.destruido = true; this.abort.abort(); this.liberar(); });
    void this.cargar();
  }
  async cargar(): Promise<void> {
    if (this.cargando() || this.destruido) return;
    this.cargando.set(true); this.errorRecursos.set(''); this.liberar();
    try {
      // Recursos estáticos del mismo origen, independientes de la API.
      const datos = await Promise.allSettled(NOMBRES.map(async (nombre, i) => {
        const respuesta = await fetch(`ejemplos/${nombre}`, { signal: this.abort.signal });
        if (!respuesta.ok) throw new Error('Recurso no disponible.');
        const bytes = await respuesta.arrayBuffer();
        const digest = await crypto.subtle.digest('SHA-256', bytes);
        const sha = Array.from(new Uint8Array(digest), b => b.toString(16).padStart(2, '0')).join('');
        if (sha !== HASHES[i]) throw new Error('Identidad oficial no conforme.');
        const filas = filasVistaPrevia(new TextDecoder('utf-8', { fatal: true }).decode(bytes));
        if (filas.length !== (i === 0 ? 6 : 5)) throw new Error('Cantidad de filas inesperada.');
        return { nombre, filas, archivo: new File([bytes], nombre, { type: 'text/csv' }) };
      }));
      if (!this.destruido) {
        const disponibles: Recurso[] = [];
        for (const d of datos) if (d.status === 'fulfilled') disponibles.push({ ...d.value, url: URL.createObjectURL(d.value.archivo) });
        this.recursos.set(disponibles);
        if (disponibles.length !== 2) this.errorRecursos.set('No se pudieron obtener ambos CSV oficiales. No se enviará ninguna conciliación.');
      }
    } catch { if (!this.destruido) this.errorRecursos.set('No se pudieron obtener los dos CSV oficiales. No se enviará ninguna conciliación.'); }
    finally { if (!this.destruido) this.cargando.set(false); }
  }
  ejecutar(): void {
    const [a, b] = this.recursos();
    if (this.lista() && !this.flujo.bloqueado() && a && b) this.flujo.iniciar(a.archivo, b.archivo);
  }
  private liberar(): void { for (const r of this.recursos()) URL.revokeObjectURL(r.url); this.recursos.set([]); }
}
