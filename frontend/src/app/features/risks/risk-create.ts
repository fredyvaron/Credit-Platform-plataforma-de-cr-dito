import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatSelectModule } from '@angular/material/select';
import { MatSnackBar, MatSnackBarModule } from '@angular/material/snack-bar';
import { Router, RouterLink } from '@angular/router';
import { apiErrorMessage } from '../../core/api-error';
import { AuthSession } from '../../core/auth/auth-session.service';
import { formatMoney } from '../../core/format';
import { CREDIT_STATUS_LABELS } from '../../core/labels';
import { Credit } from '../../core/models/models';
import { CreditsApi } from '../credits/credits-api.service';
import { RisksApi } from './risks-api.service';

@Component({
  selector: 'app-risk-create',
  imports: [
    RouterLink,
    ReactiveFormsModule,
    MatButtonModule,
    MatFormFieldModule,
    MatInputModule,
    MatSelectModule,
    MatProgressSpinnerModule,
    MatSnackBarModule,
  ],
  templateUrl: './risk-create.html',
  styleUrl: './risk-create.scss',
})
export class RiskCreate implements OnInit {
  private readonly risksApi = inject(RisksApi);
  private readonly creditsApi = inject(CreditsApi);
  private readonly router = inject(Router);
  private readonly snackBar = inject(MatSnackBar);
  private readonly formBuilder = inject(FormBuilder);
  readonly auth = inject(AuthSession);

  readonly credits = signal<Credit[]>([]);
  readonly loading = signal(true);
  readonly submitting = signal(false);
  readonly loadError = signal<string | null>(null);
  readonly submitError = signal<string | null>(null);
  readonly statusLabels = CREDIT_STATUS_LABELS;
  readonly formatMoney = formatMoney;
  readonly results = [
    ['APPROVED', 'Aprobar por riesgo'],
    ['MANUAL_REVIEW', 'Enviar a revisión manual'],
    ['REJECTED', 'Rechazar por riesgo'],
  ] as const;

  readonly form = this.formBuilder.group({
    creditRequestId: this.formBuilder.control<number | null>(null, [Validators.required]),
    score: this.formBuilder.control<number | null>(null, [
      Validators.required,
      Validators.min(0),
      Validators.max(100),
    ]),
    result: this.formBuilder.nonNullable.control<'APPROVED' | 'MANUAL_REVIEW' | 'REJECTED'>(
      'MANUAL_REVIEW',
      [Validators.required],
    ),
  });

  private readonly creditId = toSignal(this.form.controls.creditRequestId.valueChanges, {
    initialValue: null,
  });
  readonly selectedCredit = computed(
    () => this.credits().find((credit) => credit.id === this.creditId()) ?? null,
  );

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    this.loading.set(true);
    this.loadError.set(null);
    this.creditsApi.list().subscribe({
      next: (credits) => {
        this.credits.set([...credits].sort((left, right) => right.id - left.id));
        this.loading.set(false);
      },
      error: (error: unknown) => {
        this.loadError.set(apiErrorMessage(error));
        this.loading.set(false);
      },
    });
  }

  submit(): void {
    this.submitError.set(null);
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    const values = this.form.getRawValue();
    if (values.creditRequestId === null || values.score === null) {
      return;
    }
    const session = this.auth.requireSession();
    this.submitting.set(true);
    this.risksApi
      .createManual({
        creditRequestId: values.creditRequestId,
        score: values.score,
        result: values.result,
        analystName: session.username,
      })
      .subscribe({
        next: () => {
          this.submitting.set(false);
          this.snackBar.open('Evaluación manual registrada.', 'Cerrar', {
            duration: 4000,
          });
          void this.router.navigate(['/risks']);
        },
        error: (error: unknown) => {
          this.submitting.set(false);
          this.submitError.set(apiErrorMessage(error));
        },
      });
  }
}
