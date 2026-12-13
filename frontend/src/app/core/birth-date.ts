import { AbstractControl, ValidationErrors } from '@angular/forms';

/** Fecha local de hoy en formato yyyy-mm-dd, para el atributo max de los campos de fecha. */
export function todayIso(): string {
  const now = new Date();
  const month = String(now.getMonth() + 1).padStart(2, '0');
  const day = String(now.getDate()).padStart(2, '0');
  return `${now.getFullYear()}-${month}-${day}`;
}

/** Fecha de nacimiento válida: desde 1900-01-01 y anterior a hoy (el backend valida lo mismo). */
export function birthDateValidator(control: AbstractControl<string | null>): ValidationErrors | null {
  const value = control.value;
  if (!value) {
    return null;
  }
  if (!/^\d{4}-\d{2}-\d{2}$/.test(value) || value < '1900-01-01' || value >= todayIso()) {
    return { birthDate: true };
  }
  return null;
}
