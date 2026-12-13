import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCheckboxModule } from '@angular/material/checkbox';
import { MatDialog } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatSelectModule } from '@angular/material/select';
import { MatSnackBar, MatSnackBarModule } from '@angular/material/snack-bar';
import { Router, RouterLink } from '@angular/router';
import { forkJoin } from 'rxjs';
import { apiErrorMessage } from '../../core/api-error';
import { seesAllOffices } from '../../core/capabilities';
import { AuthSession } from '../../core/auth/auth-session.service';
import { formatMoney, toApiAmount } from '../../core/format';
import { AMORTIZATION_METHOD_LABELS } from '../../core/labels';
import { CopAmountDirective } from '../../core/ui/cop-amount.directive';
import { PolicyReturnChoice, PolicyReturnDialog } from '../../core/ui/policy-return-dialog';
import { AmortizationMethod, Client, Office } from '../../core/models/models';
import { ClientsApi } from '../clients/clients-api.service';
import { OfficesApi } from '../../core/offices-api.service';
import { CreditsApi } from './credits-api.service';

@Component({
  selector: 'app-credit-create',
  imports: [
    RouterLink,
    ReactiveFormsModule,
    MatButtonModule,
    MatCheckboxModule,
    MatFormFieldModule,
    MatInputModule,
    MatSelectModule,
    MatProgressSpinnerModule,
    MatSnackBarModule,
    CopAmountDirective,
  ],
  templateUrl: './credit-create.html',
  styleUrl: './credit-create.scss',
})
export class CreditCreate implements OnInit {
  private readonly creditsApi = inject(CreditsApi);
  private readonly clientsApi = inject(ClientsApi);
  private readonly officesApi = inject(OfficesApi);
  private readonly router = inject(Router);
  private readonly session = inject(AuthSession);
  private readonly dialog = inject(MatDialog);
  private readonly snackBar = inject(MatSnackBar);
  private readonly formBuilder = inject(FormBuilder);

  readonly clients = signal<Client[]>([]);
  readonly offices = signal<Office[]>([]);
  readonly loading = signal(true);
  readonly submitting = signal(false);
  readonly loadError = signal<string | null>(null);
  readonly submitError = signal<string | null>(null);
  readonly formatMoney = formatMoney;
  readonly amortizationMethods: AmortizationMethod[] = ['FRENCH', 'GERMAN', 'AMERICAN'];
  readonly amortizationMethodLabels = AMORTIZATION_METHOD_LABELS;

  readonly form = this.formBuilder.group({
    clientId: this.formBuilder.control<number | null>(null, [Validators.required]),
    requestedAmount: this.formBuilder.control<number | null>(null, [
      Validators.required,
      Validators.min(0.01),
    ]),
    termMonths: this.formBuilder.control<number | null>(null, [
      Validators.required,
      Validators.min(1),
      Validators.max(120),
    ]),
    amortizationMethod: this.formBuilder.control<AmortizationMethod | null>(null),
    monthlyIncome: this.formBuilder.control<number | null>(null, [
      Validators.required,
      Validators.min(0.01),
    ]),
    otherMonthlyObligations: this.formBuilder.control<number | null>(0, [
      Validators.required,
      Validators.min(0),
    ]),
    incomeProofReference: this.formBuilder.control<string>('', [
      Validators.required,
      Validators.maxLength(255),
    ]),
    pep: this.formBuilder.control<boolean>(false),
    foreignTaxResident: this.formBuilder.control<boolean>(false),
    useCoDebtor: this.formBuilder.control<boolean>(false),
    coDebtorFullName: this.formBuilder.control<string>('', [Validators.maxLength(150)]),
    coDebtorDocumentNumber: this.formBuilder.control<string>('', [Validators.maxLength(50)]),
    coDebtorMonthlyIncome: this.formBuilder.control<number | null>(null, [Validators.min(0.01)]),
    coDebtorOtherMonthlyObligations: this.formBuilder.control<number | null>(0, [
      Validators.min(0),
    ]),
    coDebtorIncomeProofReference: this.formBuilder.control<string>('', [Validators.maxLength(255)]),
    coDebtorConsent: this.formBuilder.control<boolean>(false),
    coDebtorPep: this.formBuilder.control<boolean>(false),
    coDebtorForeignTaxResident: this.formBuilder.control<boolean>(false),
  });

  private readonly clientId = toSignal(this.form.controls.clientId.valueChanges, {
    initialValue: null,
  });
  private readonly amount = toSignal(this.form.controls.requestedAmount.valueChanges, {
    initialValue: null,
  });

  readonly selectedClient = computed(
    () => this.clients().find((client) => client.id === this.clientId()) ?? null,
  );
  readonly selectedOffice = computed(() => {
    const client = this.selectedClient();
    return client ? (this.offices().find((office) => office.id === client.officeId) ?? null) : null;
  });
  readonly amountPreview = computed(() => formatMoney(this.amount()));

