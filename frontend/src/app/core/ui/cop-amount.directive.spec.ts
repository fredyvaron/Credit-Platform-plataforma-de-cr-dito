import { Component } from '@angular/core';
import { FormControl, ReactiveFormsModule } from '@angular/forms';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { CopAmountDirective } from './cop-amount.directive';

@Component({
  imports: [ReactiveFormsModule, CopAmountDirective],
  template: '<input appCopAmount [formControl]="amount" />',
})
class TestHost {
  readonly amount = new FormControl<number | null>(null);
}

describe('CopAmountDirective', () => {
  let fixture: ComponentFixture<TestHost>;

  beforeEach(() => {
    TestBed.configureTestingModule({ imports: [TestHost] });
    fixture = TestBed.createComponent(TestHost);
    fixture.detectChanges();
  });

  it('formats the control value as COP with two decimals', () => {
    fixture.componentInstance.amount.setValue(1234.5);
    fixture.detectChanges();

    expect(input().value).toContain('1.234,50');
  });

  it('parses Colombian grouped amounts to a numeric control value', () => {
    input().value = '$ 1.234.567,89';
    input().dispatchEvent(new Event('input'));
    fixture.detectChanges();

    expect(fixture.componentInstance.amount.value).toBe(1234567.89);

    input().dispatchEvent(new Event('blur'));
    fixture.detectChanges();
    expect(input().value).toContain('1.234.567,89');
  });

  it('marks malformed localized amounts invalid', () => {
    input().value = '12,345';
    input().dispatchEvent(new Event('input'));
    fixture.detectChanges();

    expect(fixture.componentInstance.amount.invalid).toBe(true);
    expect(fixture.componentInstance.amount.value).toBeNaN();
  });

  function input(): HTMLInputElement {
    return fixture.nativeElement.querySelector('input');
  }
});
