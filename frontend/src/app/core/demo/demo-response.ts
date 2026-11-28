import { Observable, defer, delay, of } from 'rxjs';

export function demoResponse<T>(factory: () => T): Observable<T> {
  return defer(() => of(factory())).pipe(delay(120));
}