  ngOnInit(): void {
    this.form.controls.useCoDebtor.valueChanges.subscribe((useCoDebtor) => {
      this.syncCoDebtorValidators(useCoDebtor ?? false);
    });
    this.load();
  }

  load(): void {
    this.loading.set(true);
    this.loadError.set(null);
    forkJoin({
      clients: this.clientsApi.list(),
      offices: this.officesApi.list(),
    }).subscribe({
      next: ({ clients, offices }) => {
        this.offices.set(offices);
        this.clients.set(this.clientsOfUserOffice(clients, offices));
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
    if (
      values.clientId === null ||
      values.requestedAmount === null ||
      values.termMonths === null ||
      values.monthlyIncome === null ||
      values.otherMonthlyObligations === null
    ) {
      return;
    }
    if (
      values.useCoDebtor &&
      (values.coDebtorMonthlyIncome === null || values.coDebtorOtherMonthlyObligations === null)
    ) {
      this.form.markAllAsTouched();
      return;
    }

    this.submitting.set(true);
    this.creditsApi
      .create({
        clientId: values.clientId,
        requestedAmount: toApiAmount(values.requestedAmount),
        termMonths: values.termMonths,
        amortizationMethod: values.amortizationMethod,
        monthlyIncome: toApiAmount(values.monthlyIncome),
        otherMonthlyObligations: toApiAmount(values.otherMonthlyObligations),
        incomeProofReference: (values.incomeProofReference ?? '').trim(),
        pep: values.pep ?? false,
        foreignTaxResident: values.foreignTaxResident ?? false,
        coDebtor: values.useCoDebtor
          ? {
              fullName: (values.coDebtorFullName ?? '').trim(),
              documentNumber: (values.coDebtorDocumentNumber ?? '').trim(),
              monthlyIncome: toApiAmount(values.coDebtorMonthlyIncome ?? 0),
              otherMonthlyObligations: toApiAmount(values.coDebtorOtherMonthlyObligations ?? 0),
              incomeProofReference: (values.coDebtorIncomeProofReference ?? '').trim(),
              consent: values.coDebtorConsent ?? false,
              pep: values.coDebtorPep ?? false,
              foreignTaxResident: values.coDebtorForeignTaxResident ?? false,
            }
          : null,
      })
      .subscribe({
        next: (credit) => {
          this.submitting.set(false);
          if (credit.status === 'RETURNED_FOR_CORRECTION') {
            this.dialog
              .open(PolicyReturnDialog, { data: credit, width: '560px', maxWidth: '94vw', disableClose: true })
              .afterClosed()
              .subscribe((choice: PolicyReturnChoice | undefined) => {
                void this.router.navigate(choice === 'detail' ? ['/credits', credit.id] : ['/credits']);
              });
            return;
          }
          this.snackBar.open('Solicitud creada y evaluada.', 'Cerrar', {
            duration: 4000,
          });
          void this.router.navigate(['/credits', credit.id]);
        },
        error: (error: unknown) => {
          this.submitting.set(false);
          this.submitError.set(apiErrorMessage(error));
        },
      });
  }

  /** Un asesor de sucursal solo puede crear solicitudes para clientes de su oficina. */
  private clientsOfUserOffice(clients: Client[], offices: Office[]): Client[] {
    const session = this.session.session();
    if (!session || seesAllOffices(session.role)) {
      return clients;
    }
    const office = offices.find((item) => item.code === session.officeCode);
    return office ? clients.filter((client) => client.officeId === office.id) : [];
  }

  private syncCoDebtorValidators(useCoDebtor: boolean): void {
    const required = useCoDebtor ? [Validators.required] : [];
    this.form.controls.coDebtorFullName.setValidators([...required, Validators.maxLength(150)]);
    this.form.controls.coDebtorDocumentNumber.setValidators([
      ...required,
      Validators.maxLength(50),
    ]);
    this.form.controls.coDebtorMonthlyIncome.setValidators([...required, Validators.min(0.01)]);
    this.form.controls.coDebtorOtherMonthlyObligations.setValidators([
      ...required,
      Validators.min(0),
    ]);
    this.form.controls.coDebtorIncomeProofReference.setValidators([
      ...required,
      Validators.maxLength(255),
    ]);
    this.form.controls.coDebtorConsent.setValidators(useCoDebtor ? [Validators.requiredTrue] : []);
    [
      this.form.controls.coDebtorFullName,
      this.form.controls.coDebtorDocumentNumber,
      this.form.controls.coDebtorMonthlyIncome,
      this.form.controls.coDebtorOtherMonthlyObligations,
      this.form.controls.coDebtorIncomeProofReference,
      this.form.controls.coDebtorConsent,
    ].forEach((control) => control.updateValueAndValidity());
  }
}
