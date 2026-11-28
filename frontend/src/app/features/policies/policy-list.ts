import { HttpErrorResponse } from '@angular/common/http';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { RouterLink } from '@angular/router';
import { apiErrorMessage } from '../../core/api-error';
import { AuthSession } from '../../core/auth/auth-session.service';
import { canWritePolicies } from '../../core/capabilities';
import { formatDate, formatMoney } from '../../core/format';
import { Policy } from '../../core/models/models';
import { PoliciesApi } from './policies-api.service';

@Component({
  selector: 'app-policy-list',
  imports: [RouterLink, MatButtonModule, MatProgressSpinnerModule],
  templateUrl: './policy-list.html',
  styleUrl: './policy-list.scss',
})
export class PolicyList implements OnInit {
  private readonly policiesApi = inject(PoliciesApi);
  readonly auth = inject(AuthSession);

  readonly policy = signal<Policy | null>(null);
  readonly loading = signal(true);
  readonly error = signal<string | null>(null);
  readonly formatMoney = formatMoney;
  readonly formatDate = formatDate;
  readonly canWrite = computed(() => {
    const session = this.auth.session();
    return session ? canWritePolicies(session) : false;
  });
  readonly canCreate = computed(() => this.canWrite() && this.policy() === null);

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    this.loading.set(true);
    this.error.set(null);
    this.policiesApi.current().subscribe({
      next: (policy) => {
        this.policy.set(policy);
        this.loading.set(false);
      },
      error: (error: unknown) => {
        if (error instanceof HttpErrorResponse && error.status === 404) {
          this.policy.set(null);
          this.loading.set(false);
          return;
        }
        this.error.set(apiErrorMessage(error));
        this.loading.set(false);
      },
    });
  }
}
