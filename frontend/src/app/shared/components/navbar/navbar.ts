import { afterNextRender, Component, ElementRef, Injector, inject, signal, viewChild } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { NavigationEnd, Router, RouterLink, RouterLinkActive } from '@angular/router';
import { filter } from 'rxjs';
import { ThemeService } from '../../../core/theme/theme.service';

@Component({
  selector: 'app-navbar',
  standalone: true,
  imports: [RouterLink, RouterLinkActive],
  templateUrl: './navbar.html',
  styleUrl: './navbar.css',
  host: { '(keydown.escape)': 'closeMenu(true)', '(focusout)': 'onFocusOut($event)' },
})
export class Navbar {
  readonly theme = inject(ThemeService);
  readonly menuOpen = signal(false);
  private readonly injector = inject(Injector);
  private readonly host = inject<ElementRef<HTMLElement>>(ElementRef);
  private readonly navigation = viewChild<ElementRef<HTMLElement>>('navigation');
  private readonly menuButton = viewChild<ElementRef<HTMLButtonElement>>('menuButton');
  readonly links = [
    { path: '/', label: 'Inicio' }, { path: '/conciliar', label: 'Conciliar' },
    { path: '/demo', label: 'Demo' }, { path: '/acerca-de', label: 'Acerca de' },
  ];

  constructor() {
    inject(Router).events.pipe(filter(event => event instanceof NavigationEnd), takeUntilDestroyed())
      .subscribe(() => this.closeMenu(false));
  }

  toggleMenu(): void {
    if (this.menuOpen()) this.closeMenu(true);
    else {
      this.menuOpen.set(true);
      afterNextRender(() => {
        if (this.menuOpen()) this.navigation()?.nativeElement.querySelector('a')?.focus();
      }, { injector: this.injector });
    }
  }

  onFocusOut(event: FocusEvent): void {
    if (this.menuOpen() && event.relatedTarget instanceof Node && !this.host.nativeElement.contains(event.relatedTarget)) {
      this.closeMenu(false);
    }
  }

  closeMenu(restoreFocus: boolean): void {
    if (!this.menuOpen()) return;
    this.menuOpen.set(false);
    if (restoreFocus) this.menuButton()?.nativeElement.focus();
  }
}
