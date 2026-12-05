import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { Component } from '@angular/core';
import { Navbar } from './navbar';
import { ThemeService } from '../../../core/theme/theme.service';

@Component({ standalone: true, template: '' })
class TestPage {}

describe('Navbar AJ-VIS-02', () => {
  let previous: string | null;
  let previousTheme: string | null;
  let previousScheme: string;

  beforeEach(async () => {
    previous = localStorage.getItem('conciliayc.theme');
    previousTheme = document.documentElement.getAttribute('data-theme');
    previousScheme = document.documentElement.style.colorScheme;
    await TestBed.configureTestingModule({ imports: [Navbar], providers: [provideRouter([
      { path: '', component: TestPage }, { path: 'acerca-de', component: TestPage },
    ])] }).compileComponents();
  });

  afterEach(() => {
    TestBed.resetTestingModule();
    if (previous === null) localStorage.removeItem('conciliayc.theme');
    else localStorage.setItem('conciliayc.theme', previous);
    if (previousTheme === null) document.documentElement.removeAttribute('data-theme');
    else document.documentElement.setAttribute('data-theme', previousTheme);
    document.documentElement.style.colorScheme = previousScheme;
  });

  it('expone navegación, alternancia de tema y estado del menú', () => {
    const fixture = TestBed.createComponent(Navbar);
    fixture.detectChanges();
    const dom = fixture.nativeElement as HTMLElement;
    const button = dom.querySelector<HTMLButtonElement>('.menu-button')!;
    expect(dom.querySelectorAll('nav a').length).toBe(4);
    expect(dom.querySelectorAll('.theme-button').length).toBe(1);
    expect(dom.querySelector('select')).toBeNull();
    expect(button.getAttribute('aria-controls')).toBe('primary-navigation');
    expect(button.getAttribute('aria-expanded')).toBe('false');
    button.click(); fixture.detectChanges();
    expect(button.getAttribute('aria-expanded')).toBe('true');
    button.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape', bubbles: true })); fixture.detectChanges();
    expect(button.getAttribute('aria-expanded')).toBe('false');
  });

  it('alterna Sun/Moon con nombre y tooltip dinámicos sin navegar', () => {
    const fixture = TestBed.createComponent(Navbar);
    fixture.detectChanges();
    const theme = TestBed.inject(ThemeService);
    const initial = theme.preference();
    const dom = fixture.nativeElement as HTMLElement;
    const button = dom.querySelector<HTMLButtonElement>('.theme-button')!;
    const router = TestBed.inject(Router);
    const initialUrl = router.url;
    try {
      theme.setPreference('dark'); fixture.detectChanges();
      expect(button.type).toBe('button');
      expect(button.getAttribute('aria-label')).toBe('Cambiar a tema claro');
      expect(button.title).toBe('Cambiar a tema claro');
      expect(button.querySelector('.theme-sun')?.getAttribute('aria-hidden')).toBe('true');
      expect(button.querySelector('.theme-moon')).toBeNull();
      button.focus();
      expect(document.activeElement).toBe(button);
      button.click(); fixture.detectChanges();
      expect(theme.preference()).toBe('light');
      expect(button.getAttribute('aria-label')).toBe('Cambiar a tema oscuro');
      expect(button.title).toBe('Cambiar a tema oscuro');
      expect(button.querySelector('.theme-moon')?.getAttribute('aria-hidden')).toBe('true');
      expect(button.querySelector('.theme-sun')).toBeNull();
      button.click(); fixture.detectChanges();
      expect(theme.preference()).toBe('dark');
      expect(button.querySelector('.theme-sun')).not.toBeNull();
      expect(router.url).toBe(initialUrl);
    } finally { theme.setPreference(initial); }
  });

  it('cierra el menú al navegar', async () => {
    const fixture = TestBed.createComponent(Navbar);
    fixture.detectChanges();
    fixture.componentInstance.toggleMenu(); fixture.detectChanges();
    await TestBed.inject(Router).navigateByUrl('/acerca-de');
    fixture.detectChanges();
    expect(fixture.componentInstance.menuOpen()).toBe(false);
  });
  it('muestra el logo común junto al nombre sin duplicar su nombre accesible', () => {
    const fixture = TestBed.createComponent(Navbar);
    fixture.detectChanges();
    const brand = fixture.nativeElement.querySelector('.brand') as HTMLAnchorElement;
    const logo = brand.querySelector('img')!;
    expect(brand.getAttribute('href')).toBe('/');
    expect(brand.getAttribute('aria-label')).toBe('ConciliaYC — Inicio');
    expect(brand.textContent).toContain('ConciliaYC');
    expect(logo.getAttribute('src')).toBe('brand/logo.svg');
    expect(logo.getAttribute('alt')).toBe('');
    expect(logo.getAttribute('aria-hidden')).toBe('true');
  });

});
