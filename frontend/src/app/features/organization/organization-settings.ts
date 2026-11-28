import { Component, OnInit, inject, signal } from '@angular/core';
import {
  AbstractControl,
  FormArray,
  FormBuilder,
  FormControl,
  FormGroup,
  ReactiveFormsModule,
  ValidationErrors,
  ValidatorFn,
  Validators,
} from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCheckboxModule } from '@angular/material/checkbox';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatSnackBar, MatSnackBarModule } from '@angular/material/snack-bar';
import { apiErrorMessage } from '../../core/api-error';
import { DAY_OF_WEEK_LABELS } from '../../core/labels';
import {
  OrganizationProfile,
  OrganizationProfileRequest,
  OrganizationSchedule,
} from '../../core/models/models';
import { OfficesApi } from '../../core/offices-api.service';

interface ScheduleControls {
  dayOfWeek: FormControl<number>;
  openingTime: FormControl<string>;
  closingTime: FormControl<string>;
  active: FormControl<boolean>;
}

interface ProfileControls {
  legalName: FormControl<string>;
  tradeName: FormControl<string>;
  nit: FormControl<string>;
  address: FormControl<string>;
  municipality: FormControl<string>;
  department: FormControl<string>;
  phone: FormControl<string>;
  email: FormControl<string>;
  website: FormControl<string>;
  schedules: FormArray<FormGroup<ScheduleControls>>;
}

const optionalEmailValidator: ValidatorFn = (control: AbstractControl): ValidationErrors | null => {
  const email = typeof control.value === 'string' ? control.value.trim() : '';
  return email && !/^[^@\s]+@[^@\s]+\.[^@\s]+$/.test(email) ? { email: true } : null;
};

const scheduleHoursValidator: ValidatorFn = (control: AbstractControl): ValidationErrors | null => {
  const active = control.get('active')?.value;
  const openingTime = control.get('openingTime')?.value;
  const closingTime = control.get('closingTime')?.value;
  if (active !== true || typeof openingTime !== 'string' || typeof closingTime !== 'string') {
    return null;
  }
  return closingTime > openingTime ? null : { invalidHours: true };
};

@Component({
  selector: 'app-organization-settings',
  imports: [
    ReactiveFormsModule,
    MatButtonModule,
    MatCheckboxModule,
    MatFormFieldModule,
    MatInputModule,
    MatProgressSpinnerModule,
    MatSnackBarModule,
  ],
  templateUrl: './organization-settings.html',
  styleUrl: './organization-settings.scss',
})
export class OrganizationSettings implements OnInit {
  private readonly officesApi = inject(OfficesApi);
  private readonly snackBar = inject(MatSnackBar);
  private readonly formBuilder = inject(FormBuilder);

  readonly loading = signal(true);
  readonly saving = signal(false);
  readonly loadError = signal<string | null>(null);
  readonly formError = signal<string | null>(null);
  readonly dayOfWeekLabels = DAY_OF_WEEK_LABELS;
  readonly schedules: FormArray<FormGroup<ScheduleControls>>;
  readonly form: FormGroup<ProfileControls>;

  constructor() {
    this.schedules = this.formBuilder.array<FormGroup<ScheduleControls>>([]);
    this.form = this.formBuilder.group<ProfileControls>({
      legalName: this.formBuilder.nonNullable.control('', [
        Validators.required,
        Validators.pattern(/\S/),
        Validators.maxLength(255),
      ]),
      tradeName: this.formBuilder.nonNullable.control('', Validators.maxLength(255)),
      nit: this.formBuilder.nonNullable.control('', [
        Validators.required,
        Validators.pattern(/^\d{6,10}-?\d?$/),
        Validators.maxLength(30),
      ]),
      address: this.formBuilder.nonNullable.control('', [
        Validators.required,
        Validators.pattern(/\S/),
        Validators.maxLength(255),
      ]),
      municipality: this.formBuilder.nonNullable.control('', [
        Validators.required,
        Validators.pattern(/\S/),
        Validators.maxLength(120),
      ]),
      department: this.formBuilder.nonNullable.control('', [
        Validators.required,
        Validators.pattern(/\S/),
        Validators.maxLength(120),
      ]),
      phone: this.formBuilder.nonNullable.control('', Validators.maxLength(30)),
      email: this.formBuilder.nonNullable.control('', [
        Validators.maxLength(255),
        optionalEmailValidator,
      ]),
      website: this.formBuilder.nonNullable.control('', Validators.maxLength(255)),
      schedules: this.schedules,
    });
  }

  ngOnInit(): void {
    this.loadProfile();
  }

  submit(): void {
    this.formError.set(null);
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    const value = this.form.getRawValue();
    const request: OrganizationProfileRequest = {
      legalName: value.legalName.trim(),
      tradeName: value.tradeName.trim() || null,
      nit: value.nit.trim(),
      address: value.address.trim(),
      municipality: value.municipality.trim(),
      department: value.department.trim(),
      phone: value.phone.trim() || null,
      email: value.email.trim() || null,
      website: value.website.trim() || null,
      schedules: value.schedules,
    };

    this.saving.set(true);
    this.officesApi.saveProfile(request).subscribe({
      next: (profile) => {
        this.populateForm(profile);
        this.saving.set(false);
        this.snackBar.open('Datos de la entidad actualizados.', 'Cerrar', { duration: 4000 });
      },
      error: (error: unknown) => {
        this.saving.set(false);
        this.formError.set(apiErrorMessage(error));
      },
    });
  }

  private loadProfile(): void {
    this.loading.set(true);
    this.officesApi.profile().subscribe({
      next: (profile) => {
        this.populateForm(profile);
        this.loading.set(false);
      },
      error: (error: unknown) => {
        this.loadError.set(apiErrorMessage(error));
        this.loading.set(false);
      },
    });
  }

  private populateForm(profile: OrganizationProfile): void {
    this.form.patchValue({
      legalName: profile.legalName,
      tradeName: profile.tradeName ?? '',
      nit: profile.nit,
      address: profile.address,
      municipality: profile.municipality,
      department: profile.department,
      phone: profile.phone ?? '',
      email: profile.email ?? '',
      website: profile.website ?? '',
    });
    this.schedules.clear();
    [...profile.schedules]
      .sort((left, right) => left.dayOfWeek - right.dayOfWeek)
      .forEach((schedule) => this.schedules.push(this.createScheduleGroup(schedule)));
  }

  private createScheduleGroup(schedule: OrganizationSchedule): FormGroup<ScheduleControls> {
    return this.formBuilder.group<ScheduleControls>(
      {
        dayOfWeek: this.formBuilder.nonNullable.control(schedule.dayOfWeek),
        openingTime: this.formBuilder.nonNullable.control(this.timeForInput(schedule.openingTime), [
          Validators.required,
          Validators.pattern(/^\d{2}:\d{2}$/),
        ]),
        closingTime: this.formBuilder.nonNullable.control(this.timeForInput(schedule.closingTime), [
          Validators.required,
          Validators.pattern(/^\d{2}:\d{2}$/),
        ]),
        active: this.formBuilder.nonNullable.control(schedule.active),
      },
      { validators: scheduleHoursValidator },
    );
  }

  private timeForInput(time: string): string {
    return /^\d{2}:\d{2}:\d{2}$/.test(time) ? time.slice(0, 5) : time;
  }
}
