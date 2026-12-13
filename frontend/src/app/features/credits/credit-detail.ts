import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog, MatDialogModule } from '@angular/material/dialog';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatSnackBar, MatSnackBarModule } from '@angular/material/snack-bar';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { Observable, catchError, firstValueFrom, map, of, switchMap } from 'rxjs';
import { apiErrorMessage } from '../../core/api-error';
import { AuthSession } from '../../core/auth/auth-session.service';
import { OfficesApi } from '../../core/offices-api.service';
import {
  approvalNeedsOverrideReason,
  canApprove,
  canDisburse,
  canManageCoDebtor,
  canReject,
  canResubmitRisk,
  canRetryRisk,
  canReviewCreditCompliance,
  can,
  hasRiskEvaluationDetail,
} from '../../core/capabilities';
import { ConfirmDialog, ConfirmDialogData } from '../../core/ui/confirm-dialog';
import { OverrideDialog, OverrideDialogData } from '../../core/ui/override-dialog';
import { CoDebtorDialog } from '../../core/ui/co-debtor-dialog';
import { ComplianceReviewDialog } from '../../core/ui/compliance-review-dialog';
import { RejectCreditDialog } from '../../core/ui/reject-credit-dialog';
import { CorrectCreditDialog } from '../../core/ui/correct-credit-dialog';
import { StageEvaluationsDialog } from '../../core/ui/stage-evaluations-dialog';
import { RiskEvaluationDialog } from '../../core/ui/risk-evaluation-dialog';
import { formatCalendarDate, formatDate, formatMoney } from '../../core/format';
import {
  AMORTIZATION_METHOD_LABELS,
  COMPLIANCE_STATUS_LABELS,
  CREDIT_STATUS_LABELS,
  FINANCIAL_DECISION_LABELS,
  REQUIRED_ROLE_LABELS,
  RISK_LEVEL_LABELS,
  RISK_RESULT_LABELS,
} from '../../core/labels';
import {
  BankAccountType,
  Client,
  Credit,
  CreditDocument,
  CreditDocumentType,
  CoDebtorRequest,
  ComplianceReviewRequest,
  CorrectCreditRequest,
  DisbursementRequest,
} from '../../core/models/models';
import { ReceiptService } from '../receipt/receipt';
import { ClientsApi } from '../clients/clients-api.service';
import { CreditsApi } from './credits-api.service';

@Component({
  selector: 'app-credit-detail',
  imports: [
    RouterLink,
    MatButtonModule,
    MatDialogModule,
    MatProgressSpinnerModule,
    MatSnackBarModule,
  ],
  templateUrl: './credit-detail.html',
  styleUrl: './credit-detail.scss',
})
export class CreditDetail implements OnInit {
  private readonly creditsApi = inject(CreditsApi);
  private readonly clientsApi = inject(ClientsApi);
  private readonly officesApi = inject(OfficesApi);
  private readonly dialog = inject(MatDialog);
  private readonly snackBar = inject(MatSnackBar);
  private readonly receipt = inject(ReceiptService);
  private readonly route = inject(ActivatedRoute);
  readonly auth = inject(AuthSession);

  private readonly id = Number(this.route.snapshot.paramMap.get('id'));
  readonly credit = signal<Credit | null>(null);
  readonly clientName = signal('');
  readonly client = signal<Client | null>(null);
  readonly loading = signal(true);
  readonly error = signal<string | null>(null);
  readonly actionError = signal<string | null>(null);
  readonly busy = signal(false);
  readonly downloading = signal(false);
  readonly documents = signal<CreditDocument[]>([]);
  readonly documentsLoading = signal(false);
  readonly documentError = signal<string | null>(null);
  readonly uploadingDocument = signal(false);
  readonly selectedFile = signal<File | null>(null);
  readonly documentType = signal<CreditDocumentType>('INCOME_PROOF');
  readonly bankName = signal('');
  readonly accountType = signal<BankAccountType | null>(null);
  readonly accountNumber = signal('');
  readonly transactionReference = signal('');
  readonly netAmount = signal('');
  readonly formatMoney = formatMoney;
  readonly formatDate = formatDate;
  readonly formatCalendarDate = formatCalendarDate;
  readonly canReadPolicies = computed(() => can(this.auth.role(), 'policies:read'));
  readonly amortizationMethodLabels = AMORTIZATION_METHOD_LABELS;
  readonly statusLabels = CREDIT_STATUS_LABELS;
  readonly riskLevelLabels = RISK_LEVEL_LABELS;
  readonly riskResultLabels = RISK_RESULT_LABELS;
  readonly requiredRoleLabels = REQUIRED_ROLE_LABELS;
  readonly financialDecisionLabels = FINANCIAL_DECISION_LABELS;
  readonly complianceStatusLabels = COMPLIANCE_STATUS_LABELS;

