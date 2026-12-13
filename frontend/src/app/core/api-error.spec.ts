import { HttpErrorResponse } from '@angular/common/http';
import { apiErrorMessage } from './api-error';

describe('apiErrorMessage', () => {
  it('shows the backend reason for a 403 so the user knows why access was denied', () => {
    const error = new HttpErrorResponse({
      status: 403,
      error: { error: 'La solicitud pertenece a otra oficina' },
    });
    expect(apiErrorMessage(error)).toBe('No tiene permisos: La solicitud pertenece a otra oficina');
  });

  it('keeps the generic 403 message when Spring Security gives no reason', () => {
    expect(apiErrorMessage(new HttpErrorResponse({ status: 403, error: null }))).toBe(
      'No tiene permisos para realizar esta operación.',
    );
    expect(
      apiErrorMessage(new HttpErrorResponse({ status: 403, error: { error: 'Forbidden', message: 'Forbidden' } })),
    ).toBe('No tiene permisos para realizar esta operación.');
  });
});
