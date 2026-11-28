import { AmortizationMethod, CreditInstallment, Policy, RiskLevel } from './models/models';

export interface FinancialPlan {
  installments: CreditInstallment[];
  totalInterest: number;
  totalPayable: number;
  firstDueDate: string;
  finalDueDate: string;
}

export function annualRateForRisk(policy: Policy, riskLevel: RiskLevel): number {
  switch (riskLevel) {
    case 'LOW':
      return policy.lowRiskAnnualRate;
    case 'MEDIUM':
      return policy.mediumRiskAnnualRate;
    case 'HIGH':
      return policy.highRiskAnnualRate;
  }
}

export function calculateFinancialPlan(
  requestedAmount: number,
  termMonths: number,
  annualInterestRate: number,
  method: AmortizationMethod,
  baseDate: Date = new Date(),
): FinancialPlan {
  if (!Number.isFinite(requestedAmount) || requestedAmount <= 0) {
    throw new Error('El monto del crédito debe ser mayor que cero.');
  }
  if (!Number.isInteger(termMonths) || termMonths < 1 || termMonths > 120) {
    throw new Error('El plazo debe estar entre 1 y 120 meses.');
  }
  if (!Number.isFinite(annualInterestRate) || annualInterestRate < 0 || annualInterestRate > 100) {
    throw new Error('La tasa anual debe estar entre 0 y 100.');
  }

  const principalCents = Math.round(requestedAmount * 100);
  const monthlyRate = annualInterestRate / 1200;
  const rows: CreditInstallment[] = [];
  let balance = principalCents;
  let totalInterest = 0;
  const paymentCents = frenchPaymentCents(principalCents, termMonths, monthlyRate);
  const regularPrincipal = method === 'GERMAN' ? Math.round(principalCents / termMonths) : 0;

  for (let number = 1; number <= termMonths; number++) {
    const opening = balance;
    const interest = Math.round(balance * monthlyRate);
    let principal: number;
    if (method === 'AMERICAN') {
      principal = number === termMonths ? balance : 0;
    } else if (method === 'GERMAN') {
      principal = number === termMonths ? balance : regularPrincipal;
    } else if (number === termMonths) {
      principal = balance;
    } else {
      principal = paymentCents - interest;
    }
    principal = Math.max(0, Math.min(principal, balance));
    const closing = balance - principal;
    rows.push({
      installmentNumber: number,
      dueDate: addMonthsAsIsoDate(baseDate, number),
      openingBalance: centsToAmount(opening),
      principal: centsToAmount(principal),
      interest: centsToAmount(interest),
      total: centsToAmount(principal + interest),
      closingBalance: centsToAmount(closing),
    });
    totalInterest += interest;
    balance = closing;
  }

  return {
    installments: rows,
    totalInterest: centsToAmount(totalInterest),
    totalPayable: centsToAmount(principalCents + totalInterest),
    firstDueDate: rows[0].dueDate,
    finalDueDate: rows[rows.length - 1].dueDate,
  };
}

function frenchPaymentCents(
  principalCents: number,
  termMonths: number,
  monthlyRate: number,
): number {
  if (monthlyRate === 0) {
    return Math.round(principalCents / termMonths);
  }
  const factor = Math.pow(1 + monthlyRate, termMonths);
  return Math.round((principalCents * monthlyRate * factor) / (factor - 1));
}

function addMonthsAsIsoDate(base: Date, months: number): string {
  const date = new Date(Date.UTC(base.getFullYear(), base.getMonth() + months, base.getDate()));
  return date.toISOString().slice(0, 10);
}

function centsToAmount(cents: number): number {
  return Number((cents / 100).toFixed(2));
}
