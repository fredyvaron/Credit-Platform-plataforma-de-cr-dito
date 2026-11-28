const moneyFormatter = new Intl.NumberFormat('es-CO', {
  style: 'currency',
  currency: 'COP',
  minimumFractionDigits: 2,
  maximumFractionDigits: 2,
});

const dateFormatter = new Intl.DateTimeFormat('es-CO', {
  dateStyle: 'medium',
  timeStyle: 'short',
});

export function formatMoney(value: number | string | null | undefined): string {
  const amount = typeof value === 'string' ? Number(value) : value;
  if (amount === null || amount === undefined || !Number.isFinite(amount)) {
    return '—';
  }
  return moneyFormatter.format(amount);
}

export function formatDate(value: string | null | undefined): string {
  if (!value) {
    return '—';
  }
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? '—' : dateFormatter.format(date);
}

const calendarDateFormatter = new Intl.DateTimeFormat('es-CO', {
  dateStyle: 'medium',
});

export function formatCalendarDate(value: string | null | undefined): string {
  if (!value) {
    return '—';
  }
  const match = /^(\d{4})-(\d{2})-(\d{2})/.exec(value);
  if (!match) {
    return '—';
  }
  const date = new Date(Number(match[1]), Number(match[2]) - 1, Number(match[3]));
  return Number.isNaN(date.getTime()) ? '—' : calendarDateFormatter.format(date);
}

export function toApiAmount(value: number): number {
  return Number(value.toFixed(2));
}

export function pageSlice<T>(items: readonly T[], pageIndex: number, pageSize: number): T[] {
  return items.slice(pageIndex * pageSize, (pageIndex + 1) * pageSize);
}
