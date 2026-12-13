import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatPaginatorModule, PageEvent } from '@angular/material/paginator';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatSelectModule } from '@angular/material/select';
import { RouterLink } from '@angular/router';
import { apiErrorMessage } from '../../core/api-error';
import { AuthSession } from '../../core/auth/auth-session.service';
import { can } from '../../core/capabilities';
import { pageSlice } from '../../core/format';
import { RISK_LEVEL_LABELS, RISK_RESULT_LABELS } from '../../core/labels';
import { RiskEvaluation } from '../../core/models/models';
import { RisksApi } from './risks-api.service';

@Component({
  selector: 'app-risk-list',
  imports: [
    RouterLink,
    MatButtonModule,
    MatFormFieldModule,
    MatInputModule,
    MatSelectModule,
    MatPaginatorModule,
    MatProgressSpinnerModule,
  ],
  templateUrl: './risk-list.html',
  styleUrl: './risk-list.scss',
})
export class RiskList implements OnInit {
  private readonly risksApi = inject(RisksApi);
  readonly auth = inject(AuthSession);

  readonly risks = signal<RiskEvaluation[]>([]);
  readonly loading = signal(true);
  readonly error = signal<string | null>(null);
  readonly search = signal('');
  readonly resultFilter = signal('ALL');
  readonly pageIndex = signal(0);
  readonly pageSize = signal(10);
  readonly resultLabels = RISK_RESULT_LABELS;
  readonly levelLabels = RISK_LEVEL_LABELS;
  readonly results = [
    ['APPROVED', 'Aprobado por riesgo'],
    ['MANUAL_REVIEW', 'Revisión manual'],
    ['REJECTED', 'Rechazado por riesgo'],
  ] as const;

  readonly canCreate = computed(() => can(this.auth.role(), 'risks:create'));
  readonly canReadPolicies = computed(() => can(this.auth.role(), 'policies:read'));
  readonly filtered = computed(() => {
    const term = this.search().trim().toLowerCase();
    const result = this.resultFilter();
    return [...this.risks()]
      .filter((risk) => {
        if (result !== 'ALL' && risk.result !== result) {
          return false;
        }
        return !term || String(risk.creditRequestId).includes(term);
      })
      .sort((left, right) => right.id - left.id);
  });
  readonly paged = computed(() => pageSlice(this.filtered(), this.pageIndex(), this.pageSize()));

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    this.loading.set(true);
    this.error.set(null);
    this.risksApi.list().subscribe({
      next: (risks) => {
        this.risks.set(risks);
        this.loading.set(false);
      },
      error: (error: unknown) => {
        this.error.set(apiErrorMessage(error));
        this.loading.set(false);
      },
    });
  }

  onSearch(event: Event): void {
    this.search.set((event.target as HTMLInputElement).value);
    this.pageIndex.set(0);
  }

  onResultChange(result: string): void {
    this.resultFilter.set(result);
    this.pageIndex.set(0);
  }

  onPage(event: PageEvent): void {
    this.pageIndex.set(event.pageIndex);
    this.pageSize.set(event.pageSize);
  }

  resultClass(result: string): string {
    return `status status--${result.toLowerCase()}`;
  }

  levelClass(level: string | null): string {
    return level ? `risk-${level.toLowerCase()}` : 'risk-unknown';
  }

  /** Automáticas: score de buró y grupo. Manuales: decisión con motivo (o puntaje heredado). */
  scoreLabel(risk: RiskEvaluation): string {
    if (risk.bureauScore !== null && risk.bureauScore !== undefined) {
      return `${risk.bureauScore}/999 · ${risk.riskGroup ?? 'sin grupo'}`;
    }
    if (risk.manualReason) {
      return 'Decisión manual';
    }
    return risk.score === null ? '—' : `${risk.score}/100 (manual, anterior)`;
  }
}
