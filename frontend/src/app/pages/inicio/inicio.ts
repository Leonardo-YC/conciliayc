import { Component, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { ClassificationBadge, CLASSIFICATIONS } from '../../shared/components/classification-badge/classification-badge';

@Component({ selector: 'app-inicio', standalone: true, imports: [RouterLink, ClassificationBadge], templateUrl: './inicio.html', styleUrl: './inicio.css' })
export class Inicio {
  readonly classifications = CLASSIFICATIONS;
  readonly query = toSignal(inject(ActivatedRoute).queryParamMap);
}
