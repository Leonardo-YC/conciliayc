import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { Footer } from './footer';

describe('Footer AJ-VIS-01', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({ imports: [Footer], providers: [provideRouter([])] }).compileComponents();
  });

  it('muestra la identificación profesional y un único enlace externo seguro', () => {
    const fixture = TestBed.createComponent(Footer);
    fixture.detectChanges();
    const dom = fixture.nativeElement as HTMLElement;
    const link = dom.querySelector<HTMLAnchorElement>('.author-link')!;
    expect(dom.querySelector('.author')?.textContent).toContain('Desarrollado por');
    expect(link.textContent).toContain('Leonardo YC');
    expect(link.getAttribute('href')).toBe('https://www.linkedin.com/in/leonardoyc/');
    expect(link.target).toBe('_blank');
    expect(link.rel.split(/\s+/).sort()).toEqual(['noopener', 'noreferrer']);
    expect(link.getAttribute('aria-label')).toContain('LinkedIn');
    expect(link.querySelector('svg')?.getAttribute('aria-hidden')).toBe('true');
    expect(dom.querySelectorAll('a[href^="https:"]').length).toBe(1);
  });

  it('conserva los cuatro enlaces internos y un enlace de autor enfocable', () => {
    const fixture = TestBed.createComponent(Footer);
    fixture.detectChanges();
    const dom = fixture.nativeElement as HTMLElement;
    expect(Array.from(dom.querySelectorAll('nav a'), a => a.getAttribute('href'))).toEqual(['/', '/conciliar', '/demo', '/acerca-de']);
    const link = dom.querySelector<HTMLAnchorElement>('.author-link')!;
    expect(link.tabIndex).toBe(0);
    link.focus();
    expect(document.activeElement).toBe(link);
  });
  it('reutiliza el logo común junto al nombre del proyecto', () => {
    const fixture = TestBed.createComponent(Footer);
    fixture.detectChanges();
    const brand = fixture.nativeElement.querySelector('.footer-brand') as HTMLElement;
    const logo = brand.querySelector('img')!;
    expect(brand.querySelector('strong')?.textContent).toBe('ConciliaYC');
    expect(logo.getAttribute('src')).toBe('brand/logo.svg');
    expect(logo.getAttribute('alt')).toBe('');
    expect(logo.getAttribute('aria-hidden')).toBe('true');
  });

});
