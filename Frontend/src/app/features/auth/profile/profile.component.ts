import { HttpErrorResponse } from '@angular/common/http';
import { Component, DestroyRef, OnInit, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { Router, RouterLink } from '@angular/router';
import { AccountProfile, USER_ROLE_LABELS } from '../../../core/models/user.model';
import { AuthService } from '../../../core/services/auth.service';
import { NavbarComponent } from '../../../shared/components/navbar/navbar.component';

@Component({
  selector: 'app-profile',
  standalone: true,
  imports: [NavbarComponent, RouterLink],
  templateUrl: './profile.component.html'
})
export class ProfileComponent implements OnInit {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly destroyRef = inject(DestroyRef);

  readonly profile = signal<AccountProfile | null>(null);
  readonly error = signal(false);
  readonly roleLabels = USER_ROLE_LABELS;

  ngOnInit(): void {
    this.auth.profile().pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: profile => this.profile.set(profile),
      error: (response: HttpErrorResponse) => {
        if (response.status === 401) {
          this.auth.clearSession();
          this.router.navigateByUrl('/login', { replaceUrl: true });
          return;
        }
        this.error.set(true);
      }
    });
  }
}
