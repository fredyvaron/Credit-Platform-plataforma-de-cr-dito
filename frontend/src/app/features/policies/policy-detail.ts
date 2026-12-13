import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { RouterLink } from '@angular/router';
import { apiErrorMessage } from '../../core/api-error';
import { AuthSession } from '../../core/auth/auth-session.service';
import { canWritePolicies } from '../../core/capabilities';
import { formatDate, formatMoney } from '../../core/format';
import {
  AMORTIZATION_METHOD_LABELS,
  REQUIRED_ROLE_LABELS,
  RISK_LEVEL_LABELS,
} from '../../core/labels';
import { ApprovalRule, Policy, PolicyAuditEvent } from '../../core/models/models';
import { PoliciesApi } from './policies-api.service';

@Component({
  selector: 'app-policy-detail',
  imports: [RouterLink, MatButtonModule, MatProgressSpinnerModule],
  templateUrl: './policy-detail.html',
  styleUrl: './policy-detail.scss',
})
export class PolicyDetail implements OnInit {
  private readonly policiesApi = inject(PoliciesApi);
  readonly auth = inject(AuthSession);

  readonly policy = signal<Policy | null>(null);
  readonly auditEvents = signal<PolicyAuditEvent[]>([]);
  readonly loading = signal(true);
  readonly error = signal<string | null>(null);
  readonly auditError = signal<string | null>(null);
  readonly formatMoney = formatMoney;
  readonly formatDate = formatDate;
  readonly riskLevelLabels = RISK_LEVEL_LABELS;
  readonly roleLabels = REQUIRED_ROLE_LABELS;
  readonly amortizationMethodLabels = AMORTIZATION_METHOD_LABELS;
  readonly canWrite = computed(() => {
    const session = this.auth.session();
    return session ? canWritePolicies(session) : false;
  });

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    this.loading.set(true);
    this.error.set(null);
    this.auditError.set(null);
    this.policiesApi.current().subscribe({
      next: (policy) => {
        this.policy.set(policy);
        this.loadAudit();
        this.loading.set(false);
      },
      error: (error: unknown) => {
        this.error.set(apiErrorMessage(error));
        this.loading.set(false);
      },
    });
  }

  actionLabel(action: string): string {
    switch (action) {
      case 'CREATED':
        return 'Creación';
      case 'UPDATED':
        return 'Actualización';
      case 'RULES_SEEDED':
        return 'Reglas cargadas por migración';
      default:
        return action;
    }
  }

  ruleRange(rule: ApprovalRule): string {
    return `${this.formatMoney(rule.minAmount)} — ${
      rule.maxAmount === null ? 'Sin límite' : this.formatMoney(rule.maxAmount)
    }`;
  }

  rate(value: number | null | undefined): string {
    return value === null || value === undefined ? '—' : `${value}% anual`;
  }

  level(value: string | null): string {
    return value
      ? `${value} · ${this.riskLevelLabels[value as 'LOW' | 'MEDIUM' | 'HIGH']}`
      : 'Cualquiera';
  }

  private loadAudit(): void {
    this.policiesApi.auditCurrent().subscribe({
      next: (events) => this.auditEvents.set(events),
      error: (error: unknown) => this.auditError.set(apiErrorMessage(error)),
    });
  }
}
