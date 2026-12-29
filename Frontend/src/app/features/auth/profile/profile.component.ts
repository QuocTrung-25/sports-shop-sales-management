import { HttpErrorResponse } from '@angular/common/http';
import { Component, DestroyRef, OnInit, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { finalize } from 'rxjs';
import { AccountProfile, USER_ROLE_LABELS } from '../../../core/models/user.model';
import { AuthService } from '../../../core/services/auth.service';
import { NavbarComponent } from '../../../shared/components/navbar/navbar.component';

@Component({
  selector: 'app-profile',
  standalone: true,
  imports: [NavbarComponent, RouterLink, ReactiveFormsModule],
  templateUrl: './profile.component.html'
})
export class ProfileComponent implements OnInit {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly destroyRef = inject(DestroyRef);

  readonly profile = signal<AccountProfile | null>(null);
  readonly error = signal(false);
  readonly editing = signal(false);
  readonly saving = signal(false);
  readonly saveError = signal('');
  readonly saved = signal(false);
  readonly roleLabels = USER_ROLE_LABELS;
  readonly form = new FormGroup({
    fullName: new FormControl('', { nonNullable: true, validators: [Validators.required, Validators.maxLength(150)] }),
    username: new FormControl('', {
      nonNullable: true, validators: [Validators.required, Validators.minLength(4), Validators.maxLength(100)]
    }),
    email: new FormControl('', {
      nonNullable: true, validators: [Validators.required, Validators.email, Validators.maxLength(150)]
    }),
    phone: new FormControl('', { nonNullable: true, validators: [Validators.maxLength(20)] })
  });

  ngOnInit(): void {
    this.auth.profile().pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: profile => this.profile.set(profile),
      error: (response: HttpErrorResponse) => {
        if (!this.redirectIfExpired(response)) this.error.set(true);
      }
    });
  }

  startEditing(account: AccountProfile): void {
    this.saved.set(false);
    this.saveError.set('');
    const phone = this.form.controls.phone;
    if (account.role === 'ROLE_CUSTOMER') phone.addValidators(Validators.required);
    else phone.removeValidators(Validators.required);
    this.form.reset({
      fullName: account.fullName, username: account.username, email: account.email, phone: account.phone ?? ''
    });
    this.editing.set(true);
  }

  cancelEditing(): void {
    if (!this.saving()) this.editing.set(false);
  }

  save(): void {
    if (this.form.invalid || this.saving()) return;
    const { fullName, username, email, phone } = this.form.getRawValue();
    this.saveError.set('');
    this.saving.set(true);
    this.auth.updateProfile({
      fullName: fullName.trim(), username: username.trim(), email: email.trim(), phone: phone.trim()
    }).pipe(takeUntilDestroyed(this.destroyRef), finalize(() => this.saving.set(false))).subscribe({
      next: account => {
        this.profile.set(account);
        this.editing.set(false);
        this.saved.set(true);
      },
      error: (response: HttpErrorResponse) => {
        if (!this.redirectIfExpired(response)) {
          this.saveError.set(response.error?.detail ?? 'Không thể lưu hồ sơ. Vui lòng thử lại.');
        }
      }
    });
  }

  private redirectIfExpired(response: HttpErrorResponse): boolean {
    if (response.status !== 401) return false;
    this.auth.clearSession();
    void this.router.navigateByUrl('/login', { replaceUrl: true });
    return true;
  }
}
