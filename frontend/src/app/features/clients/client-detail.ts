import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatSelectModule } from '@angular/material/select';
import { MatSnackBar, MatSnackBarModule } from '@angular/material/snack-bar';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { forkJoin } from 'rxjs';
import { apiErrorMessage } from '../../core/api-error';
import { AuthSession } from '../../core/auth/auth-session.service';
import { can } from '../../core/capabilities';
import { RISK_LEVEL_LABELS } from '../../core/labels';
import { Client, ClientSegment, ClientSegmentAuditEvent, Office } from '../../core/models/models';
import { OfficesApi } from '../../core/offices-api.service';
import { ClientsApi } from './clients-api.service';

@Component({
  selector: 'app-client-detail',
  imports: [
    RouterLink,
    DatePipe,
    ReactiveFormsModule,
    MatButtonModule,
    MatFormFieldModule,
    MatInputModule,
    MatProgressSpinnerModule,
    MatSelectModule,
    MatSnackBarModule,
  ],
  templateUrl: './client-detail.html',
  styleUrl: './client-detail.scss',
})
export class ClientDetail implements OnInit {
  private readonly clientsApi = inject(ClientsApi);
  private readonly officesApi = inject(OfficesApi);
  private readonly route = inject(ActivatedRoute);
  private readonly formBuilder = inject(FormBuilder);
  private readonly snackBar = inject(MatSnackBar);
  readonly auth = inject(AuthSession);

  private readonly id = Number(this.route.snapshot.paramMap.get('id'));
  readonly client = signal<Client | null>(null);
  readonly segmentAudits = signal<ClientSegmentAuditEvent[]>([]);
  readonly offices = signal<Office[]>([]);
  readonly loading = signal(true);
  readonly error = signal<string | null>(null);
  readonly savingContact = signal(false);
  readonly savingSegment = signal(false);
  readonly editingContact = signal(false);
  readonly formError = signal<string | null>(null);
  readonly riskLevelLabels = RISK_LEVEL_LABELS;
  readonly segments: ClientSegment[] = ['STANDARD', 'PREMIUM', 'VIP'];
  readonly canEditContact = computed(() => can(this.auth.role(), 'clients:contactWrite'));
  readonly canEditSegment = computed(() => can(this.auth.role(), 'clients:segmentWrite'));
  readonly canReadSegmentAudit = computed(() => can(this.auth.role(), 'clients:segmentAuditRead'));
  readonly contactForm = this.formBuilder.nonNullable.group({
    email: ['', [Validators.email, Validators.maxLength(255)]],
    phone: ['', [Validators.maxLength(30)]],
  });
  readonly segmentForm = this.formBuilder.nonNullable.group({
    segment: this.formBuilder.nonNullable.control<ClientSegment>('STANDARD', Validators.required),
    reason: ['', [Validators.required, Validators.maxLength(1000)]],
  });
  readonly office = computed(() => {
    const client = this.client();
    return client ? (this.offices().find((office) => office.id === client.officeId) ?? null) : null;
  });

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    this.loading.set(true);
    this.error.set(null);
    forkJoin({
      client: this.clientsApi.get(this.id),
      offices: this.officesApi.list(),
    }).subscribe({
      next: ({ client, offices }) => {
        this.client.set(client);
        this.offices.set(offices);
        this.contactForm.patchValue({ email: client.email, phone: client.phone });
        this.segmentForm.controls.segment.setValue(
          this.segments.includes(client.segment as ClientSegment)
            ? (client.segment as ClientSegment)
            : 'STANDARD',
        );
        this.loading.set(false);
        if (this.canReadSegmentAudit()) {
          this.loadSegmentHistory(client.id);
        }
      },
      error: (error: unknown) => {
        this.error.set(apiErrorMessage(error));
        this.loading.set(false);
      },
    });
  }

  saveContact(): void {
    const client = this.client();
    if (!client || this.contactForm.invalid) {
      this.contactForm.markAllAsTouched();
      return;
    }
    this.savingContact.set(true);
    this.formError.set(null);
    this.clientsApi.updateContact(client.id, this.contactForm.getRawValue()).subscribe({
      next: (updated) => {
        this.client.set(updated);
        this.savingContact.set(false);
        this.editingContact.set(false);
        this.snackBar.open('Datos de contacto actualizados.', 'Cerrar', { duration: 3500 });
      },
      error: (error: unknown) => {
        this.savingContact.set(false);
        this.formError.set(apiErrorMessage(error));
      },
    });
  }

  saveSegment(): void {
    const client = this.client();
    if (!client || this.segmentForm.invalid) {
      this.segmentForm.markAllAsTouched();
      return;
    }
    this.savingSegment.set(true);
    this.formError.set(null);
    this.clientsApi.updateSegment(client.id, this.segmentForm.getRawValue()).subscribe({
      next: (updated) => {
        this.client.set(updated);
        this.savingSegment.set(false);
        this.segmentForm.controls.reason.reset('');
        this.loadSegmentHistory(updated.id);
        this.snackBar.open('Segmento actualizado y auditado.', 'Cerrar', { duration: 3500 });
      },
      error: (error: unknown) => {
        this.savingSegment.set(false);
        this.formError.set(apiErrorMessage(error));
      },
    });
  }

  private loadSegmentHistory(clientId: number): void {
    this.clientsApi.segmentHistory(clientId).subscribe({
      next: (audits) => this.segmentAudits.set(audits),
      error: (error: unknown) => this.formError.set(apiErrorMessage(error)),
    });
  }
}
