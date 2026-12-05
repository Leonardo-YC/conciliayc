import { TestBed } from '@angular/core/testing';
import { ThemeService } from './theme.service';
import { vi } from 'vitest';

const KEY = 'conciliayc.theme';

describe('ThemeService AJ-VIS-02', () => {
  let previous: string | null;
  let previousTheme: string | null;
  let previousScheme: string;

  beforeEach(() => {
    previous = localStorage.getItem(KEY);
    previousTheme = document.documentElement.getAttribute('data-theme');
    previousScheme = document.documentElement.style.colorScheme;
    localStorage.removeItem(KEY);
    TestBed.configureTestingModule({});
  });

  afterEach(() => {
    TestBed.resetTestingModule();
    vi.restoreAllMocks();
    vi.unstubAllGlobals();
    if (previous === null) localStorage.removeItem(KEY); else localStorage.setItem(KEY, previous);
    if (previousTheme === null) document.documentElement.removeAttribute('data-theme');
    else document.documentElement.setAttribute('data-theme', previousTheme);
    document.documentElement.style.colorScheme = previousScheme;
  });

  function expectTheme(service: ThemeService, theme: 'light' | 'dark'): void {
    expect(service.preference()).toBe(theme);
    expect(service.resolved()).toBe(theme);
    expect(document.documentElement.getAttribute('data-theme')).toBe(theme);
    expect(document.documentElement.style.colorScheme).toBe(theme);
  }

  it.each([false, true])('primera visita oscura sin consultar preferencias del sistema (%s)', matches => {
    const media = vi.fn(() => ({ matches }));
    vi.stubGlobal('matchMedia', media);
    expectTheme(TestBed.inject(ThemeService), 'dark');
    expect(media).not.toHaveBeenCalled();
    expect(localStorage.getItem(KEY)).toBeNull();
  });

  it.each(['light', 'dark'] as const)('conserva la preferencia válida %s', theme => {
    localStorage.setItem(KEY, theme);
    expectTheme(TestBed.inject(ThemeService), theme);
    expect(localStorage.getItem(KEY)).toBe(theme);
  });

  it.each(['system', 'invalid', ''])('normaliza la preferencia antigua o inválida %s', saved => {
    localStorage.setItem(KEY, saved);
    expectTheme(TestBed.inject(ThemeService), 'dark');
    expect(localStorage.getItem(KEY)).toBe('dark');
  });

  it('alterna, aplica y persiste ambos modos', () => {
    const service = TestBed.inject(ThemeService);
    service.toggle();
    expectTheme(service, 'light');
    expect(localStorage.getItem(KEY)).toBe('light');
    service.toggle();
    expectTheme(service, 'dark');
    expect(localStorage.getItem(KEY)).toBe('dark');
  });

  it('una nueva instancia recupera la última elección', () => {
    TestBed.inject(ThemeService).setPreference('light');
    TestBed.resetTestingModule();
    TestBed.configureTestingModule({});
    expectTheme(TestBed.inject(ThemeService), 'light');
  });

  it('permanece operativo si la lectura y escritura local están bloqueadas', () => {
    vi.spyOn(Storage.prototype, 'getItem').mockImplementation(() => { throw new Error('blocked'); });
    vi.spyOn(Storage.prototype, 'setItem').mockImplementation(() => { throw new Error('blocked'); });
    const service = TestBed.inject(ThemeService);
    expectTheme(service, 'dark');
    service.toggle();
    expectTheme(service, 'light');
    service.toggle();
    expectTheme(service, 'dark');
  });

  it('mantiene oscuro aunque falle la escritura de la migración', () => {
    localStorage.setItem(KEY, 'system');
    vi.spyOn(Storage.prototype, 'setItem').mockImplementation(() => { throw new Error('blocked'); });
    expectTheme(TestBed.inject(ThemeService), 'dark');
  });
});
