import { Observable, defer, delay, of } from 'rxjs';

export function demoResponse<T>(factory: () => T): Observable<T> {
  return defer(() => of(factory())).pipe(delay(120));
}

/** Funciones de políticas de riesgo que solo existen contra el backend real. */
export function demoUnavailable<T>(): Observable<T> {
  return demoResponse<T>(() => {
    throw new Error('Esta función no está disponible en modo demostración.');
  });
}
