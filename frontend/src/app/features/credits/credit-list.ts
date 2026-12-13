import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatPaginatorModule, PageEvent } from '@angular/material/paginator';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatSelectModule } from '@angular/material/select';
import { RouterLink } from '@angular/router';
import { forkJoin } from 'rxjs';
import { apiErrorMessage } from '../../core/api-error';
import { AuthSession } from '../../core/auth/auth-session.service';
import { can } from '../../core/capabilities';
import { formatMoney, pageSlice } from '../../core/format';
import { CREDIT_STATUS_LABELS, RISK_RESULT_LABELS } from '../../core/labels';
import { Credit, CreditStatus } from '../../core/models/models';
import { ClientsApi } from '../clients/clients-api.service';
import { CreditsApi } from './credits-api.service';

@Component({
  selector: 'app-credit-list',
  imports: [
    RouterLink,
    MatButtonModule,
    MatFormFieldModule,
    MatInputModule,
    MatSelectModule,
    MatPaginatorModule,
    MatProgressSpinnerModule,
  ],
  templateUrl: './credit-list.html',
  styleUrl: './credit-list.scss',
})
export class CreditList implements OnInit {
  private readonly creditsApi = inject(CreditsApi);
  private readonly clientsApi = inject(ClientsApi);
  readonly auth = inject(AuthSession);

  readonly credits = signal<Credit[]>([]);
  readonly clientNames = signal<Map<number, string>>(new Map());
  readonly loading = signal(true);
  readonly error = signal<string | null>(null);
  readonly search = signal('');
  readonly statusFilter = signal<CreditStatus | 'ALL'>('ALL');
  readonly pageIndex = signal(0);
  readonly pageSize = signal(10);
  readonly statuses = Object.entries(CREDIT_STATUS_LABELS) as [CreditStatus, string][];
  readonly statusLabels = CREDIT_STATUS_LABELS;
  readonly formatMoney = formatMoney;

  readonly canCreate = computed(() => can(this.auth.role(), 'credits:create'));
  readonly filtered = computed(() => {
    const term = this.search().trim().toLowerCase();
    const status = this.statusFilter();
    const names = this.clientNames();
    return [...this.credits()]
      .filter((credit) => {
        if (status !== 'ALL' && credit.status !== status) {
          return false;
        }
        if (!term) {
          return true;
        }
        const searchable = [
          credit.id,
          names.get(credit.clientId) ?? '',
          credit.clientId,
          credit.officeCode,
          credit.createdBy,
        ]
          .join(' ')
          .toLowerCase();
        return searchable.includes(term);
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
    forkJoin({
      credits: this.creditsApi.list(),
      clients: this.clientsApi.list(),
    }).subscribe({
      next: ({ credits, clients }) => {
        this.credits.set(credits);
        this.clientNames.set(new Map(clients.map((client) => [client.id, client.fullName])));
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

  onStatusChange(status: CreditStatus | 'ALL'): void {
    this.statusFilter.set(status);
    this.pageIndex.set(0);
  }

  onPage(event: PageEvent): void {
    this.pageIndex.set(event.pageIndex);
    this.pageSize.set(event.pageSize);
  }

  clientName(id: number): string {
    return this.clientNames().get(id) ?? `Cliente ${id}`;
  }

  riskSummary(credit: Credit): string {
    if (credit.riskScore === null) {
      return 'Sin evaluar';
    }
    const group = credit.riskGroup ? `${credit.riskGroup} · ` : '';
    return `${group}${credit.riskScore} · ${RISK_RESULT_LABELS[credit.riskResult ?? ''] ?? '—'}`;
  }

  statusClass(status: CreditStatus): string {
    return `status status--${status.toLowerCase()}`;
  }
}
