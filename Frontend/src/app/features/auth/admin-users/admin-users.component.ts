import { HttpErrorResponse } from '@angular/common/http';
import { Component, OnInit, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { finalize } from 'rxjs';
import { AuthResponse, USER_ROLE_LABELS, UserRole } from '../../../core/models/user.model';
import { AuthService } from '../../../core/services/auth.service';
import { NavbarComponent } from '../../../shared/components/navbar/navbar.component';

interface UserSummary extends AuthResponse {
  id: string;
  fullName: string;
  email: string;
  enabled: boolean;
}

@Component({
  selector: 'app-admin-users',
  standalone: true,
  imports: [ReactiveFormsModule, NavbarComponent],
  templateUrl: './admin-users.component.html'
})
export class AdminUsersComponent implements OnInit {
  readonly users = signal<UserSummary[]>([]);
  readonly loading = signal(true);
  readonly submitting = signal(false);
  readonly listError = signal('');
  readonly formError = signal('');
  readonly created = signal('');
  readonly roleLabels = USER_ROLE_LABELS;
  readonly roles: UserRole[] = ['ROLE_SELLER', 'ROLE_ADMIN', 'ROLE_CUSTOMER'];
  readonly form = new FormGroup({
    username: new FormControl('', {
      nonNullable: true, validators: [Validators.required, Validators.minLength(4), Validators.maxLength(100)]
    }),
    password: new FormControl('', {
      nonNullable: true, validators: [Validators.required, Validators.maxLength(72)]
    }),
    email: new FormControl('', {
      nonNullable: true, validators: [Validators.required, Validators.email, Validators.maxLength(150)]
    }),
    fullName: new FormControl('', {
      nonNullable: true, validators: [Validators.required, Validators.maxLength(150)]
    }),
    phone: new FormControl('', { nonNullable: true, validators: Validators.maxLength(20) }),
    role: new FormControl<UserRole>('ROLE_SELLER', { nonNullable: true, validators: Validators.required })
  });

  constructor(private readonly auth: AuthService) {}

  ngOnInit(): void {
    this.auth.getWithSession<UserSummary[]>('/admin/users')
      .pipe(finalize(() => this.loading.set(false))).subscribe({
        next: users => this.users.set(users),
        error: () => this.listError.set('Không thể tải danh sách tài khoản.')
      });
  }

  get isBuyer(): boolean {
    return this.form.controls.role.value === 'ROLE_CUSTOMER';
  }

  get minimumPasswordLength(): number {
    return this.isBuyer ? 6 : 12;
  }

  get canSubmit(): boolean {
    const value = this.form.getRawValue();
    return !this.form.invalid && !this.submitting() && !this.loading()
      && value.password.length >= this.minimumPasswordLength && (!this.isBuyer || !!value.phone.trim());
  }

  submit(): void {
    if (!this.canSubmit) return;
    this.created.set('');
    this.formError.set('');
    this.submitting.set(true);
    this.auth.postWithSession<UserSummary>('/admin/users', this.form.getRawValue())
      .pipe(finalize(() => this.submitting.set(false))).subscribe({
        next: user => {
          this.users.update(users => [...users, user].sort((left, right) => left.username.localeCompare(right.username)));
          this.created.set(`Đã tạo tài khoản ${user.username}.`);
          this.form.reset();
        },
        error: (response: HttpErrorResponse) => {
          this.formError.set(response.error?.detail ?? 'Không thể tạo tài khoản. Vui lòng thử lại.');
        }
      });
  }
}
