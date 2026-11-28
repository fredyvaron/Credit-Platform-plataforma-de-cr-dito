import { Injectable } from '@angular/core';
import { formatCalendarDate, formatDate, formatMoney } from '../../core/format';
import { AMORTIZATION_METHOD_LABELS, CREDIT_STATUS_LABELS } from '../../core/labels';
import { Client, Credit, CreditInstallment, OrganizationProfile } from '../../core/models/models';

export interface ReceiptRow {
  label: string;
  value: string;
}

export interface ReceiptContent {
  title: string;
  rows: ReceiptRow[];
  installments: CreditInstallment[];
  demoDisclaimer: string;
  footer: string;
}

function recorded(value: string | null | undefined): string {
  return value?.trim() || 'No registrado';
}

function moneyOrMissing(value: number | null): string {
  return value === null ? 'No registrado' : formatMoney(value);
}

function dayOfMonth(value: string | null): string {
  if (!value) {
    return 'No registrado';
  }
  const match = /^\d{4}-\d{2}-(\d{2})$/.exec(value);
  return match ? String(Number(match[1])) : 'No registrado';
}

function accountTypeLabel(value: Credit['disbursementAccountType']): string {
  if (value === 'SAVINGS') {
    return 'Ahorros';
  }
  if (value === 'CHECKING') {
    return 'Corriente';
  }
  if (value === 'OTHER') {
    return 'Otro';
  }
  return 'No registrado';
}

function baseRows(credit: Credit, client: Client, organization: OrganizationProfile): ReceiptRow[] {
  return [
    { label: 'Entidad', value: recorded(organization.legalName) },
    { label: 'Nombre comercial', value: recorded(organization.tradeName) },
    { label: 'NIT', value: recorded(organization.nit) },
    {
      label: 'Dirección',
      value:
        [organization.address, organization.municipality, organization.department]
          .filter((value) => value?.trim())
          .join(', ') || 'No registrado',
    },
    { label: 'Teléfono', value: recorded(organization.phone) },
    { label: 'Correo', value: recorded(organization.email) },
    { label: 'Cliente', value: recorded(client.fullName) },
    { label: 'Documento del cliente', value: recorded(client.documentNumber) },
    { label: 'Solicitud', value: `#${credit.id}` },
    { label: 'Estado', value: CREDIT_STATUS_LABELS[credit.status] ?? credit.status },
    { label: 'Monto solicitado', value: moneyOrMissing(credit.requestedAmount) },
    { label: 'Plazo', value: credit.termMonths ? `${credit.termMonths} meses` : 'No registrado' },
    {
      label: 'Método de amortización',
      value: credit.amortizationMethod
        ? (AMORTIZATION_METHOD_LABELS[credit.amortizationMethod] ?? credit.amortizationMethod)
        : 'No registrado',
    },
    {
      label: 'Tasa anual',
      value: credit.annualInterestRate === null ? 'No registrado' : `${credit.annualInterestRate}%`,
    },
    { label: 'Cuota', value: moneyOrMissing(credit.monthlyPayment) },
    {
      label: 'Primera fecha de pago',
      value: credit.firstDueDate ? formatCalendarDate(credit.firstDueDate) : 'No registrado',
    },
    {
      label: 'Última fecha de pago',
      value: credit.finalDueDate ? formatCalendarDate(credit.finalDueDate) : 'No registrado',
    },
    { label: 'Día de pago', value: dayOfMonth(credit.firstDueDate) },
    { label: 'Total intereses', value: moneyOrMissing(credit.totalInterest) },
    { label: 'Total pagadero', value: moneyOrMissing(credit.totalPayable) },
  ];
}

export function buildApprovalReceiptContent(
  credit: Credit,
  client: Client,
  organization: OrganizationProfile,
): ReceiptContent {
  return {
    title: `Comprobante de aprobación de crédito #${credit.id}`,
    rows: [
      ...baseRows(credit, client, organization),
      { label: 'Aprobada por', value: recorded(credit.approvedBy) },
      {
        label: 'Fecha de aprobación',
        value: credit.approvedAt ? formatDate(credit.approvedAt) : 'No registrado',
      },
    ],
    installments: credit.installments,
    demoDisclaimer: 'Documento de demostración — sin validez bancaria',
    footer: 'Documento informativo. No representa una orden de pago ni un registro bancario.',
  };
}

