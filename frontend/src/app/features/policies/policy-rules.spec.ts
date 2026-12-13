import { currentMinimumWage } from './policy-rules';
import { MinimumWage } from '../../core/models/models';

function wage(validYear: number, baseSalary: number, status: 'ACTIVE' | 'INACTIVE' = 'ACTIVE'): MinimumWage {
  return {
    id: validYear,
    validYear,
    status,
    baseSalary,
    salaryWithTransport: baseSalary + 200_000,
    createdBy: 'riesgo',
    createdAt: '2026-01-01T00:00:00Z',
    updatedBy: null,
    updatedAt: null,
  };
}

describe('currentMinimumWage', () => {
  it('uses only the active wage of the given year, like policies-service', () => {
    const wages = [wage(2025, 1_423_500), wage(2026, 1_750_905), wage(2027, 1_900_000, 'INACTIVE')];

    expect(currentMinimumWage(wages, 2026)).toBe(1_750_905);
    expect(currentMinimumWage(wages, 2027)).toBeNull();
  });
});
