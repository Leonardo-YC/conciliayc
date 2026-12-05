import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';

@Component({ selector: 'app-acerca-de', standalone: true, imports: [RouterLink], templateUrl: './acerca-de.html', styleUrl: './acerca-de.css' })
export class AcercaDe {
  readonly architecture = [
    { name: 'Angular', detail: 'TypeScript · Interfaz web' },
    { name: 'API REST', detail: 'HTTP · JSON · Multipart' },
    { name: 'Spring Boot', detail: 'Java 21 · Motor y servicios' },
    { name: 'Oracle', detail: 'JPA / JDBC · Persistencia' },
  ];
}
