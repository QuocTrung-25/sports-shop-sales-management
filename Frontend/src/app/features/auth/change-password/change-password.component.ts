import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { finalize } from 'rxjs';
import { AuthService } from '../../../core/services/auth.service';
import { NavbarComponent } from '../../../shared/components/navbar/navbar.component';

@Component({
  selector: 'app-change-password',
  standalone: true,
  imports: [NavbarComponent, ReactiveFormsModule, RouterLink],
  templateUrl: './change-password.component.html'
})
export class ChangePasswordComponent {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  readonly minimumPasswordLength = this.auth.getRole() === 'ROLE_CUSTOMER' ? 6 : 12;
  readonly error = signal('');
  readonly passwordMismatch = signal(false);
  readonly submitting = signal(false);
  readonly form = new FormGroup({
    currentPassword: new FormControl('', {
      nonNullable: true, validators: [Validators.required, Validators.maxLength(72)]
    }),
    newPassword: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required, Validators.minLength(this.minimumPasswordLength), Validators.maxLength(72)]
    }),
    confirmPassword: new FormControl('', { nonNullable: true, validators: Validators.required })
  });

  submit(): void {
    if (this.form.invalid || this.submitting()) return;
    const { currentPassword, newPassword, confirmPassword } = this.form.getRawValue();
    this.error.set('');
    if (newPassword !== confirmPassword) {
      this.passwordMismatch.set(true);
      return;
    }

    this.passwordMismatch.set(false);
    this.submitting.set(true);
    this.auth.changePassword(currentPassword, newPassword)
      .pipe(finalize(() => this.submitting.set(false))).subscribe({
        next: () => this.router.navigateByUrl('/login', { replaceUrl: true, state: { passwordChanged: true } }),
        error: (response: HttpErrorResponse) => {
          if (response.status === 401) {
            this.auth.clearSession();
            this.router.navigateByUrl('/login', { replaceUrl: true });
            return;
          }
          this.error.set(response.error?.detail ?? 'Không thể đổi mật khẩu. Vui lòng thử lại.');
        }
      });
  }
}
