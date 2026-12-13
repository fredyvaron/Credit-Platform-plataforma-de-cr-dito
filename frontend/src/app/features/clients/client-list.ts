import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog, MatDialogModule } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatPaginatorModule, PageEvent } from '@angular/material/paginator';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatSnackBar, MatSnackBarModule } from '@angular/material/snack-bar';
import { RouterLink } from '@angular/router';
import { forkJoin } from 'rxjs';
import { apiErrorMessage } from '../../core/api-error';
import { AuthSession } from '../../core/auth/auth-session.service';
import { can } from '../../core/capabilities';
import { pageSlice } from '../../core/format';
import { Client, Office } from '../../core/models/models';
import { OfficesApi } from '../../core/offices-api.service';
import { ClientDialog } from './client-dialog';
import { ClientsApi } from './clients-api.service';

@Component({
  selector: 'app-client-list',
  imports: [
    RouterLink,
    MatButtonModule,
    MatDialogModule,
    MatFormFieldModule,
    MatInputModule,
    MatPaginatorModule,
    MatProgressSpinnerModule,
    MatSnackBarModule,
  ],
  templateUrl: './client-list.html',
  styleUrl: './client-list.scss',
})
export class ClientList implements OnInit {
  private readonly clientsApi = inject(ClientsApi);
  private readonly officesApi = inject(OfficesApi);
  private readonly dialog = inject(MatDialog);
  private readonly snackBar = inject(MatSnackBar);
  readonly auth = inject(AuthSession);

  readonly clients = signal<Client[]>([]);
  readonly offices = signal<Office[]>([]);
  readonly loading = signal(true);
  readonly error = signal<string | null>(null);
  readonly search = signal('');
  readonly pageIndex = signal(0);
  readonly pageSize = signal(10);

  readonly canCreate = computed(() => can(this.auth.role(), 'clients:create'));
  readonly canReviewIdentity = computed(() => can(this.auth.role(), 'clients:identityAuditRead'));
  readonly identityReview = signal(false);
  readonly filtered = computed(() => {
    const term = this.search().trim().toLowerCase();
    return [...this.clients()]
      .filter((client) => {
        if (!term) {
          return true;
        }
        return [client.documentNumber, client.fullName, client.email, client.segment]
          .join(' ')
          .toLowerCase()
          .includes(term);
      })
      .sort((left, right) => left.fullName.localeCompare(right.fullName));
  });
  readonly paged = computed(() => pageSlice(this.filtered(), this.pageIndex(), this.pageSize()));

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    this.loading.set(true);
    this.error.set(null);
    forkJoin({
      clients: this.identityReview()
        ? this.clientsApi.identityReviewCandidates()
        : this.clientsApi.list(),
      offices: this.officesApi.list(),
    }).subscribe({
      next: ({ clients, offices }) => {
        this.clients.set(clients);
        this.offices.set(offices);
        this.loading.set(false);
      },
      error: (error: unknown) => {
        this.error.set(apiErrorMessage(error));
        this.loading.set(false);
      },
    });
  }

  openCreate(): void {
    this.dialog
      .open(ClientDialog, {
        data: { offices: this.offices() },
        width: '700px',
        maxWidth: '96vw',
      })
      .afterClosed()
      .subscribe((client: Client | undefined) => {
        if (client) {
          this.clients.update((clients) => [client, ...clients]);
          this.pageIndex.set(0);
          this.snackBar.open('Cliente creado.', 'Cerrar', { duration: 3500 });
        }
      });
  }

  toggleIdentityReview(): void {
    this.identityReview.update((value) => !value);
    this.pageIndex.set(0);
    this.load();
  }

  onSearch(event: Event): void {
    this.search.set((event.target as HTMLInputElement).value);
    this.pageIndex.set(0);
  }

  onPage(event: PageEvent): void {
    this.pageIndex.set(event.pageIndex);
    this.pageSize.set(event.pageSize);
  }

  officeName(id: number): string {
    return this.offices().find((office) => office.id === id)?.name ?? `Oficina ${id}`;
  }
}
