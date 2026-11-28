import { formatDate, formatMoney, pageSlice, toApiAmount } from './format';

describe('format', () => {
  it('formats Colombian pesos and handles invalid values', () => {
    expect(formatMoney(1234.5)).toContain('1.234,50');
    expect(formatMoney('1234.5')).toContain('1.234,50');
    expect(formatMoney(null)).toBe('—');
    expect(formatMoney(Number.NaN)).toBe('—');
    expect(formatMoney(Number.POSITIVE_INFINITY)).toBe('—');
  });

  it('rounds API amounts to two decimals', () => {
    expect(toApiAmount(10.005)).toBe(10.01);
    expect(toApiAmount(10.004)).toBe(10);
  });

  it('formats valid dates and rejects empty or invalid values', () => {
    expect(formatDate('2026-10-22T14:30:00Z')).not.toBe('—');
    expect(formatDate(null)).toBe('—');
    expect(formatDate('not-a-date')).toBe('—');
  });

  it('slices pages without mutating the source', () => {
    const items = [1, 2, 3, 4, 5];
    expect(pageSlice(items, 1, 2)).toEqual([3, 4]);
    expect(items).toEqual([1, 2, 3, 4, 5]);
  });
});
