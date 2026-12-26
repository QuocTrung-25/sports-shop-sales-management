import { Component, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { AuthService } from '../../../core/services/auth.service';

@Component({
  selector: 'app-login',
  standalone: true,
  imports: [ReactiveFormsModule, RouterLink],
  templateUrl: './login.component.html'
})
export class LoginComponent {
  readonly error = signal('');
  readonly form = new FormGroup({
    username: new FormControl('', { nonNullable: true, validators: Validators.required }),
    password: new FormControl('', { nonNullable: true, validators: Validators.required })
  });

  constructor(private readonly auth: AuthService, private readonly router: Router) {}

  submit(): void {
    if (this.form.invalid) return;
    const value = this.form.getRawValue();
    this.auth.login(value.username, value.password).subscribe({
      next: (session) => {
        if (session.role === 'ROLE_ADMIN') this.router.navigate(['/admin/dashboard']);
        else if (session.role === 'ROLE_SELLER') this.router.navigate(['/seller/dashboard']);
        else this.router.navigate(['/shop']);
      },
      error: () => this.error.set('Sai tài khoản hoặc mật khẩu.')
    });
  }
}
