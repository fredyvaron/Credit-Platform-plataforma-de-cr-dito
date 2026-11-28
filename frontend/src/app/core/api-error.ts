import { HttpErrorResponse } from '@angular/common/http';

export function apiErrorMessage(error: unknown): string {
  if (error instanceof HttpErrorResponse) {
    if (error.status === 0) {
      return 'No se pudo conectar con el gateway. Verifique que el backend esté disponible.';
    }
    if (error.status === 401) {
      return 'Las credenciales o la sesión no son válidas.';
    }
    if (error.status === 403) {
      return 'No tiene permisos para realizar esta operación.';
    }
    const body = error.error as Record<string, unknown> | null;
    const detail = body?.['message'] ?? body?.['detail'] ?? body?.['error'];
    if (typeof detail === 'string' && detail.trim()) {
      return detail;
    }
    return `La operación falló con estado HTTP ${error.status}.`;
  }
  if (error instanceof Error && error.message) {
    return error.message;
  }
  return 'Ocurrió un error inesperado.';
}
