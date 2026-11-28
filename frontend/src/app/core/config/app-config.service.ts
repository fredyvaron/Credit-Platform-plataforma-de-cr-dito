import { Injectable, signal } from '@angular/core';
import { AppConfig } from '../models/models';

const FALLBACK_CONFIG: AppConfig = {
  apiBaseUrl: '/api',
  demoAvailable: true,
};

@Injectable({ providedIn: 'root' })
export class AppConfigService {
  private readonly state = signal<AppConfig>(FALLBACK_CONFIG);
  private readonly errorState = signal<string | null>(null);
  private loaded = false;

  readonly config = this.state.asReadonly();
  readonly loadError = this.errorState.asReadonly();

  async load(): Promise<void> {
    if (this.loaded) {
      return;
    }
    this.loaded = true;
    try {
      const response = await fetch('config.json', { cache: 'no-store' });
      if (!response.ok) {
        throw new Error(`No se pudo cargar config.json (${response.status})`);
      }
      const candidate = (await response.json()) as Partial<AppConfig>;
      if (typeof candidate.apiBaseUrl !== 'string' || !candidate.apiBaseUrl.trim()) {
        throw new Error('config.json no contiene apiBaseUrl');
      }
      this.state.set({
        apiBaseUrl: candidate.apiBaseUrl.trim().replace(/\/+$/, ''),
        demoAvailable: candidate.demoAvailable === true,
      });
    } catch (error) {
      const message = error instanceof Error ? error.message : 'Configuración no disponible';
      this.errorState.set(
        `${message}. Se usará ${FALLBACK_CONFIG.apiBaseUrl} para la API y el modo demo seguirá disponible.`,
      );
    }
  }

  apiUrl(path: string): string {
    return `${this.state().apiBaseUrl}${path.startsWith('/') ? path : `/${path}`}`;
  }

  isGatewayRequest(url: string): boolean {
    const base = this.state().apiBaseUrl;
    if (base.startsWith('/')) {
      return url.startsWith(`${base}/`);
    }
    return url.startsWith(`${base}/`);
  }
}
