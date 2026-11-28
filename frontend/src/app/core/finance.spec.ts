import { calculateFinancialPlan } from './finance';

describe('calculateFinancialPlan', () => {
  const baseDate = new Date(2026, 0, 15);

  it('keeps the French principal exact and freezes monthly dates', () => {
    const plan = calculateFinancialPlan(12_000, 12, 12, 'FRENCH', baseDate);
    const principal = plan.installments.reduce((sum, row) => sum + row.principal, 0);

    expect(plan.installments).toHaveLength(12);
    expect(Math.round(principal * 100)).toBe(1_200_000);
    expect(plan.installments[0].closingBalance).toBe(
      Number((plan.installments[0].openingBalance - plan.installments[0].principal).toFixed(2)),
    );
    expect(plan.installments.at(-1)?.closingBalance).toBe(0);
    expect(plan.firstDueDate).toBe('2026-02-15');
    expect(plan.finalDueDate).toBe('2027-01-15');
    expect(plan.installments[0].total).toBe(
      Number((plan.installments[0].principal + plan.installments[0].interest).toFixed(2)),
    );
  });

  it('uses constant principal for the German method', () => {
    const plan = calculateFinancialPlan(12_000, 12, 18, 'GERMAN', baseDate);

    expect(plan.installments[0].principal).toBe(1_000);
    expect(plan.installments[10].principal).toBe(1_000);
    expect(plan.installments[11].principal).toBe(1_000);
    expect(plan.installments[0].interest).toBeGreaterThan(plan.installments[11].interest);
  });

  it('pays interest and a bullet principal for the American method', () => {
    const plan = calculateFinancialPlan(12_000, 12, 12, 'AMERICAN', baseDate);

    expect(plan.installments.slice(0, 11).every((row) => row.principal === 0)).toBe(true);
    expect(plan.installments[0].interest).toBe(120);
    expect(plan.installments[11].principal).toBe(12_000);
    expect(plan.installments[11].total).toBe(12_120);
    expect(plan.totalInterest).toBe(1_440);
    expect(plan.totalPayable).toBe(13_440);
  });

  it('rejects invalid terms and rates', () => {
    expect(() => calculateFinancialPlan(0, 12, 12, 'FRENCH', baseDate)).toThrow(/monto/);
    expect(() => calculateFinancialPlan(1_000, 0, 12, 'FRENCH', baseDate)).toThrow(/plazo/);
    expect(() => calculateFinancialPlan(1_000, 12, -1, 'FRENCH', baseDate)).toThrow(/tasa/);
  });
});
