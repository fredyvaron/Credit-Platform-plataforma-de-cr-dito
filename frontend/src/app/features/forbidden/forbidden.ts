import { Component } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { RouterLink } from '@angular/router';

@Component({
  selector: 'app-forbidden',
  imports: [RouterLink, MatButtonModule],
  template: `
    <section class="page">
      <div class="panel forbidden">
        <span class="code">403</span>
        <h1>Acceso denegado</h1>
        <p>
          Su rol no tiene permiso para abrir esta sección o realizar esta operación. La autorización
          definitiva se valida nuevamente en el backend.
        </p>
        <div class="button-row">
          <a mat-flat-button color="primary" routerLink="/credits">Ir a solicitudes</a>
          <a mat-stroked-button routerLink="/">Volver al inicio</a>
        </div>
      </div>
    </section>
  `,
  styles: `
    .forbidden {
      max-width: 680px;
      margin: 6vh auto 0;
      text-align: center;
    }

    .code {
      color: var(--accent-strong);
      font-size: 0.8rem;
      font-weight: 800;
      letter-spacing: 0.16em;
    }

    .forbidden h1 {
      margin: 8px 0 12px;
      font-size: clamp(1.8rem, 4vw, 2.6rem);
      letter-spacing: -0.04em;
    }

    .forbidden p {
      margin: 0 auto 22px;
      color: var(--ink-muted);
      line-height: 1.6;
    }

    .button-row {
      justify-content: center;
    }
  `,
})
export class Forbidden {}
