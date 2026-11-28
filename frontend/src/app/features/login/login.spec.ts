import { provideHttpClient } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import { Login } from './login';

describe('Login', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [Login],
      providers: [
        provideRouter([]),
        provideHttpClient(),
        {
          provide: ActivatedRoute,
          useValue: { snapshot: { queryParamMap: convertToParamMap({}) } },
        },
      ],
    }).compileComponents();
  });

  it('shows and hides the password without losing its value', () => {
    const fixture = TestBed.createComponent(Login);
    fixture.detectChanges();
    const element = fixture.nativeElement as HTMLElement;
    const input = element.querySelector(
      'input[autocomplete="current-password"]',
    ) as HTMLInputElement;
    const toggle = element.querySelector('.password-toggle') as HTMLButtonElement;

    input.value = 'secreto-local';
    input.dispatchEvent(new Event('input'));
    fixture.detectChanges();

    expect(input.type).toBe('password');
    expect(toggle.type).toBe('button');
    expect(toggle.querySelector('svg')).not.toBeNull();
    expect(toggle.textContent?.trim()).toBe('');
    expect(toggle.getAttribute('aria-label')).toBe('Mostrar contraseña');
    expect(toggle.getAttribute('aria-pressed')).toBe('false');

    toggle.click();
    fixture.detectChanges();

    expect(input.type).toBe('text');
    expect(toggle.querySelector('svg')).not.toBeNull();
    expect(toggle.textContent?.trim()).toBe('');
    expect(toggle.getAttribute('aria-label')).toBe('Ocultar contraseña');
    expect(toggle.getAttribute('aria-pressed')).toBe('true');
    expect(fixture.componentInstance.form.controls.password.value).toBe('secreto-local');

    toggle.click();
    fixture.detectChanges();

    expect(input.type).toBe('password');
    expect(toggle.querySelector('svg')).not.toBeNull();
    expect(toggle.getAttribute('aria-label')).toBe('Mostrar contraseña');
    expect(fixture.componentInstance.form.controls.password.value).toBe('secreto-local');
  });
});