  readonly actions = computed(() => {
    const credit = this.credit();
    const session = this.auth.session();
    if (!credit || !session) {
      return {
        retry: false,
        approve: false,
        reject: false,
        disburse: false,
        override: false,
        approvalReceipt: false,
        disbursementReceipt: false,
        coDebtor: false,
        compliance: false,
        resubmit: false,
        evaluationDetail: false,
      };
    }
    return {
      retry: canRetryRisk(credit, session),
      approve: canApprove(credit, session),
      reject: canReject(credit, session),
      disburse: canDisburse(credit, session),
      override: approvalNeedsOverrideReason(credit, session),
      approvalReceipt: credit.status === 'APPROVED',
      disbursementReceipt: credit.status === 'DISBURSED',
      coDebtor: canManageCoDebtor(credit, session),
      compliance: canReviewCreditCompliance(credit, session),
      resubmit: canResubmitRisk(credit, session),
      evaluationDetail: hasRiskEvaluationDetail(credit),
    };
  });

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    this.loading.set(true);
    this.error.set(null);
    this.creditsApi
      .get(this.id)
      .pipe(
        switchMap((credit) =>
          this.clientsApi.get(credit.clientId).pipe(
            catchError(() => of(null)),
            map((client) => ({ credit, client })),
          ),
        ),
      )
      .subscribe({
        next: ({ credit, client }) => {
          this.credit.set(credit);
          this.client.set(client);
          this.clientName.set(client?.fullName ?? `Cliente ${credit.clientId}`);
          this.loading.set(false);
          this.loadDocuments();
        },
        error: (error: unknown) => {
          this.error.set(apiErrorMessage(error));
          this.loading.set(false);
        },
      });
  }

  approve(): void {
    const credit = this.credit();
    if (!credit || !this.actions().approve) {
      return;
    }
    if (this.actions().override) {
      const data: OverrideDialogData = {
        requiredRole:
          this.requiredRoleLabels[credit.requiredApprovalRole ?? ''] ??
          credit.requiredApprovalRole ??
          '—',
        requiredOffice: credit.officeCode,
      };
      this.dialog
        .open(OverrideDialog, { data, width: '520px', maxWidth: '94vw' })
        .afterClosed()
        .subscribe((reason: string | null) => {
          if (reason) {
            this.run(
              this.creditsApi.approve(credit.id, reason),
              'Solicitud aprobada con anulación auditada.',
            );
          }
        });
      return;
    }
    this.confirm(
      {
        title: 'Aprobar solicitud',
        message: `Se aprobará la solicitud #${credit.id} por ${this.formatMoney(
          credit.requestedAmount,
        )}.`,
        confirmLabel: 'Aprobar',
      },
      () => this.run(this.creditsApi.approve(credit.id, null), 'Solicitud aprobada.'),
    );
  }

  reject(): void {
    const credit = this.credit();
    if (!credit || !this.actions().reject) {
      return;
    }
    this.dialog
      .open(RejectCreditDialog, {
        data: { creditId: credit.id },
        width: '520px',
        maxWidth: '94vw',
      })
      .afterClosed()
      .subscribe((reason: string | null | undefined) => {
        if (reason) {
          this.run(this.creditsApi.reject(credit.id, reason), 'Solicitud rechazada.');
        }
      });
  }

  disburse(): void {
    const credit = this.credit();
    if (!credit || !this.actions().disburse) {
      return;
    }
    this.confirm(
      {
        title: 'Desembolsar solicitud',
        message: `Se marcará como desembolsada la solicitud #${credit.id} por ${this.formatMoney(
          credit.requestedAmount,
        )}.`,
        confirmLabel: 'Desembolsar',
      },
      () => {
        const amount = this.netAmount().trim();
        const parsedAmount = amount ? Number(amount) : null;
        if (parsedAmount !== null && (!Number.isFinite(parsedAmount) || parsedAmount <= 0)) {
          this.actionError.set('El monto neto debe ser mayor que cero.');
          return;
        }
        const request: DisbursementRequest = {
          bankName: this.bankName().trim() || null,
          accountType: this.accountType(),
          accountNumber: this.accountNumber().trim() || null,
          transactionReference: this.transactionReference().trim() || null,
          netAmount: parsedAmount,
        };
        this.run(
          this.creditsApi.disburse(credit.id, request),
          'Solicitud marcada como desembolsada.',
        );
        this.accountNumber.set('');
      },
    );
  }

  retry(): void {
    const credit = this.credit();
    if (!credit || !this.actions().retry) {
      return;
    }
    this.confirm(
      {
        title: 'Reintentar evaluación',
        message:
          'Se intentará nuevamente la evaluación de riesgo contra el backend. La operación puede fallar si el servicio sigue sin responder.',
        confirmLabel: 'Reintentar',
      },
      () => this.run(this.creditsApi.retryRisk(credit.id), 'Evaluación de riesgo reintentada.'),
    );
  }

  openStageEvaluations(): void {
    const credit = this.credit();
    if (!credit) {
      return;
    }
    this.busy.set(true);
    this.actionError.set(null);
    this.creditsApi.stageEvaluations(credit.id).subscribe({
      next: (evaluations) => {
        this.busy.set(false);
        this.dialog.open(StageEvaluationsDialog, { data: evaluations, width: '680px', maxWidth: '94vw' });
      },
      error: (error: unknown) => {
        this.busy.set(false);
        this.actionError.set(apiErrorMessage(error));
      },
    });
  }

  openEvaluationDetail(): void {
    const credit = this.credit();
    if (!credit || !this.actions().evaluationDetail) {
      return;
    }
    this.busy.set(true);
    this.actionError.set(null);
    this.creditsApi.riskEvaluation(credit.id).subscribe({
      next: (detail) => {
        this.busy.set(false);
        this.dialog.open(RiskEvaluationDialog, { data: detail, width: '640px', maxWidth: '94vw' });
      },
      error: (error: unknown) => {
        this.busy.set(false);
        this.actionError.set(apiErrorMessage(error));
      },
    });
  }

  openCorrectionDialog(): void {
    const credit = this.credit();
    if (!credit || !this.actions().resubmit) {
      return;
    }
    this.dialog
      .open(CorrectCreditDialog, { data: credit, width: '640px', maxWidth: '94vw' })
      .afterClosed()
      .subscribe((request: CorrectCreditRequest | null | undefined) => {
        if (request) {
          this.run(
            this.creditsApi.resubmitRisk(credit.id, request),
            'Solicitud corregida y reenviada a evaluación de riesgo.',
          );
        }
      });
  }

  openCoDebtorDialog(): void {
    const credit = this.credit();
    if (!credit || !this.actions().coDebtor) {
      return;
    }
    this.dialog
      .open(CoDebtorDialog, {
        data: { creditId: credit.id, applicantName: this.clientName() },
        width: '640px',
        maxWidth: '94vw',
      })
      .afterClosed()
      .subscribe((request: CoDebtorRequest | undefined) => {
        if (!request) {
          return;
        }
        this.run(
          this.creditsApi.addCoDebtor(credit.id, request),
          'Codeudor registrado y capacidad de pago reevaluada.',
        );
      });
  }

  openComplianceDialog(): void {
    const credit = this.credit();
    if (!credit || !this.actions().compliance) {
      return;
    }
    this.dialog
      .open(ComplianceReviewDialog, {
        data: {
          creditId: credit.id,
          applicantName: this.clientName(),
          hasCoDebtor: credit.coDebtor !== null,
        },
        width: '560px',
        maxWidth: '94vw',
      })
      .afterClosed()
      .subscribe((request: ComplianceReviewRequest | undefined) => {
        if (!request) {
          return;
        }
        this.run(
          this.creditsApi.reviewCompliance(credit.id, request),
          'Dictamen de cumplimiento registrado.',
        );
      });
  }

  async downloadApprovalReceipt(): Promise<void> {
    const credit = this.credit();
    const client = this.client();
    if (!credit || credit.status !== 'APPROVED') {
      return;
    }
    if (!client) {
      this.actionError.set('No se pudieron cargar los datos reales del cliente.');
      return;
    }
    this.downloading.set(true);
    this.actionError.set(null);
    try {
      const organization = await firstValueFrom(this.officesApi.profile());
      await this.receipt.downloadApproval(credit, client, organization);
      this.snackBar.open('Comprobante de aprobación generado.', 'Cerrar', { duration: 3500 });
    } catch (error) {
      this.actionError.set(apiErrorMessage(error));
    } finally {
      this.downloading.set(false);
    }
  }

  async downloadDisbursementReceipt(): Promise<void> {
    const credit = this.credit();
    const client = this.client();
    if (!credit || credit.status !== 'DISBURSED') {
      return;
    }
    if (!client) {
      this.actionError.set('No se pudieron cargar los datos reales del cliente.');
      return;
    }
    this.downloading.set(true);
    this.actionError.set(null);
    try {
      const organization = await firstValueFrom(this.officesApi.profile());
      await this.receipt.downloadDisbursement(credit, client, organization);
      this.snackBar.open('Comprobante de desembolso generado.', 'Cerrar', { duration: 3500 });
    } catch (error) {
      this.actionError.set(apiErrorMessage(error));
    } finally {
      this.downloading.set(false);
    }
  }

  statusClass(status: Credit['status']): string {
    return `status status--${status.toLowerCase()}`;
  }

  moneyOrMissing(value: number | null, missing = 'No registrado'): string {
    return value === null || value === undefined ? missing : this.formatMoney(value);
  }

  ratioOrMissing(value: number | null, missing = 'No calculado'): string {
    return value === null || value === undefined ? missing : `${value}%`;
  }

  riskLevelClass(): string {
    const level = this.credit()?.clientRiskLevel;
    return level ? `risk-${level.toLowerCase()}` : '';
  }

  setSelectedFile(event: Event): void {
    const input = event.target;
    if (!(input instanceof HTMLInputElement)) {
      return;
    }
    const file = input.files?.[0] ?? null;
    if (file && file.size > 5 * 1024 * 1024) {
      this.selectedFile.set(null);
      this.documentError.set('El archivo supera el límite de 5 MB.');
      input.value = '';
      return;
    }
    this.documentError.set(null);
    this.selectedFile.set(file);
    input.value = '';
  }

  setDocumentType(event: Event): void {
    const input = event.target;
    if (
      input instanceof HTMLSelectElement &&
      (input.value === 'INCOME_PROOF' || input.value === 'CO_DEBTOR_INCOME_PROOF')
    ) {
      this.documentType.set(input.value);
    }
  }

  setBankName(event: Event): void {
    const input = event.target;
    if (input instanceof HTMLInputElement) {
      this.bankName.set(input.value);
    }
  }

  setAccountNumber(event: Event): void {
    const input = event.target;
    if (input instanceof HTMLInputElement) {
      this.accountNumber.set(input.value);
    }
  }

  setTransactionReference(event: Event): void {
    const input = event.target;
    if (input instanceof HTMLInputElement) {
      this.transactionReference.set(input.value);
    }
  }

  setNetAmount(event: Event): void {
    const input = event.target;
    if (input instanceof HTMLInputElement) {
      this.netAmount.set(input.value);
    }
  }

  setAccountType(event: Event): void {
    const input = event.target;
    if (input instanceof HTMLSelectElement) {
      const value = input.value;
      this.accountType.set(
        value === 'SAVINGS' || value === 'CHECKING' || value === 'OTHER' ? value : null,
      );
    }
  }

  uploadDocument(): void {
    const credit = this.credit();
    const file = this.selectedFile();
    if (!credit || !file || this.uploadingDocument()) {
      return;
    }
    this.uploadingDocument.set(true);
    this.documentError.set(null);
    this.creditsApi.uploadDocument(credit.id, file, this.documentType()).subscribe({
      next: (document) => {
        this.documents.update((documents) => [document, ...documents]);
        this.selectedFile.set(null);
        this.uploadingDocument.set(false);
      },
      error: (error: unknown) => {
        this.documentError.set(apiErrorMessage(error));
        this.uploadingDocument.set(false);
      },
    });
  }

  downloadDocument(document: CreditDocument): void {
    const credit = this.credit();
    if (!credit) {
      return;
    }
    this.creditsApi.downloadDocument(credit.id, document.id).subscribe({
      next: (blob) => {
        const url = URL.createObjectURL(blob);
        const anchor = window.document.createElement('a');
        anchor.href = url;
        anchor.download = document.originalFilename;
        window.document.body.appendChild(anchor);
        anchor.click();
        anchor.remove();
        window.setTimeout(() => URL.revokeObjectURL(url), 1000);
      },
      error: (error: unknown) => this.documentError.set(apiErrorMessage(error)),
    });
  }

  private run(request: Observable<Credit>, successMessage: string): void {
    this.busy.set(true);
    this.actionError.set(null);
    request.subscribe({
      next: (credit) => {
        this.credit.set(credit);
        this.busy.set(false);
        this.snackBar.open(successMessage, 'Cerrar', { duration: 4000 });
      },
      error: (error: unknown) => {
        this.busy.set(false);
        this.actionError.set(apiErrorMessage(error));
      },
    });
  }

  private loadDocuments(): void {
    this.documentsLoading.set(true);
    this.documentError.set(null);
    this.creditsApi.listDocuments(this.id).subscribe({
      next: (documents) => {
        this.documents.set(documents);
        this.documentsLoading.set(false);
      },
      error: (error: unknown) => {
        this.documentError.set(apiErrorMessage(error));
        this.documentsLoading.set(false);
      },
    });
  }

  private confirm(data: ConfirmDialogData, action: () => void): void {
    this.dialog
      .open(ConfirmDialog, { data, width: '480px', maxWidth: '94vw' })
      .afterClosed()
      .subscribe((confirmed: boolean | undefined) => {
        if (confirmed) {
          action();
        }
      });
  }
}
