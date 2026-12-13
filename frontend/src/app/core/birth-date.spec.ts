import { FormControl } from '@angular/forms';
import { birthDateValidator, todayIso } from './birth-date';

describe('birthDateValidator', () => {
  const check = (value: string) => birthDateValidator(new FormControl(value));

  it('accepts past dates from 1900 onwards and leaves empty values to required', () => {
    expect(check('1990-05-17')).toBeNull();
    expect(check('1900-01-01')).toBeNull();
    expect(check('')).toBeNull();
  });

  it('rejects today, future dates, dates before 1900 and malformed values', () => {
    expect(check(todayIso())).toEqual({ birthDate: true });
    expect(check('2999-01-01')).toEqual({ birthDate: true });
    expect(check('1899-12-31')).toEqual({ birthDate: true });
    expect(check('17/05/1990')).toEqual({ birthDate: true });
  });
});
