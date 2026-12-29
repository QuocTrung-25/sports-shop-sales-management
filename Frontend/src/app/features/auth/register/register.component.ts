import { HttpErrorResponse } from '@angular/common/http';
import { Component, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { finalize } from 'rxjs';
import { AuthService } from '../../../core/services/auth.service';
import { NavbarComponent } from '../../../shared/components/navbar/navbar.component';

@Component({
  selector: 'app-register',
  standalone: true,
  imports: [ReactiveFormsModule, RouterLink, NavbarComponent],
  host: { class: 'd-flex flex-column min-vh-100' },
  templateUrl: './register.component.html',
  styles: [`.password-input.is-invalid { background-image: none; }`]
})
export class RegisterComponent {
  readonly error = signal('');
  readonly passwordMismatch = signal(false);
  readonly passwordVisible = signal(false);
  readonly confirmationVisible = signal(false);
  readonly submitting = signal(false);
  readonly form = new FormGroup({
    username: new FormControl('', {
      nonNullable: true, validators: [Validators.required, Validators.minLength(4), Validators.maxLength(100)]
    }),
    password: new FormControl('', {
      nonNullable: true, validators: [Validators.required, Validators.minLength(6), Validators.maxLength(72)]
    }),
    confirmPassword: new FormControl('', { nonNullable: true, validators: Validators.required }),
    email: new FormControl('', {
      nonNullable: true, validators: [Validators.required, Validators.email, Validators.maxLength(150)]
    }),
    fullName: new FormControl('', {
      nonNullable: true, validators: [Validators.required, Validators.maxLength(150)]
    }),
    phone: new FormControl('', {
      nonNullable: true, validators: [Validators.required, Validators.maxLength(20)]
    })
  });
  constructor(private readonly auth: AuthService, private readonly router: Router) {}

  submit(): void {
    if (this.form.invalid || this.submitting()) return;
    const { username, password, confirmPassword, email, fullName, phone } = this.form.getRawValue();
    this.error.set('');
    if (password !== confirmPassword) {
      this.passwordMismatch.set(true);
      return;
    }
    this.passwordMismatch.set(false);
    this.submitting.set(true);
    this.auth.register(username, password, email, fullName, phone)
      .pipe(finalize(() => this.submitting.set(false))).subscribe({
      next: () => this.router.navigateByUrl('/login', {
        replaceUrl: true,
        info: 'registrationCompleted'
      }),
      error: (response: HttpErrorResponse) => {
        if (response.status === 409) {
          this.error.set(response.error?.detail ?? 'Tên đăng nhập, email hoặc số điện thoại đã được sử dụng.');
        } else if (response.status === 400) {
          this.error.set(response.error?.detail ?? 'Vui lòng kiểm tra thông tin đăng ký và độ dài mật khẩu.');
        } else {
          this.error.set('Không thể đăng ký tài khoản. Vui lòng thử lại.');
        }
      }
    });
  }
}
