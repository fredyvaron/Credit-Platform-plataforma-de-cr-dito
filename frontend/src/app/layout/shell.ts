import { BreakpointObserver } from '@angular/cdk/layout';
import { Component, computed, inject, viewChild } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { MatButtonModule } from '@angular/material/button';
import { MatSidenav, MatSidenavModule } from '@angular/material/sidenav';
import { MatToolbarModule } from '@angular/material/toolbar';
import { Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { map } from 'rxjs';
import { AuthSession } from '../core/auth/auth-session.service';
import { can } from '../core/capabilities';
import { ROLE_LABELS } from '../core/labels';

@Component({
  selector: 'app-shell',
  imports: [
    RouterOutlet,
    RouterLink,
    RouterLinkActive,
    MatSidenavModule,
    MatToolbarModule,
    MatButtonModule,
  ],
  templateUrl: './shell.html',
  styleUrl: './shell.scss',
})
export class Shell {
  readonly auth = inject(AuthSession);
  private readonly router = inject(Router);
  private readonly breakpoint = inject(BreakpointObserver);
  private readonly drawer = viewChild.required<MatSidenav>('drawer');

  readonly isMobile = toSignal(
    this.breakpoint.observe('(max-width: 900px)').pipe(map((result) => result.matches)),
    { initialValue: false },
  );
  readonly session = this.auth.session;
  readonly roleLabel = computed(() => {
    const role = this.session()?.role;
    return role ? ROLE_LABELS[role] : '';
  });

  private readonly allNavItems = [
    { path: '/credits', label: 'Solicitudes' },
    { path: '/clients', label: 'Clientes' },
    { path: '/risks', label: 'Riesgos' },
    { path: '/policies', label: 'Políticas' },
    { path: '/organization', label: 'Datos de la entidad' },
    { path: '/employees', label: 'Empleados' },
  ] as const;
  readonly navItems = computed(() => {
    const role = this.session()?.role;
    return this.allNavItems.filter((item) => {
      if (item.path === '/credits') {
        return can(role, 'credits:read');
      }
      if (item.path === '/clients') {
        return can(role, 'clients:read');
      }
      if (item.path === '/risks') {
        return can(role, 'risks:read');
      }
      if (item.path === '/policies') {
        return can(role, 'policies:read');
      }
      if (item.path === '/organization') {
        return can(role, 'organization:write');
      }
      return true;
    });
  });

  closeIfMobile(): void {
    if (this.isMobile()) {
      this.drawer().close();
    }
  }

  logout(): void {
    this.auth.logout();
    void this.router.navigate(['/login']);
  }
}
