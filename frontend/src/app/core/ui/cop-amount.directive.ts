import { Directive, ElementRef, forwardRef, HostListener, inject } from '@angular/core';
import {
  ControlValueAccessor,
  NG_VALIDATORS,
  NG_VALUE_ACCESSOR,
  ValidationErrors,
  Validator,
} from '@angular/forms';

const copFormatter = new Intl.NumberFormat('es-CO', {
  style: 'currency',
  currency: 'COP',
  minimumFractionDigits: 2,
  maximumFractionDigits: 2,
});

@Directive({
  selector: 'input[appCopAmount]',
  standalone: true,
  providers: [
    {
      provide: NG_VALUE_ACCESSOR,
      useExisting: forwardRef(() => CopAmountDirective),
      multi: true,
    },
    {
      provide: NG_VALIDATORS,
      useExisting: forwardRef(() => CopAmountDirective),
      multi: true,
    },
  ],
})
export class CopAmountDirective implements ControlValueAccessor, Validator {
  private readonly element = inject(ElementRef<HTMLInputElement>);
  private onChange: (value: number | null) => void = () => {};
  private onTouched: () => void = () => {};
  private onValidatorChange: () => void = () => {};
  private value: number | null = null;
  private invalid = false;

  writeValue(value: number | null): void {
    this.value = value;
    this.invalid = false;
    this.element.nativeElement.value =
      value === null || !Number.isFinite(value) ? '' : copFormatter.format(value);
    this.onValidatorChange();
  }

  registerOnChange(fn: (value: number | null) => void): void {
    this.onChange = fn;
  }

  registerOnTouched(fn: () => void): void {
    this.onTouched = fn;
  }

  registerOnValidatorChange(fn: () => void): void {
    this.onValidatorChange = fn;
  }

  setDisabledState(disabled: boolean): void {
    this.element.nativeElement.disabled = disabled;
  }

  validate(): ValidationErrors | null {
    return this.invalid ? { copAmount: true } : null;
  }

  @HostListener('input')
  handleInput(): void {
    const rawValue = this.element.nativeElement.value;
    const parsed = this.parse(rawValue);
    this.invalid = parsed === undefined;
    this.value = parsed ?? null;
    this.onChange(this.invalid ? Number.NaN : this.value);
    this.onValidatorChange();
  }

  @HostListener('blur')
  handleBlur(): void {
    this.onTouched();
    if (!this.invalid) {
      this.writeValue(this.value);
    }
  }

  private parse(value: string): number | null | undefined {
    const normalized = value.replace(/COP/gi, '').replace(/[$\s\u00a0\u202f]/g, '');
    if (!normalized) {
      return null;
    }
    if (!/^-?(?:\d+|\d{1,3}(?:\.\d{3})+)(?:,\d{0,2})?$/.test(normalized)) {
      return undefined;
    }
    const amount = Number(normalized.replace(/\./g, '').replace(',', '.'));
    return Number.isFinite(amount) ? amount : undefined;
  }
}
