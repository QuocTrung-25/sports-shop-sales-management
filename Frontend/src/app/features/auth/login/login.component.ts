import { HttpErrorResponse } from '@angular/common/http';
import { Component, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { finalize } from 'rxjs';
import { AuthService } from '../../../core/services/auth.service';
import { NavbarComponent } from '../../../shared/components/navbar/navbar.component';

@Component({
  selector: 'app-login',
  standalone: true,
  imports: [ReactiveFormsModule, RouterLink, NavbarComponent],
  host: { class: 'd-flex flex-column min-vh-100' },
  templateUrl: './login.component.html'
})
export class LoginComponent {
  readonly error = signal('');
  readonly submitting = signal(false);
  private readonly navigation = this.router.getCurrentNavigation();
  readonly registrationCompleted = signal(this.navigation?.extras.info === 'registrationCompleted');
  readonly passwordChanged = this.navigation?.extras.state?.['passwordChanged'] === true;
  readonly form = new FormGroup({
    username: new FormControl('', { nonNullable: true, validators: [Validators.required, Validators.maxLength(100)] }),
    password: new FormControl('', { nonNullable: true, validators: Validators.required })
  });

  constructor(private readonly auth: AuthService, private readonly router: Router,
              private readonly route: ActivatedRoute) {}

  submit(): void {
    this.registrationCompleted.set(false);
    this.error.set('');
    if (this.form.invalid || this.submitting()) return;
    const value = this.form.getRawValue();
    this.submitting.set(true);
    this.auth.login(value.username, value.password).pipe(finalize(() => this.submitting.set(false))).subscribe({
      next: session => {
        const returnTo = this.route.snapshot.queryParamMap.get('returnTo') ?? '';
        const shoppingPage = returnTo === '/shop/cart' || returnTo === '/shop/favorites' || returnTo === '/account/orders'
          || /^\/shop\/product\/[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}(?:\?size=[^&?#]+)?$/i.test(returnTo);
        const destination = session.role === 'ROLE_CUSTOMER' && shoppingPage
          ? returnTo : this.auth.homeForRole(session.role);
        this.router.navigateByUrl(destination, { replaceUrl: true });
      },
      error: (response: HttpErrorResponse) => this.error.set(response.status === 401
        ? 'Sai tên đăng nhập hoặc mật khẩu.' : 'Không thể đăng nhập. Vui lòng thử lại.')
    });
  }
}
