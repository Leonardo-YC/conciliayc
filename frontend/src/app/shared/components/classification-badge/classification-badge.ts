import { Component, input } from '@angular/core';
import type { TipoResultado } from '../../../core/api/conciliacion.models';

export const CLASSIFICATIONS: readonly { code: TipoResultado; label: string; description: string }[] = [
  { code: 'COINCIDENTE', label: 'Coincidente', description: 'Referencia única y datos iguales en ambos reportes.' },
  { code: 'DISCREPANTE', label: 'Discrepante', description: 'Referencia única con diferencias en fecha, unidades o estado.' },
  { code: 'SOLO_A', label: 'Solo A', description: 'Registro válido presente solo en el archivo A.' },
  { code: 'SOLO_B', label: 'Solo B', description: 'Registro válido presente solo en el archivo B.' },
  { code: 'AMBIGUA_A', label: 'Ambigua A', description: 'Fila de A bloqueada por duplicidad de la referencia válida.' },
  { code: 'AMBIGUA_B', label: 'Ambigua B', description: 'Fila de B bloqueada por duplicidad de la referencia válida.' },
  { code: 'INVALIDO_A', label: 'Inválido A', description: 'Fila de A que no supera la validación.' },
  { code: 'INVALIDO_B', label: 'Inválido B', description: 'Fila de B que no supera la validación.' },
];
const LABELS = Object.fromEntries(CLASSIFICATIONS.map(item => [item.code, item.label])) as Record<TipoResultado, string>;

@Component({ selector: 'app-classification-badge', standalone: true,
  template: '<span class="classification" [attr.data-kind]="kind()">{{ labels[kind()] }}</span>',
  styleUrl: './classification-badge.css' })
export class ClassificationBadge {
  readonly kind = input.required<TipoResultado>();
  readonly labels = LABELS;
}
