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
import { birthDateValidator, todayIso } from '../../core/birth-date';
import { AuthSession } from '../../core/auth/auth-session.service';
import { can } from '../../core/capabilities';
import { RISK_LEVEL_LABELS } from '../../core/labels';
import {
  Client,
  ClientIdentityAudit,
  ClientOfficeAudit,
  ClientSegment,
  ClientSegmentAuditEvent,
  ClientType,
  Office,
} from '../../core/models/models';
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
  readonly identityAudits = signal<ClientIdentityAudit[]>([]);
  readonly savingIdentity = signal(false);
  readonly officeAudits = signal<ClientOfficeAudit[]>([]);
  readonly savingOffice = signal(false);
  readonly offices = signal<Office[]>([]);
  readonly loading = signal(true);
  readonly error = signal<string | null>(null);
  readonly savingContact = signal(false);
  readonly savingBirthDate = signal(false);
  readonly maxBirthDate = todayIso();
  readonly birthDateControl = this.formBuilder.nonNullable.control('', [
    Validators.required,
    birthDateValidator,
  ]);
  readonly savingSegment = signal(false);
  readonly editingContact = signal(false);
  readonly formError = signal<string | null>(null);
  readonly riskLevelLabels = RISK_LEVEL_LABELS;
  readonly segments: ClientSegment[] = ['STANDARD', 'PREMIUM', 'VIP'];
  readonly canEditContact = computed(() => can(this.auth.role(), 'clients:contactWrite'));
  readonly canEditSegment = computed(() => can(this.auth.role(), 'clients:segmentWrite'));
  readonly canReadSegmentAudit = computed(() => can(this.auth.role(), 'clients:segmentAuditRead'));
  readonly canEditIdentity = computed(() => can(this.auth.role(), 'clients:identityWrite'));
  readonly canReadIdentityAudit = computed(() => can(this.auth.role(), 'clients:identityAuditRead'));
  readonly canChangeOffice = computed(() => can(this.auth.role(), 'clients:officeWrite'));
  readonly officeForm = this.formBuilder.nonNullable.group({
    officeId: this.formBuilder.control<number | null>(null, Validators.required),
    reason: ['', [Validators.required, Validators.pattern(/\S/), Validators.maxLength(1000)]],
  });
  readonly identityForm = this.formBuilder.nonNullable.group({
    clientType: this.formBuilder.nonNullable.control<ClientType>('PERSONA_NATURAL', Validators.required),
    birthDate: ['', [birthDateValidator]],
    reason: ['', [Validators.required, Validators.pattern(/\S/), Validators.maxLength(1000)]],
  });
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

  constructor() {
    // Una persona jurídica no tiene fecha de nacimiento; una natural la requiere.
    this.identityForm.controls.clientType.valueChanges.subscribe((type) => this.applyIdentityType(type));
  }

  ngOnInit(): void {
    this.load();
  }

  private applyIdentityType(type: ClientType): void {
    const birthDate = this.identityForm.controls.birthDate;
    if (type === 'PERSONA_JURIDICA') {
      birthDate.setValue('');
      birthDate.disable();
    } else {
      birthDate.enable();
      birthDate.setValidators([Validators.required, birthDateValidator]);
      birthDate.updateValueAndValidity();
    }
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
        this.identityForm.patchValue({
          clientType: client.clientType ?? 'PERSONA_NATURAL',
          birthDate: client.birthDate ?? '',
        });
        this.loading.set(false);
        if (this.canReadSegmentAudit()) {
          this.loadSegmentHistory(client.id);
        }
        if (this.canReadIdentityAudit()) {
          this.loadIdentityHistory(client.id);
          this.loadOfficeHistory(client.id);
        }
      },
      error: (error: unknown) => {
        this.error.set(apiErrorMessage(error));
        this.loading.set(false);
      },
    });
  }

  saveBirthDate(): void {
    const client = this.client();
    if (!client || this.birthDateControl.invalid) {
      this.birthDateControl.markAsTouched();
      return;
    }
    this.savingBirthDate.set(true);
    this.formError.set(null);
    this.clientsApi.registerBirthDate(client.id, this.birthDateControl.value).subscribe({
      next: (updated) => {
        this.client.set(updated);
        this.savingBirthDate.set(false);
        this.snackBar.open('Fecha de nacimiento registrada.', 'Cerrar', { duration: 3500 });
      },
      error: (error: unknown) => {
        this.savingBirthDate.set(false);
        this.formError.set(apiErrorMessage(error));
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

  saveIdentity(): void {
    const client = this.client();
    if (!client || this.identityForm.invalid) {
      this.identityForm.markAllAsTouched();
      return;
    }
    const values = this.identityForm.getRawValue();
    this.savingIdentity.set(true);
    this.formError.set(null);
    this.clientsApi
      .correctIdentity(client.id, {
        clientType: values.clientType,
        birthDate: values.clientType === 'PERSONA_JURIDICA' ? null : values.birthDate || null,
        reason: values.reason.trim(),
      })
      .subscribe({
        next: (updated) => {
          this.client.set(updated);
          this.savingIdentity.set(false);
          this.identityForm.controls.reason.reset('');
          this.loadIdentityHistory(updated.id);
          this.snackBar.open('Identidad corregida y auditada.', 'Cerrar', { duration: 3500 });
        },
        error: (error: unknown) => {
          this.savingIdentity.set(false);
          this.formError.set(apiErrorMessage(error));
        },
      });
  }

  officeName(id: number | null): string {
    if (id === null) {
      return 'Sin oficina';
    }
    const office = this.offices().find((item) => item.id === id);
    return office ? `${office.code} · ${office.name}` : `Oficina ${id}`;
  }

  saveOffice(): void {
    const client = this.client();
    const values = this.officeForm.getRawValue();
    if (!client || this.officeForm.invalid || values.officeId === null) {
      this.officeForm.markAllAsTouched();
      return;
    }
    this.savingOffice.set(true);
    this.formError.set(null);
    this.clientsApi.changeOffice(client.id, values.officeId, values.reason.trim()).subscribe({
      next: (updated) => {
        this.client.set(updated);
        this.savingOffice.set(false);
        this.officeForm.reset({ officeId: null, reason: '' });
        this.loadOfficeHistory(updated.id);
        this.snackBar.open(
          'Cliente trasladado. Las solicitudes existentes conservan su oficina.',
          'Cerrar',
          { duration: 4500 },
        );
      },
      error: (error: unknown) => {
        this.savingOffice.set(false);
        this.formError.set(apiErrorMessage(error));
      },
    });
  }

  private loadOfficeHistory(clientId: number): void {
    this.clientsApi.officeHistory(clientId).subscribe({
      next: (audits) => this.officeAudits.set(audits),
      error: (error: unknown) => this.formError.set(apiErrorMessage(error)),
    });
  }

  private loadIdentityHistory(clientId: number): void {
    this.clientsApi.identityHistory(clientId).subscribe({
      next: (audits) => this.identityAudits.set(audits),
      error: (error: unknown) => this.formError.set(apiErrorMessage(error)),
    });
  }

  private loadSegmentHistory(clientId: number): void {
    this.clientsApi.segmentHistory(clientId).subscribe({
      next: (audits) => this.segmentAudits.set(audits),
      error: (error: unknown) => this.formError.set(apiErrorMessage(error)),
    });
  }
}
