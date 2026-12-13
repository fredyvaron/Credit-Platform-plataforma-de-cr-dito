import { Component, inject } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { Credit } from '../models/models';

/** Separa los mensajes de reglas que credits-service une con " | ". */
export function policyReturnMessages(reason: string | null | undefined): string[] {
  return (reason ?? '')
    .split(' | ')
    .map((message) => message.trim())
    .filter((message, index, all) => message.length > 0 && all.indexOf(message) === index);
}

export type PolicyReturnChoice = 'detail' | 'list';

/** Se muestra al crear o reenviar una solicitud que la política devolvió para corrección. */
@Component({
  selector: 'app-policy-return-dialog',
  imports: [MatDialogModule, MatButtonModule],
  template: `
    <h2 mat-dialog-title>La solicitud #{{ credit.id }} no pasó las reglas de la política</h2>
    <mat-dialog-content>
      <p>
        La solicitud quedó <strong>devuelta para corrección</strong>. No fue rechazada: corrija los
        datos y reenvíela a evaluación.
      </p>
      <h3>Motivos</h3>
      <ul class="reasons">
        @for (message of messages; track message) {
          <li>{{ message }}</li>
        } @empty {
          <li>La solicitud incumple reglas de la política de riesgo.</li>
        }
      </ul>
      <p class="muted">
        Si el dato errado es la fecha de nacimiento o el tipo de cliente, solicite la corrección al
        gerente de riesgo; luego reenvíe la solicitud desde su detalle con “Corregir y reenviar”.
      </p>
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-button type="button" (click)="dialog.close('list')">Ir a solicitudes</button>
      <button mat-flat-button type="button" (click)="dialog.close('detail')">Ver solicitud</button>
    </mat-dialog-actions>
  `,
  styles: `
    .reasons {
      padding-left: 18px;
      display: grid;
      gap: 8px;
      font-weight: 500;
    }
    .muted {
      color: var(--ink-muted);
    }
  `,
})
export class PolicyReturnDialog {
  readonly credit = inject<Credit>(MAT_DIALOG_DATA);
  readonly dialog = inject(MatDialogRef<PolicyReturnDialog, PolicyReturnChoice>);
  readonly messages = policyReturnMessages(this.credit.riskReturnReason);
}