export function buildDisbursementReceiptContent(
  credit: Credit,
  client: Client,
  organization: OrganizationProfile,
): ReceiptContent {
  return {
    title: `Comprobante de desembolso de crédito #${credit.id}`,
    rows: [
      ...baseRows(credit, client, organization),
      { label: 'Desembolsado por', value: recorded(credit.disbursedBy) },
      {
        label: 'Fecha de desembolso',
        value: credit.disbursedAt ? formatDate(credit.disbursedAt) : 'No registrado',
      },
      { label: 'Banco', value: recorded(credit.disbursementBankName) },
      { label: 'Tipo de cuenta', value: accountTypeLabel(credit.disbursementAccountType) },
      {
        label: 'Cuenta destino',
        value: recorded(credit.maskedDisbursementAccountNumber),
      },
      { label: 'Referencia de transacción', value: recorded(credit.disbursementReference) },
      { label: 'Monto neto desembolsado', value: moneyOrMissing(credit.netDisbursementAmount) },
    ],
    installments: credit.installments,
    demoDisclaimer: 'Documento de demostración — sin validez bancaria',
    footer: 'Documento informativo. No representa una orden de pago ni un registro bancario.',
  };
}

@Injectable({ providedIn: 'root' })
export class ReceiptService {
  async downloadApproval(
    credit: Credit,
    client: Client,
    organization: OrganizationProfile,
  ): Promise<void> {
    await this.download(
      buildApprovalReceiptContent(credit, client, organization),
      `comprobante-aprobacion-${credit.id}.pdf`,
    );
  }

  async downloadDisbursement(
    credit: Credit,
    client: Client,
    organization: OrganizationProfile,
  ): Promise<void> {
    await this.download(
      buildDisbursementReceiptContent(credit, client, organization),
      `comprobante-desembolso-${credit.id}.pdf`,
    );
  }

  private async download(content: ReceiptContent, filename: string): Promise<void> {
    const { jsPDF } = await import('jspdf');
    const document = new jsPDF({ unit: 'mm', format: 'a4' });
    const margin = 18;
    let y = 22;

    document.setFont('helvetica', 'bold');
    document.setFontSize(16);
    document.text('Consola de créditos', margin, y);
    y += 10;
    document.setFontSize(12);
    document.text(content.title, margin, y);
    y += 8;

    document.setFillColor(255, 244, 204);
    document.setDrawColor(196, 146, 31);
    document.roundedRect(margin, y - 4, 174, 10, 2, 2, 'FD');
    document.setTextColor(79, 59, 0);
    document.setFontSize(10);
    document.text(content.demoDisclaimer, margin + 4, y + 2);
    document.setTextColor(20, 40, 46);
    y += 16;

    document.setFont('helvetica', 'normal');
    content.rows.forEach((row) => {
      if (y > 270) {
        document.addPage();
        y = 22;
      }
      document.setFont('helvetica', 'bold');
      document.setFontSize(9);
      document.text(row.label, margin, y);
      document.setFont('helvetica', 'normal');
      document.setFontSize(10);
      const lines = document.splitTextToSize(row.value, 115) as string[];
      document.text(lines, margin + 55, y);
      y += Math.max(8, lines.length * 5 + 4);
    });

    if (content.installments.length > 0) {
      if (y > 230) {
        document.addPage();
        y = 22;
      }
      document.setFont('helvetica', 'bold');
      document.setFontSize(11);
      document.text('Cronograma de pagos', margin, y);
      y += 8;
      y = this.renderInstallments(document, content.installments, margin, y);
    }

    if (y > 265) {
      document.addPage();
      y = 22;
    }
    y = Math.max(y + 6, 270);
    document.setDrawColor(215, 224, 226);
    document.line(margin, y, 192, y);
    document.setFontSize(8);
    document.setTextColor(93, 111, 118);
    document.text(content.footer, margin, y + 6);
    document.save(filename);
  }

  private renderInstallments(
    document: import('jspdf').jsPDF,
    installments: CreditInstallment[],
    margin: number,
    startY: number,
  ): number {
    let y = startY;
    const drawHeader = () => {
      document.setFont('helvetica', 'bold');
      document.setFontSize(7);
      document.text('#', margin, y);
      document.text('Fecha', margin + 10, y);
      document.text('Capital', margin + 40, y);
      document.text('Interés', margin + 72, y);
      document.text('Total', margin + 100, y);
      document.text('Saldo final', margin + 132, y);
      y += 4;
    };
    drawHeader();
    document.setFont('helvetica', 'normal');
    document.setFontSize(7);
    installments.forEach((installment) => {
      if (y > 278) {
        document.addPage();
        y = 20;
        drawHeader();
        document.setFont('helvetica', 'normal');
        document.setFontSize(7);
      }
      document.text(String(installment.installmentNumber), margin, y);
      document.text(formatCalendarDate(installment.dueDate), margin + 10, y);
      document.text(formatMoney(installment.principal), margin + 40, y);
      document.text(formatMoney(installment.interest), margin + 72, y);
      document.text(formatMoney(installment.total), margin + 100, y);
      document.text(formatMoney(installment.closingBalance), margin + 132, y);
      y += 4;
    });
    return y;
  }
}
