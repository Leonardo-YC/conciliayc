import { DOCUMENT } from '@angular/common';
import { Injectable, inject, signal } from '@angular/core';

export type ThemePreference = 'light' | 'dark';
export type ResolvedTheme = ThemePreference;
const KEY = 'conciliayc.theme';

function isPreference(value: unknown): value is ThemePreference {
  return value === 'light' || value === 'dark';
}

@Injectable({ providedIn: 'root' })
export class ThemeService {
  private readonly document = inject(DOCUMENT);
  private readonly window = this.document.defaultView;
  private readonly preferenceState = signal<ThemePreference>(this.readPreference());
  readonly preference = this.preferenceState.asReadonly();
  readonly resolved = this.preference;

  constructor() { this.apply(); }

  toggle(): void {
    this.setPreference(this.preference() === 'dark' ? 'light' : 'dark');
  }

  setPreference(value: string): void {
    const theme: ThemePreference = isPreference(value) ? value : 'dark';
    this.preferenceState.set(theme);
    try { this.window?.localStorage.setItem(KEY, theme); } catch { /* Preferencia de esta sesión. */ }
    this.apply();
  }

  private readPreference(): ThemePreference {
    try {
      const saved = this.window?.localStorage.getItem(KEY);
      if (isPreference(saved)) return saved;
      if (saved != null) this.window?.localStorage.setItem(KEY, 'dark');
    } catch { /* Storage puede estar bloqueado. */ }
    return 'dark';
  }

  private apply(): void {
    const theme = this.preference();
    this.document.documentElement.setAttribute('data-theme', theme);
    this.document.documentElement.style.colorScheme = theme;
  }
}
